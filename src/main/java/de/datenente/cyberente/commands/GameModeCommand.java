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
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/** {@code /gm <mode> [player]}: changes the game mode of oneself or another online player. */
public class GameModeCommand extends Command implements TreeCommand {

    /** Everything {@link #parse} understands, as choices for the command tree. */
    static final List<String> INPUTS =
            List.of("survival", "creative", "adventure", "spectator", "s", "c", "a", "sp", "0", "1", "2", "3");

    final TaskScheduler scheduler;

    final Messages messages;

    public GameModeCommand(TaskScheduler scheduler, Messages messages) {
        super("gm", messages.raw("command.gm.description"), messages.raw("command.gm.usage"), List.of());
        this.setPermission("cyberente.gamemode");
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        String modeName = args.length == 1 || args.length == 2 ? args[0] : null;
        String targetName = args.length == 2 ? args[1] : null;
        GameMode mode = modeName == null ? null : parse(modeName);
        if (mode == null) {
            this.messages.send(sender, "gamemode.usage", this.getUsage());
            return true;
        }

        Player target;
        if (targetName != null) {
            target = Bukkit.getPlayerExact(targetName);
            if (target == null) {
                this.messages.send(sender, "common.player-offline", targetName);
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            this.messages.send(sender, "gamemode.console");
            return true;
        }

        String name = displayName(mode);
        // Folia: the game mode belongs to the target's region thread
        this.scheduler.runOn(
                target,
                () -> {
                    target.setGameMode(mode);
                    this.messages.send(target, "gamemode.changed", name);
                    if (!target.equals(sender)) {
                        reply(sender, "gamemode.changed-other", target.getName(), name);
                    }
                },
                () -> reply(sender, "common.player-left", target.getName()));
        return true;
    }

    /** Answers the sender in its own thread (a player belongs to its own region on Folia). */
    void reply(CommandSender sender, String key, Object... replacements) {
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, () -> this.messages.send(player, key, replacements), null);
        } else {
            this.messages.send(sender, key, replacements);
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

    String displayName(GameMode mode) {
        return this.messages.raw("gamemode.name." + mode.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, INPUTS, nodes.player("spieler"));
    }
}
