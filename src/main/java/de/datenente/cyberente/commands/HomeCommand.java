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
package de.datenente.cyberente.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.database.HomeDatabase;
import de.datenente.cyberente.hibernate.mappings.SQLHome;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Database work runs async on the DB executor; every callback hops back to the player's entity
 * scheduler before touching the Bukkit API (messages, teleport).
 */
public class HomeCommand extends Command implements TreeCommand {
    static final int MAX_HOMES = 3;
    /** Subcommand names; a home with one of these names could never be teleported to. */
    static final Set<String> RESERVED_NAMES = Set.of("set", "delete", "list");
    /** Letters, digits, '_' and '-' only: no MiniMessage tags in names that are echoed back. */
    static final Pattern HOME_NAME = Pattern.compile("[\\p{L}\\p{N}_-]{1,32}");

    final Databases databases;
    final TaskScheduler scheduler;
    final Messages messages;

    public HomeCommand(Databases databases, TaskScheduler scheduler, Messages messages) {
        super(
                "home",
                messages.raw("command.home.description"),
                messages.raw("command.home.usage"), List.of());
        this.setPermission("cyberente.home");
        this.databases = databases;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }

        HomeDatabase homeDatabase = this.databases.getHomeDatabase();
        UUID uuid = player.getUniqueId();

        if (args.length == 1) {
            String type = args[0].toLowerCase();

            if (type.equals("list")) {
                homeDatabase
                        .getHomes(uuid)
                        .whenComplete((homes, error) -> this.onPlayerThread(player, () -> {
                            if (error != null) {
                                this.messages.send(player, "common.database-unavailable");
                                return;
                            }
                            if (homes.isEmpty()) {
                                this.messages.send(player, "home.none");
                                return;
                            }

                            this.messages.send(
                                    player,
                                    "home.list",
                                    homes.size(),
                                    MAX_HOMES,
                                    String.join(
                                            ", ",
                                            homes.stream()
                                                    .map(SQLHome::getHomeName)
                                                    .toList()));
                        }));
                return true;
            }

            // "/home set" or "/home delete" without a name: show the usage, not "home not found"
            if (RESERVED_NAMES.contains(type)) {
                sendUsage(player);
                return true;
            }

            if (!isValidHomeName(type)) {
                this.messages.send(player, "home.invalid-name");
                return true;
            }

            homeDatabase
                    .getHome(uuid, type)
                    .whenComplete((optionalHome, error) -> this.onPlayerThread(player, () -> {
                        if (error != null) {
                            this.messages.send(player, "common.database-unavailable");
                            return;
                        }
                        if (optionalHome.isEmpty()) {
                            this.messages.send(player, "home.not-found", type);
                            return;
                        }
                        SQLHome sqlHome = optionalHome.get();

                        World world = Bukkit.getWorld(sqlHome.getWorldName());
                        if (world == null) {
                            this.messages.send(
                                    player,
                                    "home.world-not-loaded",
                                    type);
                            return;
                        }

                        Location location = new Location(
                                world,
                                sqlHome.getX(),
                                sqlHome.getY(),
                                sqlHome.getZ(),
                                sqlHome.getYaw(),
                                sqlHome.getPitch());
                        player.teleportAsync(location);
                        this.messages.send(
                                player,
                                "home.teleport",
                                sqlHome.getHomeName());
                    }));
            return true;
        }

        if (args.length == 2) {
            String type = args[0].toLowerCase();
            String homeName = HomeDatabase.normalizeHomeName(args[1]);

            if (homeName.isEmpty()) {
                this.messages.send(player, "home.missing-name");
                return true;
            }
            if (!isValidHomeName(homeName)) {
                this.messages.send(player, "home.invalid-name");
                return true;
            }

            if (type.equals("set")) {
                if (RESERVED_NAMES.contains(homeName)) {
                    this.messages.send(
                            player,
                            "home.reserved",
                            homeName);
                    return true;
                }
                // Read the location here, on the player's thread
                Location location = player.getLocation();
                homeDatabase
                        .createOrUpdate(
                                uuid,
                                homeName,
                                location.getWorld().getName(),
                                location.getX(),
                                location.getY(),
                                location.getZ(),
                                location.getYaw(),
                                location.getPitch(),
                                MAX_HOMES)
                        .whenComplete((result, error) -> this.onPlayerThread(player, () -> {
                            if (error != null) {
                                this.messages.send(player, "common.database-unavailable");
                                return;
                            }
                            if (result == HomeDatabase.SetHomeResult.LIMIT_REACHED) {
                                this.messages.send(
                                        player,
                                        "home.limit",
                                        MAX_HOMES);
                                return;
                            }
                            this.messages.send(player, "home.saved", homeName);
                        }));
                return true;
            }

            if (type.equals("delete")) {
                homeDatabase
                        .deleteHome(uuid, homeName)
                        .whenComplete((deleted, error) -> this.onPlayerThread(player, () -> {
                            if (error != null) {
                                this.messages.send(player, "common.database-unavailable");
                                return;
                            }
                            if (!deleted) {
                                this.messages.send(
                                        player, "home.not-found", homeName);
                                return;
                            }
                            this.messages.send(player, "home.deleted", homeName);
                        }));
                return true;
            }
        }

        sendUsage(player);
        return true;
    }

    void sendUsage(Player player) {
        this.messages.send(player, "home.usage");
    }

    static boolean isValidHomeName(String homeName) {
        return HOME_NAME.matcher(homeName).matches();
    }

    /** Runs {@code task} on the player's entity scheduler; dropped if the player is gone. */
    void onPlayerThread(Player player, Runnable task) {
        this.scheduler.runOn(player, task, null);
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!(sender instanceof Player player)) {
            return List.of();
        }

        // Cached per player (refreshed on join and after set/delete), no DB query per keystroke
        List<String> homeNames = this.databases.getHomeDatabase().getCachedHomeNames(player.getUniqueId());

        if (args.length == 1) {
            List<String> suggestions = new ArrayList<>(homeNames);
            suggestions.addAll(List.of("set", "delete", "list"));
            return Message.filter(suggestions, args[0]);
        }

        if (args.length == 2) {
            String type = args[0].toLowerCase();
            if (type.equals("set") || type.equals("delete")) {
                return Message.filter(homeNames, args[1]);
            }
        }

        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.literal("set").then(nodes.rest("name")));
        root.then(nodes.literal("delete").then(nodes.rest("name")));
        root.then(nodes.literal("list"));
        root.then(nodes.rest("name"));
    }
}
