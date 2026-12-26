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
import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.worlds.WorldTypes;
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

    static final List<String> SUBCOMMANDS =
            List.of("tp", "generate", "remove", "delete", "forcedelete", "list", "groups", "group");

    static final List<String> ACTIONS = List.of("add", "remove");

    static final List<String> ENVIRONMENTS = Arrays.stream(World.Environment.values())
            .map(World.Environment::name)
            .toList();

    final WorldManagement management;
    final WorldGroups groups;
    final WorldsConfig worldsConfig;
    private final WorldTypes worldTypes;

    final Messages messages;

    public WorldsCommand(
            Logger logger,
            WorldsConfig worldsConfig,
            WorldTypes worldTypes,
            ServerPlatform platform,
            TaskScheduler scheduler,
            FlagRegistry flagRegistry,
            CriticalWork critical,
            Messages messages) {
        super("worlds", messages.raw("command.worlds.description"), messages.raw("command.worlds.usage"), List.of("w"));
        this.setPermission("cyberente.worlds");
        this.worldsConfig = worldsConfig;
        this.worldTypes = worldTypes;
        this.management = new WorldManagement(
                logger, worldsConfig, worldTypes, platform, scheduler, flagRegistry, critical, messages);
        this.groups = new WorldGroups(worldsConfig, messages);
        this.messages = messages;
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
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        return switch (args.length) {
            case 1 -> list(sender, subcommand);
            case 2 -> manageWorld(sender, subcommand, args[1].toLowerCase(Locale.ROOT));
            case 3 ->
                subcommand.equals("groups")
                        && manageGroups(sender, args[1].toLowerCase(Locale.ROOT), args[2].toLowerCase(Locale.ROOT));
            case 4 ->
                switch (subcommand) {
                    case "generate" -> {
                        String world = args[1].toLowerCase(Locale.ROOT);
                        String environment = args[2];
                        String generator = args[3];
                        this.management.generate(sender, world, environment, generator);
                        yield true;
                    }
                    case "group" -> {
                        String group = args[1].toLowerCase(Locale.ROOT);
                        String action = args[2].toLowerCase(Locale.ROOT);
                        String world = args[3].toLowerCase(Locale.ROOT);
                        yield manageGroupWorlds(sender, group, action, world);
                    }
                    default -> false;
                };
            default -> false;
        };
    }

    /** {@code /worlds list} and {@code /worlds groups}. */
    boolean list(CommandSender sender, String subcommand) {
        switch (subcommand) {
            case "list" -> this.groups.listWorlds(sender);
            case "groups" -> this.groups.listGroups(sender);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** {@code /worlds tp|remove|delete|forcedelete <world>}. */
    boolean manageWorld(CommandSender sender, String subcommand, String world) {
        switch (subcommand) {
            case "tp" -> this.management.teleport(sender, world);
            case "remove" -> this.management.remove(sender, world);
            case "delete" -> this.management.delete(sender, world);
            case "forcedelete" -> this.management.forceDelete(sender, world);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** {@code /worlds groups add|remove <group>}. */
    boolean manageGroups(CommandSender sender, String action, String group) {
        switch (action) {
            case "add" -> this.groups.addGroup(sender, group);
            case "remove" -> this.groups.removeGroup(sender, group);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** {@code /worlds group <group> add|remove <world>}. */
    boolean manageGroupWorlds(CommandSender sender, String group, String action, String world) {
        switch (action) {
            case "add" -> this.groups.addWorld(sender, group, world);
            case "remove" -> this.groups.removeWorld(sender, group, world);
            default -> {
                return false;
            }
        }
        return true;
    }

    void usage(CommandSender sender) {
        this.messages.send(sender, "worlds.usage");
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender) || args.length == 0) return List.of();
        // The word being typed; earlier words decide what fits there
        String typed = args[args.length - 1];
        if (args.length == 1) return Message.filter(SUBCOMMANDS, typed);

        String subcommand = args[0].toLowerCase(Locale.ROOT);
        List<String> worlds = Bukkit.getWorlds().stream().map(World::getName).toList();
        List<String> groups =
                this.worldsConfig.getWorldGroups().keySet().stream().toList();
        if (args.length == 2) {
            return switch (subcommand) {
                case "delete" ->
                    Message.filter(
                            this.worldsConfig.getWorlds().keySet().stream().toList(), typed);
                case "tp", "generate", "remove", "forcedelete" -> Message.filter(worlds, typed);
                case "groups" -> Message.filter(ACTIONS, typed);
                case "group" -> Message.filter(groups, typed);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            String action = args[1].toLowerCase(Locale.ROOT);
            if (subcommand.equals("generate")) return Message.filter(ENVIRONMENTS, typed);
            if (subcommand.equals("groups") && action.equals("remove")) return Message.filter(groups, typed);
            if (subcommand.equals("group")) return Message.filter(ACTIONS, typed);
        }
        if (args.length == 4) {
            if (subcommand.equals("generate")) return Message.filter(this.worldTypes.ids(), typed);
            if (subcommand.equals("group")) return Message.filter(worlds, typed);
        }
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (String subcommand : SUBCOMMANDS) {
            if (subcommand.equals("forcedelete")) continue;
            root.then(nodes.literal(subcommand).then(nodes.rest("argumente")));
        }
        root.then(nodes.literal("forcedelete", WorldManagement.FORCE_DELETE_PERMISSION)
                .then(nodes.rest("argumente")));
    }
}
