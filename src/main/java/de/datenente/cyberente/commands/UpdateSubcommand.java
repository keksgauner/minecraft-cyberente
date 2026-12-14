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
import de.datenente.cyberente.updater.Updater;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;

/**
 * {@code /cyberente update} (permission {@code cyberente.update}). The words after {@code update}:
 *
 * <ul>
 *   <li>none or {@code check}: check now and show the overview ({@link Updater#check})
 *   <li>{@code install <target>}: install the update of one target ({@link Updater#install})
 *   <li>{@code install all}: install every update that can be installed
 * </ul>
 *
 * Anything else shows how to use it, with the targets to choose from.
 */
final class UpdateSubcommand {

    static final String NAME = "update";
    static final String CHECK = "check";
    static final String INSTALL = "install";

    /** {@code args[0]} is {@code update}; the words after it start here. */
    static final int FIRST_WORD = 1;

    final Updater updater;
    final Messages messages;

    UpdateSubcommand(Updater updater, Messages messages) {
        this.updater = updater;
        this.messages = messages;
    }

    void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(Updater.PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        List<String> words = List.of(args).subList(Math.min(FIRST_WORD, args.length), args.length);
        String action = words.isEmpty() ? CHECK : words.getFirst().toLowerCase(Locale.ROOT);
        switch (action) {
            case CHECK -> {
                if (words.size() <= 1) {
                    this.updater.check(sender);
                } else {
                    showUsage(sender);
                }
            }
            case INSTALL -> {
                if (words.size() == 2) {
                    String target = words.get(1);
                    this.updater.install(sender, target);
                } else {
                    showUsage(sender);
                }
            }
            default -> showUsage(sender);
        }
    }

    void showUsage(CommandSender sender) {
        this.messages.send(sender, "updater.usage", String.join(", ", this.updater.targetKeys()));
    }

    /** Targets for {@code install}: every key and {@code all}. */
    List<String> choices() {
        List<String> choices = new ArrayList<>(this.updater.targetKeys());
        choices.add(Updater.ALL);
        return choices;
    }

    LiteralArgumentBuilder<CommandSourceStack> node(Nodes nodes) {
        LiteralArgumentBuilder<CommandSourceStack> update = nodes.literal(NAME, Updater.PERMISSION);
        update.then(nodes.literal(CHECK));
        update.then(nodes.choices(nodes.literal(INSTALL), choices(), null));
        return update;
    }
}
