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
package de.datenente.cyberente.commands.staff;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.Replies;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * An OP command {@code /<name> [spieler]} that does something to oneself or to another online player: the action runs
 * on the target's thread (Folia), the answers on the receivers' threads.
 */
abstract class PlayerTargetCommand extends Command implements TreeCommand {

    /** Messages after the action: to the target, and to the sender if it is someone else ({0} = target). */
    record Keys(String self, String other) {}

    final TaskScheduler scheduler;
    final Messages messages;

    PlayerTargetCommand(
            String name,
            String description,
            String usage,
            String permission,
            TaskScheduler scheduler,
            Messages messages) {
        super(name, description, usage, List.of());
        this.setPermission(permission);
        this.scheduler = scheduler;
        this.messages = messages;
    }

    /** Applies the action on the target's thread and returns the messages to send. */
    abstract Keys apply(Player target);

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length > 1) {
            this.messages.send(sender, "common.usage", this.getUsage());
            return true;
        }
        Player target;
        if (args.length == 1) {
            String targetName = args[0];
            target = Bukkit.getPlayerExact(targetName);
            if (target == null) {
                this.messages.send(sender, "common.player-offline", targetName);
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            this.messages.send(sender, "common.usage", this.getUsage());
            return true;
        }
        this.scheduler.runOn(
                target,
                () -> {
                    Keys keys = apply(target);
                    this.messages.send(target, keys.self());
                    if (!target.equals(sender)) {
                        Replies.send(this.scheduler, this.messages, sender, keys.other(), target.getName());
                    }
                },
                () -> Replies.send(this.scheduler, this.messages, sender, "common.player-left", target.getName()));
        return true;
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler"));
    }
}
