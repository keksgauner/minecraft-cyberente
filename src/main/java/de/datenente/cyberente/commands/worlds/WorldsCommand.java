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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.configuration.StorageConfig;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.worlds.CustomGenerator;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /worlds}: only parses the arguments and hands over to {@link WorldManagement} (the worlds
 * themselves) and {@link WorldGroups} (listing, world groups).
 */
public class WorldsCommand extends Command implements TreeCommand {

    final WorldManagement management;
    final WorldGroups groups;
    final StorageConfig storageConfig;

    public WorldsCommand(
            Logger logger,
            StorageConfig storageConfig,
            ServerPlatform platform,
            TaskScheduler scheduler,
            FlagRegistry flagRegistry) {
        super("worlds", "Welten verwalten", "/worlds", List.of("w"));
        this.setPermission("cyberente.worlds");
        this.storageConfig = storageConfig;
        this.management = new WorldManagement(logger, storageConfig, platform, scheduler, flagRegistry);
        this.groups = new WorldGroups(storageConfig);
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!dispatch(sender, args)) usage(sender);
        return true;
    }

    /** False if the arguments match no subcommand. */
    boolean dispatch(CommandSender sender, String[] args) {
        if (args.length == 0) return false;
        String type = args[0].toLowerCase(Locale.ROOT);
        switch (args.length) {
            case 1 -> {
                switch (type) {
                    case "list" -> this.groups.listWorlds(sender);
                    case "groups" -> this.groups.listGroups(sender);
                    default -> {
                        return false;
                    }
                }
            }
            case 2 -> {
                String world = args[1].toLowerCase(Locale.ROOT);
                switch (type) {
                    case "tp" -> this.management.teleport(sender, world);
                    case "remove" -> this.management.remove(sender, world);
                    case "delete" -> this.management.delete(sender, world);
                    case "forcedelete" -> this.management.forceDelete(sender, world);
                    default -> {
                        return false;
                    }
                }
            }
            case 3 -> {
                if (!type.equals("groups")) return false;
                String group = args[2].toLowerCase(Locale.ROOT);
                switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "add" -> this.groups.addGroup(sender, group);
                    case "remove" -> this.groups.removeGroup(sender, group);
                    default -> {
                        return false;
                    }
                }
            }
            case 4 -> {
                switch (type) {
                    case "generate" ->
                        this.management.generate(sender, args[1].toLowerCase(Locale.ROOT), args[2], args[3]);
                    case "group" -> {
                        String group = args[1].toLowerCase(Locale.ROOT);
                        String world = args[3].toLowerCase(Locale.ROOT);
                        switch (args[2].toLowerCase(Locale.ROOT)) {
                            case "add" -> this.groups.addWorld(sender, group, world);
                            case "remove" -> this.groups.removeWorld(sender, group, world);
                            default -> {
                                return false;
                            }
                        }
                    }
                    default -> {
                        return false;
                    }
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    static void usage(CommandSender sender) {
        Message.send(sender, "<gold>Nutzung:</gold>");
        Message.send(sender, "<gray>/worlds list \u00B7 /worlds groups</gray>");
        Message.send(sender, "<gray>/worlds <tp|remove|delete|forcedelete> <welt></gray>");
        Message.send(sender, "<gray>/worlds generate <welt> <environment> <generator></gray>");
        Message.send(sender, "<gray>/worlds groups <add|remove> <gruppe></gray>");
        Message.send(sender, "<gray>/worlds group <gruppe> <add|remove> <welt></gray>");
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender)) {
            return List.of();
        }

        if (args.length == 1) {
            return Message.filter(
                    List.of("tp", "generate", "remove", "delete", "forcedelete", "list", "groups", "group"), args[0]);
        }

        if (args.length == 2) {
            String type = args[0].toLowerCase(Locale.ROOT);
            if (type.equals("delete")) {
                return Message.filter(
                        this.storageConfig.getWorlds().keySet().stream().toList(), args[1]);
            }
            if (type.equals("tp") || type.equals("generate") || type.equals("remove") || type.equals("forcedelete")) {
                return Message.filter(
                        Bukkit.getWorlds().stream().map(World::getName).toList(), args[1]);
            }
            if (type.equals("groups")) {
                return Message.filter(List.of("add", "remove"), args[1]);
            }
            if (type.equals("group")) {
                return Message.filter(
                        this.storageConfig.getWorldGroups().keySet().stream().toList(), args[1]);
            }
        }

        if (args.length == 3) {
            String type = args[0].toLowerCase(Locale.ROOT);
            String action = args[1].toLowerCase(Locale.ROOT);
            if (type.equals("generate")) {
                return Message.filter(
                        Arrays.stream(World.Environment.values())
                                .map(World.Environment::name)
                                .toList(),
                        args[2]);
            }
            if (type.equals("groups") && action.equals("remove")) {
                return Message.filter(
                        this.storageConfig.getWorldGroups().keySet().stream().toList(), args[2]);
            }
            if (type.equals("group")) {
                return Message.filter(List.of("add", "remove"), args[2]);
            }
        }

        if (args.length == 4) {
            String type = args[0].toLowerCase(Locale.ROOT);
            if (type.equals("generate")) {
                return Message.filter(
                        Arrays.stream(CustomGenerator.values())
                                .map(CustomGenerator::name)
                                .toList(),
                        args[3]);
            }
            if (type.equals("group")) {
                return Message.filter(
                        Bukkit.getWorlds().stream().map(World::getName).toList(), args[3]);
            }
        }

        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (String subcommand : List.of("tp", "generate", "remove", "delete", "list", "groups", "group")) {
            root.then(nodes.literal(subcommand).then(nodes.rest("argumente")));
        }
        root.then(nodes.literal("forcedelete", WorldManagement.FORCE_DELETE_PERMISSION)
                .then(nodes.rest("argumente")));
    }
}
