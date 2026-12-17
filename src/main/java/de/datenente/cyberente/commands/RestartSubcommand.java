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
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.restart.Countdown;
import de.datenente.cyberente.restart.ServerRestart;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.OptionalInt;
import org.bukkit.command.CommandSender;

/**
 * {@code /cyberente restart [seconds|cancel]} (permission {@code cyberente.restart}): restart countdown with
 * broadcasts, {@code cancel} stops it ({@link ServerRestart}).
 */
final class RestartSubcommand {

    static final String NAME = "restart";
    static final String CANCEL = "cancel";
    static final String SECONDS = "sekunden";

    /** Position of {@code seconds|cancel}. */
    static final int ARGUMENT_INDEX = 1;

    static final int MAX_ARGUMENTS = 2;

    final ServerRestart restart;
    final Messages messages;

    RestartSubcommand(ServerRestart restart, Messages messages) {
        this.restart = restart;
        this.messages = messages;
    }

    void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ServerRestart.PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        if (args.length > MAX_ARGUMENTS) {
            usage(sender);
            return;
        }
        if (args.length <= ARGUMENT_INDEX) {
            this.restart.start(sender, this.restart.defaultSeconds());
            return;
        }
        String argument = args[ARGUMENT_INDEX];
        if (CANCEL.equalsIgnoreCase(argument)) {
            this.restart.cancel(sender);
            return;
        }
        OptionalInt seconds = Countdown.parseSeconds(argument);
        if (seconds.isPresent()) {
            this.restart.start(sender, seconds.getAsInt());
        } else {
            usage(sender);
        }
    }

    void usage(CommandSender sender) {
        this.messages.send(sender, "restart.usage", Countdown.MIN_SECONDS, Countdown.MAX_SECONDS);
    }

    LiteralArgumentBuilder<CommandSourceStack> node(Nodes nodes) {
        LiteralArgumentBuilder<CommandSourceStack> node = nodes.literal(NAME, ServerRestart.PERMISSION);
        node.then(nodes.literal(CANCEL));
        node.then(nodes.integer(SECONDS, Countdown.MIN_SECONDS, Countdown.MAX_SECONDS));
        return node;
    }
}
