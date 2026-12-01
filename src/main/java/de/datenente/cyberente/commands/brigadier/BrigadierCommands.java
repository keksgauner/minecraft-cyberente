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
package de.datenente.cyberente.commands.brigadier;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import org.bukkit.command.Command;

/**
 * Registers the plugin commands through Paper's Brigadier API (lifecycle event {@code COMMANDS}), so the
 * client gets the whole tree: Java shows it while typing, Geyser turns it into Bedrock's command list with
 * choice lists. Permissions are checked in the tree, so players only see what they may use.
 */
public final class BrigadierCommands {

    static final String FREE_TEXT = "argumente";

    private BrigadierCommands() {}

    public static void register(Commands registrar, List<Command> commands) {
        for (Command command : commands) {
            Nodes nodes = new Nodes(command);
            LiteralArgumentBuilder<CommandSourceStack> root = nodes.root();
            if (command instanceof TreeCommand tree) {
                tree.arguments(root, nodes);
            } else {
                root.then(nodes.rest(FREE_TEXT));
            }
            registrar.register(root.build(), command.getDescription(), command.getAliases());
        }
    }
}
