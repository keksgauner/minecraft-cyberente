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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Own inventory, level and XP per world group. The group a player is in lives in their own data file, all others in the
 * database. Every method with a player runs on the player's thread.
 */
public final class GroupInventories {

    /** Group of all worlds without one. */
    static final String DEFAULT_GROUP = "default";

    static final String FOLDER = "inventory";

    /** Finds what the events miss: regrouped worlds, waiting switches, world changes on Folia (no event there). */
    private static final long CHECK_PERIOD_TICKS = 20;

    private final TaskScheduler scheduler;
    private final WorldsConfig worldsConfig;
    private final Messages messages;
    private final Logger logger;
    private final NamespacedKey groupKey;
    private final NamespacedKey keptGroupKey;

    private final PlayerQueue queue;
    private final InventoryRepository repository;
    private final GroupSwitch groupSwitch;

    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> lastWorldMissing = new ConcurrentHashMap<>();

    public GroupInventories(
            Plugin plugin, Databases databases, TaskScheduler scheduler, WorldsConfig worldsConfig, Messages messages) {
        this.scheduler = scheduler;
        this.worldsConfig = worldsConfig;
        this.messages = messages;
        this.logger = plugin.getLogger();
        this.groupKey = new NamespacedKey(plugin, "inventory_group");
        this.keptGroupKey = new NamespacedKey(plugin, "kept_inventory_group");

        Path folder = plugin.getDataFolder().toPath().resolve(FOLDER);
        InventoryJournal journal = new InventoryJournal(folder, this.logger);
        this.queue = new PlayerQueue(databases.getExecutor());
        this.repository = new InventoryRepository(
                databases.getGroupInventoryDatabase(),
                journal,
                new LegacyInventories(folder),
                new DatabaseMarker(folder),
                this.logger);
        this.groupSwitch = new GroupSwitch(
                journal,
                System::currentTimeMillis,
                write -> this.queue.submit(write.player(), () -> {
                    this.repository.save(write);
                    return null;
                }),
                this.logger);
    }

    public void start() {
        this.scheduler.runGlobalTimer(
                handle -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        this.scheduler.runOn(player, () -> this.check(player, false), null);
                    }
                },
                CHECK_PERIOD_TICKS,
                CHECK_PERIOD_TICKS);
    }

    /** Before the join: the world the player logged out in no longer exists. From any thread. */
    void setLastWorldMissing(UUID player, boolean missing) {
        if (missing) {
            this.lastWorldMissing.put(player, true);
        } else {
            this.lastWorldMissing.remove(player);
        }
    }

    void join(Player player) {
        this.sessions.put(player.getUniqueId(), this.newSession(player));
        this.check(player, true);
    }

    void quit(Player player) {
        this.sessions.remove(player.getUniqueId());
    }

    /**
     * Switches the items if they do not belong to the world the player is in.
     *
     * @param now false: not again right after a failure
     */
    void check(Player player, boolean now) {
        // Before the respawn nobody knows yet which world comes next
        if (!player.isConnected() || player.isDead()) return;
        // Created here only after a plugin reload
        PlayerSession session = this.sessions.computeIfAbsent(player.getUniqueId(), uuid -> this.newSession(player));
        session.check(this.groupOf(player), now);
        if (session.startLoading()) this.load(player, session);
        this.tell(player, session.news());
    }

    /** Whether the player carries items of another group and must not use them; hints why now and then. */
    boolean isLocked(Player player) {
        PlayerSession session = this.sessions.get(player.getUniqueId());
        if (session == null || !session.isLocked()) return false;
        this.tell(player, session.hint());
        return true;
    }

    private PlayerSession newSession(Player player) {
        UUID uuid = player.getUniqueId();
        return new PlayerSession(
                uuid,
                new PlayerCarrier(player, this.groupKey, this.keptGroupKey),
                this.groupSwitch,
                System::currentTimeMillis,
                this.groupOf(player),
                this.lastWorldMissing.remove(uuid) != null);
    }

    private void load(Player player, PlayerSession session) {
        this.queue
                .submit(player.getUniqueId(), () -> this.repository.load(player.getUniqueId()))
                .exceptionally(error -> {
                    this.logger.log(Level.WARNING, "Could not load the inventories of " + player.getName(), error);
                    return Snapshot.nothing();
                })
                .thenAccept(snapshot -> this.scheduler.runOn(
                        player,
                        () -> {
                            session.loaded(snapshot);
                            // The player may have rejoined with a new session
                            if (this.sessions.get(player.getUniqueId()) == session) this.check(player, true);
                        },
                        null));
    }

    private void tell(Player player, @Nullable String key) {
        if (key != null) this.messages.send(player, key);
    }

    private String groupOf(Player player) {
        String group = this.worldsConfig.getWorldGroupKey(player.getWorld().getName());
        return group == null ? DEFAULT_GROUP : group;
    }
}
