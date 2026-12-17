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

import de.datenente.cyberente.menu.QuickMenu;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jspecify.annotations.Nullable;

/**
 * Teleport requests between players ({@code /tpa}, {@code /tpahere}, {@code /tpaccept}, {@code /tpdeny}): the target
 * gets clickable buttons in the chat (Java) or a form (Bedrock, Paper dialog via Geyser). After accepting, the player
 * who is teleported waits {@code tpaWarmupSeconds} (countdown in the action bar); moving to another block or taking
 * damage cancels it.
 *
 * <p>Folia: requests and warmups live in thread-safe maps; everything at a player runs on his thread, the position of
 * the destination is read on the destination's thread.
 */
public class TpaService implements Listener {

    public static final String PERMISSION = "cyberente.tpa";

    static final long TICKS_PER_SECOND = 20L;

    /**
     * Times from config.json ({@code teleport}).
     *
     * @param timeoutSeconds a request expires after this
     * @param cooldownSeconds waiting time between two requests of a player
     * @param warmupSeconds countdown before the teleport, 0 = at once
     */
    public record Settings(int timeoutSeconds, int cooldownSeconds, int warmupSeconds) {}

    /** A running countdown before a teleport. */
    static final class Warmup {
        final UUID mover;
        final UUID destination;
        final String destinationName;
        final Location origin;
        int secondsLeft;
        TaskHandle task = TaskHandle.NONE;

        Warmup(UUID mover, UUID destination, String destinationName, Location origin, int seconds) {
            this.mover = mover;
            this.destination = destination;
            this.destinationName = destinationName;
            this.origin = origin;
            this.secondsLeft = seconds;
        }
    }

    final TaskScheduler scheduler;
    final Messages messages;
    final BedrockPlayers bedrockPlayers;
    final QuickMenu dialogs;
    final Settings settings;
    final TpaBook book;
    final Map<UUID, Warmup> warmups = new ConcurrentHashMap<>();

