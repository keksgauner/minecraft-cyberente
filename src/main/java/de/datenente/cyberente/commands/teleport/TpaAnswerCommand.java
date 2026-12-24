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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /tpaccept [spieler [nummer]]} and {@code /tpdeny [spieler [nummer]]}: answers the request of the player, or
 * the latest one. The number comes from the chat buttons and pins the exact request.
 */
public class TpaAnswerCommand extends Command implements TreeCommand {

    final TpaService service;
    final Messages messages;
    final TpaService.Answer answer;

    TpaAnswerCommand(
            String name,
            String description,
            String usage,
            TpaService.Answer answer,
            TpaService service,
            Messages messages) {
        super(name, description, usage, List.of());
        this.setPermission(TpaService.PERMISSION);
        this.service = service;
        this.messages = messages;
        this.answer = answer;
    }

    public static TpaAnswerCommand accept(TpaService service, Messages messages) {
        return new TpaAnswerCommand(
                "tpaccept",
                messages.raw("command.tpaccept.description"),
                messages.raw("command.tpaccept.usage"),
                TpaService.Answer.ACCEPT,
                service,
                messages);
    }

    public static TpaAnswerCommand deny(TpaService service, Messages messages) {
        return new TpaAnswerCommand(
                "tpdeny",
                messages.raw("command.tpdeny.description"),
                messages.raw("command.tpdeny.usage"),
                TpaService.Answer.DENY,
                service,
                messages);
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }
        long number = args.length == 2 ? number(args[1]) : 0;
        if (args.length > 2 || number < 0) {
            this.messages.send(sender, "common.usage", this.getUsage());
            return true;
        }
        String requesterName = args.length >= 1 ? args[0] : null;
        this.service.answer(player, requesterName, number, this.answer);
        return true;
    }

    /** The request number of a button, -1 if it is none. */
    static long number(String text) {
        try {
            long number = Long.parseLong(text);
            return number > 0 ? number : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler").then(nodes.integer("nummer", 1, Integer.MAX_VALUE)));
    }
}
