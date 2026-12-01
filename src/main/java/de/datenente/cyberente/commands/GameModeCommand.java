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
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/** {@code /gm <mode> [player]}: changes the game mode of oneself or another online player. */
public class GameModeCommand extends Command implements TreeCommand {

    static final List<String> MODES = List.of("survival", "creative", "adventure", "spectator");
    /** Everything {@link #parse} understands, as choices for the command tree. */
    static final List<String> INPUTS =
            List.of("survival", "creative", "adventure", "spectator", "s", "c", "a", "sp", "0", "1", "2", "3");

    final TaskScheduler scheduler;

    public GameModeCommand(TaskScheduler scheduler) {
        super("gm", "Spielmodus ändern", "/gm <survival|creative|adventure|spectator> [spieler]", List.of());
        this.setPermission("cyberente.gamemode");
        this.scheduler = scheduler;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        GameMode mode = args.length == 1 || args.length == 2 ? parse(args[0]) : null;
        if (mode == null) {
            Message.send(sender, "<red>Benutze {0}</red> <gray>(auch 0-3, s, c, a, sp)</gray>", this.getUsage());
            return true;
        }

        Player target;
        if (args.length == 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                Message.send(sender, "<red>Der Spieler {0} ist nicht online.</red>", args[1]);
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            Message.send(sender, "<red>Von der Konsole: {0}</red>", "/gm <modus> <spieler>");
            return true;
        }

        String name = displayName(mode);
        // Folia: the game mode belongs to the target's region thread
        this.scheduler.runOn(
                target,
                () -> {
                    target.setGameMode(mode);
                    Message.send(target, "<green>Dein Spielmodus ist jetzt {0}.</green>", name);
                    if (!target.equals(sender)) {
                        reply(sender, "<green>Spielmodus von {0} ist jetzt {1}.</green>", target.getName(), name);
                    }
                },
                () -> reply(sender, "<red>Der Spieler {0} ist nicht mehr online.</red>", target.getName()));
        return true;
    }

    /** Answers the sender in its own thread (a player belongs to its own region on Folia). */
    void reply(CommandSender sender, String message, Object... replacements) {
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, () -> Message.send(player, message, replacements), null);
        } else {
            Message.send(sender, message, replacements);
        }
    }

    /** Game mode from its name, a short form (s, c, a, sp) or its number (0-3); null if unknown. */
    static @Nullable GameMode parse(String input) {
        return switch (input.toLowerCase(Locale.ROOT)) {
            case "0", "s", "survival" -> GameMode.SURVIVAL;
            case "1", "c", "creative" -> GameMode.CREATIVE;
            case "2", "a", "adventure" -> GameMode.ADVENTURE;
            case "3", "sp", "spectator" -> GameMode.SPECTATOR;
            default -> null;
        };
    }

    static String displayName(GameMode mode) {
        return switch (mode) {
            case SURVIVAL -> "Überleben";
            case CREATIVE -> "Kreativ";
            case ADVENTURE -> "Abenteuer";
            case SPECTATOR -> "Zuschauer";
        };
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender)) return List.of();
        if (args.length == 1) return Message.filter(MODES, args[0]);
        if (args.length == 2) {
            List<String> names =
                    Bukkit.getOnlinePlayers().stream().map(HumanEntity::getName).toList();
            return Message.filter(names, args[1]);
        }
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, INPUTS, nodes.player("spieler"));
    }
}
