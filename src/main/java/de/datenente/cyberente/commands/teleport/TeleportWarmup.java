/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.commands.teleport;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jspecify.annotations.Nullable;

/**
 * Countdown before a teleport ({@code /tpa}, {@code /spawn}): the player waits the given seconds (countdown in the
 * action bar); moving to another block, taking damage or the partner leaving cancels it. One countdown per player, a
 * new one replaces the old.
 *
 * <p>Folia: countdowns live in a thread-safe map, each ticks on its player's thread.
 */
public class TeleportWarmup implements Listener {

    static final long TICKS_PER_SECOND = 20L;

    /** A running countdown. */
    static final class Warmup {
        final UUID mover;
        /** The other player of a {@code /tpa}; told when it is cancelled, quitting cancels it. Null for a place. */
        final @Nullable UUID partner;

        final @Nullable String partnerName;
        final Location origin;
        final Consumer<Player> teleport;
        int secondsLeft;
        TaskHandle task = TaskHandle.NONE;

        Warmup(
                UUID mover,
                @Nullable UUID partner,
                @Nullable String partnerName,
                Location origin,
                int seconds,
                Consumer<Player> teleport) {
            this.mover = mover;
            this.partner = partner;
            this.partnerName = partnerName;
            this.origin = origin;
            this.secondsLeft = seconds;
            this.teleport = teleport;
        }
    }

    final TaskScheduler scheduler;
    final Messages messages;
    final Map<UUID, Warmup> warmups = new ConcurrentHashMap<>();

    public TeleportWarmup(TaskScheduler scheduler, Messages messages) {
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /**
     * Starts a countdown, then runs {@code teleport} on the mover's thread; at once for 0 seconds. On the mover's
     * thread.
     *
     * @param partner the other player of a request (null for a fixed place like the spawn)
     */
    public void start(Player mover, int seconds, @Nullable Player partner, Consumer<Player> teleport) {
        cancel(mover.getUniqueId());
        if (seconds <= 0) {
            teleport.accept(mover);
            return;
        }
        Warmup warmup = new Warmup(
                mover.getUniqueId(),
                partner == null ? null : partner.getUniqueId(),
                partner == null ? null : partner.getName(),
                mover.getLocation(),
                seconds,
                teleport);
        TaskHandle task = this.scheduler.runOnTimer(
                mover,
                handle -> tick(mover, warmup, handle),
                () -> this.warmups.remove(mover.getUniqueId(), warmup),
                1L,
                TICKS_PER_SECOND);
        if (task == null) return;
        warmup.task = task;
        this.warmups.put(mover.getUniqueId(), warmup);
        this.messages.send(mover, "tpa.warmup", seconds);
    }

    void tick(Player mover, Warmup warmup, TaskHandle handle) {
        if (this.warmups.get(mover.getUniqueId()) != warmup) {
            handle.cancel();
            return;
        }
        if (warmup.secondsLeft <= 0) {
            handle.cancel();
            this.warmups.remove(mover.getUniqueId(), warmup);
            mover.sendActionBar(Component.empty());
            warmup.teleport.accept(mover);
            return;
        }
        mover.sendActionBar(this.messages.text("tpa.countdown", warmup.secondsLeft));
        warmup.secondsLeft--;
    }

    /** Stops a countdown without a message; true if there was one. */
    boolean cancel(UUID mover) {
        Warmup warmup = this.warmups.remove(mover);
        if (warmup == null) return false;
        warmup.task.cancel();
        return true;
    }

    /** Cancels a countdown with a message to the mover and the partner; on the mover's thread. */
    void abort(Player mover, String reasonKey) {
        Warmup warmup = this.warmups.get(mover.getUniqueId());
        if (warmup == null || !cancel(mover.getUniqueId())) return;
        mover.sendActionBar(Component.empty());
        this.messages.send(mover, reasonKey);
        if (warmup.partner != null) tell(warmup.partner, "tpa.cancelled-other", mover.getName());
    }

    /** Whether the player left the block of {@code origin} (turning the head does not count). */
    static boolean leftBlock(Location origin, Location now) {
        return !Objects.equals(origin.getWorld(), now.getWorld())
                || origin.getBlockX() != now.getBlockX()
                || origin.getBlockY() != now.getBlockY()
                || origin.getBlockZ() != now.getBlockZ();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent moveEvent) {
        Warmup warmup = this.warmups.get(moveEvent.getPlayer().getUniqueId());
        if (warmup == null || !leftBlock(warmup.origin, moveEvent.getTo())) return;
        abort(moveEvent.getPlayer(), "tpa.cancelled-move");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent damageEvent) {
        if (!(damageEvent.getEntity() instanceof Player player)) return;
        if (this.warmups.containsKey(player.getUniqueId())) abort(player, "tpa.cancelled-damage");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent quitEvent) {
        UUID player = quitEvent.getPlayer().getUniqueId();
        cancel(player);
        for (Map.Entry<UUID, Warmup> entry : this.warmups.entrySet()) {
            if (player.equals(entry.getValue().partner) && cancel(entry.getKey())) {
                tell(entry.getKey(), "tpa.cancelled-quit", quitEvent.getPlayer().getName());
            }
        }
    }

    /** A message to an online player on his thread; nothing if he is offline. */
    void tell(UUID playerId, String key, Object... replacements) {
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) this.scheduler.runOn(player, () -> this.messages.send(player, key, replacements), null);
    }
}