    public TpaService(
            TaskScheduler scheduler,
            Messages messages,
            BedrockPlayers bedrockPlayers,
            QuickMenu dialogs,
            Settings settings) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.bedrockPlayers = bedrockPlayers;
        this.dialogs = dialogs;
        this.settings = settings;
        this.book = new TpaBook(
                TimeUnit.SECONDS.toNanos(settings.timeoutSeconds()),
                TimeUnit.SECONDS.toNanos(settings.cooldownSeconds()));
    }

    // region Requests
    /** {@code /tpa <target>} or {@code /tpahere <target>}; on the requester's thread. */
    public void request(Player requester, Player target, boolean here) {
        if (target.equals(requester)) {
            this.messages.send(requester, "tpa.self");
            return;
        }
        long now = System.nanoTime();
        long wait = this.book.cooldownLeft(requester.getUniqueId(), now);
        if (wait > 0) {
            this.messages.send(
                    requester, "tpa.cooldown", Math.max(1, TimeUnit.NANOSECONDS.toSeconds(wait + 999_999_999L)));
            return;
        }
        TpaBook.Request request =
                this.book.add(requester.getUniqueId(), requester.getName(), target.getUniqueId(), here, now);
        this.messages.send(
                requester, here ? "tpa.sent-here" : "tpa.sent", target.getName(), this.settings.timeoutSeconds());
        this.scheduler.runOn(target, () -> ask(target, request), null);
        this.scheduler.runGlobalLater(
                () -> {
                    if (!this.book.expire(request, System.nanoTime())) return;
                    tell(request.requester(), "tpa.expired-requester", target.getName());
                    tell(request.target(), "tpa.expired-target", request.requesterName());
                },
                this.settings.timeoutSeconds() * TICKS_PER_SECOND + 1);
    }

    /** Shows the request to the target: buttons in the chat, or a form on Bedrock. On the target's thread. */
    void ask(Player target, TpaBook.Request request) {
        String name = request.requesterName();
        String key = request.here() ? "tpa.request-here" : "tpa.request";
        if (this.bedrockPlayers.isBedrock(target)) {
            ActionButton accept = this.dialogs.button(
                    this.messages.text("tpa.button.accept"), (clicker, view) -> answer(clicker, name, true));
            ActionButton deny = this.dialogs.button(
                    this.messages.text("tpa.button.deny"), (clicker, view) -> answer(clicker, name, false));
            DialogBase base = DialogBase.builder(this.messages.text("tpa.dialog.title"))
                    .body(List.of(
                            DialogBody.plainMessage(this.messages.text(key, name, this.settings.timeoutSeconds()))))
                    .build();
            this.dialogs.showDialog(target, base, DialogType.confirmation(accept, deny));
            return;
        }
        target.sendMessage(this.messages.text(key, name, this.settings.timeoutSeconds()));
        Component accept =
                this.messages.text("tpa.button.accept").clickEvent(ClickEvent.runCommand("/tpaccept " + name));
        Component deny = this.messages.text("tpa.button.deny").clickEvent(ClickEvent.runCommand("/tpdeny " + name));
        target.sendMessage(accept.append(Component.space()).append(deny));
    }

    /** {@code /tpaccept [name]} or {@code /tpdeny [name]}; on the target's thread. */
    public void answer(Player target, @Nullable String requesterName, boolean accept) {
        UUID requesterId = null;
        if (requesterName != null) {
            Player requester = Bukkit.getPlayerExact(requesterName);
            if (requester == null) {
                this.messages.send(target, "tpa.none-from", requesterName);
                return;
            }
            requesterId = requester.getUniqueId();
        }
        Optional<TpaBook.Request> taken = this.book.take(target.getUniqueId(), requesterId, System.nanoTime());
        if (taken.isEmpty()) {
            if (requesterName == null) {
                this.messages.send(target, "tpa.none");
            } else {
                this.messages.send(target, "tpa.none-from", requesterName);
            }
            return;
        }
        TpaBook.Request request = taken.get();
        Player requester = Bukkit.getPlayer(request.requester());
        if (requester == null) {
            this.messages.send(target, "common.player-offline", request.requesterName());
            return;
        }
        if (!accept) {
            this.messages.send(target, "tpa.denied-target", request.requesterName());
            tell(request.requester(), "tpa.denied-requester", target.getName());
            return;
        }
        this.messages.send(target, "tpa.accepted-target", request.requesterName());
        tell(request.requester(), "tpa.accepted-requester", target.getName());
        Player mover = request.here() ? target : requester;
        Player destination = request.here() ? requester : target;
        this.scheduler.runOn(mover, () -> startWarmup(mover, destination), null);
    }

    /** The player picker of {@code /tpa} without a name (Java and Bedrock): one button per visible player. */
    public void pick(Player requester, boolean here) {
        List<ActionButton> buttons = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.equals(requester) || !requester.canSee(online)) continue;
            String name = online.getName();
            buttons.add(this.dialogs.button(
                    Component.text(name),
                    (clicker, view) -> clicker.performCommand((here ? "tpahere " : "tpa ") + name)));
        }
        if (buttons.isEmpty()) {
            this.messages.send(requester, "tpa.nobody");
            return;
        }
        ActionButton close =
                ActionButton.builder(this.messages.text("menu.close")).build();
        DialogBase base = DialogBase.builder(this.messages.text(here ? "tpa.pick.title-here" : "tpa.pick.title"))
                .build();
        this.dialogs.showDialog(
                requester,
                base,
                DialogType.multiAction(buttons).columns(2).exitAction(close).build());
    }
    // endregion

    // region Warmup
    /** On the mover's thread. */
    void startWarmup(Player mover, Player destination) {
        cancelWarmup(mover.getUniqueId());
        if (this.settings.warmupSeconds() <= 0) {
            teleport(mover, destination);
            return;
        }
        Warmup warmup = new Warmup(
                mover.getUniqueId(),
                destination.getUniqueId(),
                destination.getName(),
                mover.getLocation(),
                this.settings.warmupSeconds());
        TaskHandle task = this.scheduler.runOnTimer(
                mover,
                handle -> tick(mover, warmup, handle),
                () -> this.warmups.remove(mover.getUniqueId(), warmup),
                1L,
                TICKS_PER_SECOND);
        if (task == null) return;
        warmup.task = task;
        this.warmups.put(mover.getUniqueId(), warmup);
        this.messages.send(mover, "tpa.warmup", this.settings.warmupSeconds());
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
            Player destination = Bukkit.getPlayer(warmup.destination);
            if (destination == null) {
                this.messages.send(mover, "common.player-left", warmup.destinationName);
                return;
            }
            teleport(mover, destination);
            return;
        }
        mover.sendActionBar(this.messages.text("tpa.countdown", warmup.secondsLeft));
        warmup.secondsLeft--;
    }

    /** Reads the destination's position on its thread, then teleports the mover on his. */
    void teleport(Player mover, Player destination) {
        this.scheduler.runOn(
                destination,
                () -> {
                    Location location = destination.getLocation();
                    String name = destination.getName();
                    this.scheduler.runOn(
                            mover,
                            () -> mover.teleportAsync(location, PlayerTeleportEvent.TeleportCause.PLUGIN)
                                    .thenAccept(success ->
                                            tell(mover.getUniqueId(), success ? "tpa.teleported" : "tpa.failed", name)),
                            null);
                },
                () -> tell(mover.getUniqueId(), "common.player-left", destination.getName()));
    }

    /** Stops a countdown without a message; true if there was one. */
    boolean cancelWarmup(UUID mover) {
        Warmup warmup = this.warmups.remove(mover);
        if (warmup == null) return false;
        warmup.task.cancel();
        return true;
    }

    /** Cancels a countdown with a message to both players; on the mover's thread. */
    void abort(Player mover, String reasonKey) {
        Warmup warmup = this.warmups.get(mover.getUniqueId());
        if (warmup == null || !cancelWarmup(mover.getUniqueId())) return;
        mover.sendActionBar(Component.empty());
        this.messages.send(mover, reasonKey);
        tell(warmup.destination, "tpa.cancelled-other", mover.getName());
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
        cancelWarmup(player);
        for (Map.Entry<UUID, Warmup> entry : this.warmups.entrySet()) {
            if (entry.getValue().destination.equals(player) && cancelWarmup(entry.getKey())) {
                tell(entry.getKey(), "tpa.cancelled-quit", quitEvent.getPlayer().getName());
            }
        }
        this.book.removeAll(player);
    }
    // endregion

    /** A message to an online player on his thread; nothing if he is offline. */
    void tell(UUID playerId, String key, Object... replacements) {
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) this.scheduler.runOn(player, () -> this.messages.send(player, key, replacements), null);
    }
}
