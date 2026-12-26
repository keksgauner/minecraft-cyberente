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
package de.datenente.cyberente.commands.worlds;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.worlds.CustomWorldCreator;
import de.datenente.cyberente.utils.worlds.WorldType;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import de.datenente.cyberente.utils.worlds.WorldUnloader;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /worlds tp|generate|remove|delete|forcedelete}: worlds themselves. Generating, unloading
 * and deleting need world management support (Paper, Canvas; not stock Folia, ADR-015).
 */
final class WorldManagement {

    /** Deleting worlds that are not registered in worlds.json (imported, vanilla ...). */
    static final String FORCE_DELETE_PERMISSION = "cyberente.worlds.forcedelete";

    final Logger logger;
    final WorldsConfig worldsConfig;
    private final WorldTypes worldTypes;
    final ServerPlatform platform;
    final TaskScheduler scheduler;
    final FlagRegistry flagRegistry;
    /** Creating, unloading and deleting worlds: no server restart meanwhile. */
    final CriticalWork critical;

    final Messages messages;

    WorldManagement(
            Logger logger,
            WorldsConfig worldsConfig,
            WorldTypes worldTypes,
            ServerPlatform platform,
            TaskScheduler scheduler,
            FlagRegistry flagRegistry,
            CriticalWork critical,
            Messages messages) {
        this.critical = critical;
        this.logger = logger;
        this.worldsConfig = worldsConfig;
        this.worldTypes = worldTypes;
        this.platform = platform;
        this.scheduler = scheduler;
        this.flagRegistry = flagRegistry;
        this.messages = messages;
    }

    void teleport(CommandSender sender, String world) {
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return;
        }
        World target = Bukkit.getWorld(world);
        if (target == null) {
            this.messages.send(sender, "worlds.unknown", world);
            return;
        }
        player.teleportAsync(target.getSpawnLocation()).whenComplete((success, error) -> {
            if (error == null && Boolean.TRUE.equals(success)) return;
            if (error != null) this.logger.log(Level.WARNING, "Teleport to world " + world + " failed", error);
            this.reply(player, () -> this.messages.send(player, "worlds.teleport-failed"));
        });
    }

    void generate(CommandSender sender, String world, String environmentName, String generatorName) {
        World.Environment environment;
        try {
            environment = World.Environment.valueOf(environmentName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            this.messages.send(sender, "worlds.unknown-environment", environmentName);
            return;
        }
        WorldType type = this.worldTypes.find(generatorName).orElse(null);
        if (type == null) {
            this.messages.send(sender, "worlds.unknown-generator", generatorName);
            return;
        }
        // An existing world is fine: generate also imports existing world folders
        if (denyWorldManagement(sender) || denyInvalidWorldName(sender, world)) return;

        this.messages.send(sender, "worlds.creating", world);
        // World creation must run on the global region (Canvas: global tick thread)
        CriticalWork.Ticket work = this.critical.begin("world creation " + world);
        this.scheduler.runGlobal(() -> {
            try (work) {
                CustomWorldCreator.createWorld(world, environment, type.generator());
                this.worldsConfig.setWorld(world, environment, type.id());
                this.reply(sender, () -> this.messages.send(sender, "worlds.created", world));
            } catch (RuntimeException ex) {
                this.logger.log(Level.WARNING, "World " + world + " could not be generated", ex);
                this.reply(sender, () -> this.messages.send(sender, "worlds.create-failed", world));
            }
        });
    }

    /** Unloads the world (saving it) and removes it from worlds.json; the folder stays. */
    void remove(CommandSender sender, String world) {
        if (denyWorldManagement(sender)) return;
        this.messages.send(sender, "worlds.unloading", world);
        CriticalWork.Ticket work = this.critical.begin("world unload " + world);
        CustomWorldCreator.unloadWorld(world, true, this.scheduler, this.worldUnloader(), this::teleportFailed)
                .whenComplete((unloaded, error) -> work.close())
                .whenComplete((unloaded, error) -> this.scheduler.runGlobal(() -> {
                    if (error != null || !unloaded) {
                        if (error != null)
                            this.logger.log(Level.WARNING, "World " + world + " could not be unloaded", error);
                        this.reply(sender, () -> this.messages.send(sender, "worlds.unload-failed", world));
                        return;
                    }
                    this.worldsConfig.removeWorld(world);
                    this.reply(sender, () -> this.messages.send(sender, "worlds.removed", world));
                }));
    }

    /** {@code /worlds delete}: only worlds registered via {@code /worlds generate} (worlds.json). */
    void delete(CommandSender sender, String world) {
        if (this.worldsConfig.getWorld(world) == null) {
            this.messages.send(sender, "worlds.not-registered", world);
            return;
        }
        deleteWorld(sender, world);
    }

    /** {@code /worlds forcedelete}: any world folder (imported, vanilla …), separate permission. */
    void forceDelete(CommandSender sender, String world) {
        if (!sender.hasPermission(FORCE_DELETE_PERMISSION)) {
            this.messages.send(sender, "worlds.forcedelete-denied");
            return;
        }
        deleteWorld(sender, world);
    }

    void deleteWorld(CommandSender sender, String world) {
        if (denyWorldManagement(sender) || denyInvalidWorldName(sender, world)) return;
        this.messages.send(sender, "worlds.deleting", world);
        CriticalWork.Ticket work = this.critical.begin("world deletion " + world);
        CustomWorldCreator.deleteWorld(world, this.scheduler, this.worldUnloader(), this::teleportFailed)
                .whenComplete((deleted, error) -> work.close())
                .whenComplete((deleted, error) -> this.scheduler.runGlobal(() -> {
                    if (error != null || !deleted) {
                        if (error != null)
                            this.logger.log(Level.WARNING, "World " + world + " could not be deleted", error);
                        this.reply(sender, () -> this.messages.send(sender, "worlds.delete-failed", world));
                        return;
                    }
                    this.worldsConfig.removeWorld(world);
                    this.flagRegistry.removeWorld(world);
                    this.reply(sender, () -> this.messages.send(sender, "worlds.deleted", world));
                }));
    }

    boolean denyInvalidWorldName(CommandSender sender, String world) {
        if (CustomWorldCreator.isValidWorldName(world)) return false;
        this.messages.send(sender, "worlds.invalid-name");
        return true;
    }

    boolean denyWorldManagement(CommandSender sender) {
        if (this.platform.supportsWorldManagement()) return false;
        this.messages.send(sender, "worlds.unsupported", this.platform.getName());
        return true;
    }

    /** Only call after {@link #denyWorldManagement(CommandSender)} returned {@code false}. */
    WorldUnloader worldUnloader() {
        return this.platform.getWorldUnloader().orElseThrow();
    }

    /** Runs {@code task} on the sender's thread: the player's entity scheduler or the global region. */
    void reply(CommandSender sender, Runnable task) {
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, task, null);
        } else {
            this.scheduler.runGlobal(task);
        }
    }

    /** Players that could not be moved out of a world before unloading; answered on their own thread. */
    void teleportFailed(Player player) {
        this.scheduler.runOn(player, () -> this.messages.send(player, "worlds.teleport-failed"), null);
    }
}
