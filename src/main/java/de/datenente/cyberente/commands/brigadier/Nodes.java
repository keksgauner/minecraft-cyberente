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

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.Nullable;

/**
 * Builds the Brigadier nodes of one plugin command. Every node runs the command's {@link Command#execute} with
 * the typed words as arguments, so the command classes keep their logic and messages; the tree only adds
 * structure. Java clients get suggestions from it, Bedrock clients (Geyser) get literals as choice lists and
 * player arguments as player pickers.
 */
public final class Nodes {

    static final int SUCCESS = 1;
    /** Between the plugin and the label in the namespaced form, e.g. {@code cyberente:vehicle}. */
    static final char NAMESPACE_SEPARATOR = ':';

    final Command command;
    final Set<String> labels;

    public Nodes(Command command) {
        this.command = command;
        this.labels = labels(command);
    }

    static Set<String> labels(Command command) {
        Set<String> labels = new HashSet<>(command.getAliases());
        labels.add(command.getName());
        return labels;
    }

    /** The command's own literal; only shown to senders with the command's permission. */
    public LiteralArgumentBuilder<CommandSourceStack> root() {
        return Commands.literal(this.command.getName())
                .requires(source -> this.command.testPermissionSilent(source.getSender()))
                .executes(this::run);
    }

    /** A fixed word, e.g. a subcommand. */
    public LiteralArgumentBuilder<CommandSourceStack> literal(String name) {
        return Commands.literal(name).executes(this::run);
    }

    /** A fixed word only shown to senders with the permission. */
    public LiteralArgumentBuilder<CommandSourceStack> literal(String name, String permission) {
        return literal(name).requires(source -> source.getSender().hasPermission(permission));
    }

    /** A player name; Bedrock shows a player picker. Only parsed, the command resolves the name itself. */
    public RequiredArgumentBuilder<CommandSourceStack, PlayerSelectorArgumentResolver> player(String name) {
        return Commands.argument(name, ArgumentTypes.player()).executes(this::run);
    }

    /** A whole number in a range; the client checks the range while typing. */
    public RequiredArgumentBuilder<CommandSourceStack, Integer> integer(String name, int min, int max) {
        return Commands.argument(name, IntegerArgumentType.integer(min, max)).executes(this::run);
    }

    /** Free text up to the end; suggestions come from the command's {@link Command#tabComplete}. */
    public RequiredArgumentBuilder<CommandSourceStack, String> rest(String name) {
        return Commands.argument(name, StringArgumentType.greedyString())
                .suggests(this::suggest)
                .executes(this::run);
    }

    /**
     * Free text up to the end whose suggestions replace the whole text, not only the last word (for example
     * the current text of a sign line, to edit it instead of typing it again).
     */
    public RequiredArgumentBuilder<CommandSourceStack, String> text(String name, TextSuggestions suggestions) {
        return Commands.argument(name, StringArgumentType.greedyString())
                .suggests((context, builder) -> suggestText(context, builder, suggestions))
                .executes(this::run);
    }

    /** Suggestions for {@link #text}: the words typed so far (the last one may be incomplete). */
    @FunctionalInterface
    public interface TextSuggestions {
        List<String> suggest(CommandSender sender, String[] words);
    }

    /** One literal per value below {@code parent}, all with the same (optional) child. */
    public <T extends ArgumentBuilder<CommandSourceStack, T>> T choices(
            T parent, Collection<String> values, @Nullable ArgumentBuilder<CommandSourceStack, ?> child) {
        CommandNode<CommandSourceStack> childNode = child == null ? null : child.build();
        for (String value : values) {
            LiteralArgumentBuilder<CommandSourceStack> literal = literal(value);
            if (childNode != null) literal.then(childNode);
            parent.then(literal);
        }
        return parent;
    }

    int run(CommandContext<CommandSourceStack> context) {
        String[] args = arguments(afterLabel(context, context.getInput(), this.labels));
        this.command.execute(context.getSource().getSender(), this.command.getName(), args);
        return SUCCESS;
    }

    CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        String input = builder.getInput();
        String[] args = partialArguments(afterLabel(context, input, this.labels));
        SuggestionsBuilder last = builder.createOffset(input.lastIndexOf(' ') + 1);
        CommandSender sender = context.getSource().getSender();
        for (String suggestion : this.command.tabComplete(sender, this.command.getName(), args)) {
            last.suggest(suggestion);
        }
        return last.buildFuture();
    }

    CompletableFuture<Suggestions> suggestText(
            CommandContext<CommandSourceStack> context, SuggestionsBuilder builder, TextSuggestions suggestions) {
        String[] words = partialArguments(afterLabel(context, builder.getInput(), this.labels));
        String typed = builder.getRemainingLowerCase();
        for (String suggestion : suggestions.suggest(context.getSource().getSender(), words)) {
            if (suggestion.toLowerCase(Locale.ROOT).startsWith(typed)) builder.suggest(suggestion);
        }
        return builder.buildFuture();
    }

    /**
     * The text after the command's literal (name, alias or namespaced form) in {@code input}. Aliases that
     * Brigadier resolves as redirects leave the literal in a parent context; then the deepest context starts
     * right after it.
     */
    static String afterLabel(CommandContext<?> context, String input, Set<String> labels) {
        CommandContext<?> deepest = context;
        for (CommandContext<?> current = context; current != null; current = current.getChild()) {
            deepest = current;
            for (ParsedCommandNode<?> parsed : current.getNodes()) {
                if (parsed.getNode() instanceof LiteralCommandNode<?> literal
                        && labels.contains(withoutNamespace(literal.getLiteral().toLowerCase(Locale.ROOT)))) {
                    return input.substring(
                            Math.min(input.length(), parsed.getRange().getEnd()));
                }
            }
        }
        return input.substring(Math.min(input.length(), deepest.getRange().getStart()));
    }

    /** The label of a namespaced form; the namespace is the plugin that registered the command. */
    private static String withoutNamespace(String literal) {
        return literal.substring(literal.indexOf(NAMESPACE_SEPARATOR) + 1);
    }

    /** Arguments like Bukkit splits them: at single spaces, without trailing empty words. */
    static String[] arguments(String afterLabel) {
        String text = afterLabel.startsWith(" ") ? afterLabel.substring(1) : afterLabel;
        if (text.isEmpty()) return new String[0];
        return text.split(" ");
    }

    /** Arguments while typing: the last (maybe empty) word is the one being completed. */
    static String[] partialArguments(String afterLabel) {
        String text = afterLabel.startsWith(" ") ? afterLabel.substring(1) : afterLabel;
        return text.split(" ", -1);
    }
}
