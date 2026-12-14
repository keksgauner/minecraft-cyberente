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
import org.bukkit.command.CommandSender;

/**
 * {@code /cyberente update [check|install <target|all>]} (permission {@code cyberente.update}): shows the update
 * overview or installs updates ({@link Updater}).
 */
final class UpdateSubcommand {

    static final String NAME = "update";
    static final String CHECK = "check";
    static final String INSTALL = "install";

    /** Positions in {@code /cyberente update install <target>}. */
    static final int ACTION_INDEX = 1;

    static final int TARGET_INDEX = 2;
    static final int MAX_ARGUMENTS = 3;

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
        String action = args.length > ACTION_INDEX ? args[ACTION_INDEX] : CHECK;
        if (CHECK.equalsIgnoreCase(action) && args.length <= TARGET_INDEX) {
            this.updater.check(sender);
        } else if (INSTALL.equalsIgnoreCase(action) && args.length == MAX_ARGUMENTS) {
            String target = args[TARGET_INDEX];
            this.updater.install(sender, target);
        } else {
            this.messages.send(sender, "updater.usage", String.join("|", choices()));
        }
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
