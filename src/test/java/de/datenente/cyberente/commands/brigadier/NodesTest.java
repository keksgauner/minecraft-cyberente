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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NodesTest {

    static final Set<String> LABELS = Set.of("vehicle", "av", "cyberente:vehicle");

    String captured;

    int capture(CommandContext<Object> context) {
        this.captured = String.join("|", Nodes.arguments(Nodes.afterLabel(context, context.getInput(), LABELS)));
        return 1;
    }

    String run(String input) throws CommandSyntaxException {
        CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        LiteralCommandNode<Object> root = dispatcher.register(LiteralArgumentBuilder.<Object>literal("vehicle")
                .executes(this::capture)
                .then(LiteralArgumentBuilder.<Object>literal("red").executes(this::capture))
                .then(LiteralArgumentBuilder.<Object>literal("say")
                        .then(RequiredArgumentBuilder.<Object, String>argument("text", StringArgumentType.greedyString())
                                .executes(this::capture))));
        // Alias as redirect and a vanilla-like /execute run
        dispatcher.register(LiteralArgumentBuilder.<Object>literal("av").redirect(root));
        dispatcher.register(LiteralArgumentBuilder.<Object>literal("execute")
                .then(LiteralArgumentBuilder.<Object>literal("run").redirect(dispatcher.getRoot())));
        this.captured = null;
        dispatcher.execute(input, new Object());
        return this.captured;
    }

    @Test
    void argumentsAfterTheCommand() throws CommandSyntaxException {
        assertEquals("", run("vehicle"));
        assertEquals("red", run("vehicle red"));
        assertEquals("say|hallo||welt", run("vehicle say hallo  welt"));
    }

    @Test
    void aliasesAndExecuteRun() throws CommandSyntaxException {
        assertEquals("red", run("av red"));
        assertEquals("red", run("execute run vehicle red"));
        assertEquals("red", run("execute run av red"));
    }

    @Test
    void partialArgumentsKeepTheWordBeingTyped() {
        assertArrayEquals(new String[] {"red", ""}, Nodes.partialArguments(" red "));
        assertArrayEquals(new String[] {""}, Nodes.partialArguments(" "));
        assertArrayEquals(new String[0], Nodes.arguments(""));
    }
}
