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

import de.datenente.cyberente.configuration.StorageConfig;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.worlds.CustomGenerator;
import de.datenente.cyberente.utils.worlds.CustomWorldCreator;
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

    /** Deleting worlds that are not registered in storage.json (imported, vanilla ...). */
    static final String FORCE_DELETE_PERMISSION = "cyberente.worlds.forcedelete";

    final Logger logger;
    final StorageConfig storageConfig;
    final ServerPlatform platform;
    final TaskScheduler scheduler;
    final FlagRegistry flagRegistry;

    WorldManagement(
            Logger logger,
            StorageConfig storageConfig,
            ServerPlatform platform,
            TaskScheduler scheduler,
            FlagRegistry flagRegistry) {
        this.logger = logger;
        this.storageConfig = storageConfig;
        this.platform = platform;
        this.scheduler = scheduler;
        this.flagRegistry = flagRegistry;
    }

    void teleport(CommandSender sender, String world) {
        if (!(sender instanceof Player player)) {
            Message.send(sender, "<red>Dieser Befehl kann nur von einem Spieler ausgeführt werden.</red>");
            return;
        }
        World target = Bukkit.getWorld(world);
        if (target == null) {
            Message.send(sender, "<red>Die Welt {0} gibt es nicht.</red>", world);
            return;
        }
        player.teleportAsync(target.getSpawnLocation()).whenComplete((success, error) -> {
            if (error == null && Boolean.TRUE.equals(success)) return;
            if (error != null) this.logger.log(Level.WARNING, "Teleport to world " + world + " failed", error);
            this.reply(player, () -> Message.send(player, "<red>Der Teleport ist fehlgeschlagen.</red>"));
        });
    }

    void generate(CommandSender sender, String world, String environmentName, String generatorName) {
        World.Environment environment;
        try {
            environment = World.Environment.valueOf(environmentName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            Message.send(sender, "<red>Unbekannte Umgebung {0}.</red>", environmentName);
            return;
        }
        CustomGenerator generator;
        try {
            generator = CustomGenerator.valueOf(generatorName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            Message.send(sender, "<red>Unbekannter Generator {0}.</red>", generatorName);
            return;
        }
        // An existing world is fine: generate also imports existing world folders
        if (denyWorldManagement(sender) || denyInvalidWorldName(sender, world)) return;

        Message.send(sender, "Welt {0} wird erstellt \u2026", world);
        // World creation must run on the global region (Canvas: global tick thread)
        this.scheduler.runGlobal(() -> {
            try {
                CustomWorldCreator.createWorld(world, environment, generator);
                this.storageConfig.setWorld(world, environment, generator);
                this.reply(sender, () -> Message.send(sender, "<green>Welt {0} wurde erstellt.</green>", world));
            } catch (RuntimeException ex) {
                this.logger.log(Level.WARNING, "World " + world + " could not be generated", ex);
                this.reply(
                        sender, () -> Message.send(sender, "<red>Welt {0} konnte nicht erstellt werden.</red>", world));
            }
        });
    }

    /** Unloads the world (saving it) and removes it from storage.json; the folder stays. */
    void remove(CommandSender sender, String world) {
        if (denyWorldManagement(sender)) return;
        Message.send(sender, "Welt {0} wird entladen \u2026", world);
        CustomWorldCreator.unloadWorld(world, true, this.scheduler, this.worldUnloader())
                .whenComplete((unloaded, error) -> this.scheduler.runGlobal(() -> {
                    if (error != null || !unloaded) {
                        if (error != null)
                            this.logger.log(Level.WARNING, "World " + world + " could not be unloaded", error);
                        this.reply(
                                sender,
                                () -> Message.send(sender, "<red>Welt {0} konnte nicht entladen werden.</red>", world));
                        return;
                    }
                    this.storageConfig.removeWorld(world);
                    this.reply(sender, () -> Message.send(sender, "<green>Welt {0} wurde entfernt.</green>", world));
                }));
    }

    /** {@code /worlds delete}: only worlds registered via {@code /worlds generate} (storage.json). */
    void delete(CommandSender sender, String world) {
        if (this.storageConfig.getWorld(world) == null) {
            Message.send(
                    sender,
                    "<red>{0} ist keine registrierte Welt.</red> <gray>Andere Welten löscht /worlds forcedelete.</gray>",
                    world);
            return;
        }
        deleteWorld(sender, world);
    }

    /** {@code /worlds forcedelete}: any world folder (imported, vanilla …), separate permission. */
    void forceDelete(CommandSender sender, String world) {
        if (!sender.hasPermission(FORCE_DELETE_PERMISSION)) {
            Message.send(sender, "<red>Du darfst keine nicht registrierten Welten löschen.</red>");
            return;
        }
        deleteWorld(sender, world);
    }

    void deleteWorld(CommandSender sender, String world) {
        if (denyWorldManagement(sender) || denyInvalidWorldName(sender, world)) return;
        Message.send(sender, "Welt {0} wird gelöscht \u2026", world);
        CustomWorldCreator.deleteWorld(world, this.scheduler, this.worldUnloader())
                .whenComplete((deleted, error) -> this.scheduler.runGlobal(() -> {
                    if (error != null || !deleted) {
                        if (error != null)
                            this.logger.log(Level.WARNING, "World " + world + " could not be deleted", error);
                        this.reply(
                                sender,
                                () -> Message.send(sender, "<red>Welt {0} konnte nicht gelöscht werden.</red>", world));
                        return;
                    }
                    this.storageConfig.removeWorld(world);
                    this.flagRegistry.removeWorld(world);
                    this.reply(sender, () -> Message.send(sender, "<green>Welt {0} wurde gelöscht.</green>", world));
                }));
    }

    boolean denyInvalidWorldName(CommandSender sender, String world) {
        if (CustomWorldCreator.isValidWorldName(world)) return false;
        Message.send(sender, "<red>Ungültiger Weltname.</red> <gray>Erlaubt: a-z, 0-9, _ und -</gray>");
        return true;
    }

    boolean denyWorldManagement(CommandSender sender) {
        if (this.platform.supportsWorldManagement()) return false;
        Message.send(
                sender,
                "<red>Welten erstellen, entladen und löschen geht auf {0} nicht.</red>",
                this.platform.getName());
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
}
