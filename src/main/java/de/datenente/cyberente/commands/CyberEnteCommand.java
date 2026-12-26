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
import de.datenente.cyberente.commands.help.HelpTopics;
import de.datenente.cyberente.menu.HelpMenu;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.updater.Updater;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.updater.server.ServerCommands;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /cyberente [help|hilfe] [topic]}: lists the plugin commands and help topics the sender may use, or
 * shows a short guide for a feature without a command of its own ({@link HelpTopics}).
 *
 * <p>{@code /cyberente update ...} (overview of its subcommands: {@code /cyberente update [help]}) and
 * {@code /cyberente restart [seconds|cancel]} are handled by {@link UpdateSubcommand} and {@link RestartSubcommand};
 * the command list shows them as {@link #SUBCOMMANDS}.
 *
 * <p>Bedrock players get the help as dialogs ({@link HelpMenu}): the chat help relies on click and
 * hover events, which Bedrock does not have.
 */
public class CyberEnteCommand extends Command implements TreeCommand {

    static final List<String> HELP = List.of("help", "hilfe");
    /** Tokens in messages.json for fixed names inside click arguments (placeholders do not work there). */
    static final String COMMAND_TOKEN = "%command%";

    static final String TOPIC_TOKEN = "%topic%";
    static final String LINE_TOKEN = "%line%";

    /**
     * A subcommand of {@code /cyberente} with its own permission, listed with the plugin commands.
     *
     * @param name the words after the slash, e.g. {@code cyberente update}
     */
    public record Subcommand(String name, String permission, String descriptionKey, String usageKey) {}

    /** {@code /cyberente update}, {@code update server} and {@code /cyberente restart} in the command list (chat and Bedrock dialog). */
    public static final List<Subcommand> SUBCOMMANDS = List.of(
            new Subcommand(
                    "cyberente update",
                    Updater.PERMISSION,
                    "command.cyberente.update.summary",
                    "command.cyberente.update.syntax"),
            new Subcommand(
                    "cyberente update server",
                    ServerCommands.PERMISSION,
                    "command.cyberente.update-server.summary",
                    "command.cyberente.update-server.syntax"),
            new Subcommand(
                    "cyberente restart",
                    ServerRestart.PERMISSION,
                    "command.cyberente.restart.description",
                    "command.cyberente.restart.usage"));

    /** All plugin commands by name, replaced as a whole by {@link #addCommands}. */
    private volatile List<Command> commands;

    private final HelpTopics topics;

    final HelpMenu helpMenu;
    final BedrockPlayers bedrockPlayers;
    final UpdateSubcommand update;
    final RestartSubcommand restart;
    final Messages messages;

    /**
     * @param commands the other plugin commands, as registered in {@code CyberEnte#registerCommands}
     */
    public CyberEnteCommand(
            List<Command> commands,
            HelpTopics topics,
            HelpMenu helpMenu,
            BedrockPlayers bedrockPlayers,
            UpdaterModule updater,
            ServerRestart restart,
            Messages messages) {
        super(
                "cyberente",
                messages.raw("command.cyberente.description"),
                messages.raw("command.cyberente.usage"),
                List.of("ce"));
        this.setPermission("cyberente.help");
        this.commands = List.of();
        addCommands(commands);
        this.topics = topics;
        this.helpMenu = helpMenu;
        this.bedrockPlayers = bedrockPlayers;
        this.update = new UpdateSubcommand(updater, messages, helpMenu, bedrockPlayers);
        this.restart = new RestartSubcommand(restart, messages);
        this.messages = messages;
    }

    /** Lists the commands of another plugin in the help; that plugin registers them itself. */
    public final synchronized void addCommands(List<Command> added) {
        this.commands = Stream.concat(this.commands.stream(), added.stream())
                .sorted(Comparator.comparing(Command::getName))
                .toList();
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        String subcommand = args.length >= 1 ? args[0] : HELP.getFirst();
        if (UpdateSubcommand.NAME.equalsIgnoreCase(subcommand)) {
            this.update.execute(sender, args);
            return true;
        }
        if (RestartSubcommand.NAME.equalsIgnoreCase(subcommand)) {
            this.restart.execute(sender, args);
            return true;
        }
        String topicName = args.length == 2 ? args[1] : null;
        Player bedrockPlayer = sender instanceof Player player && this.bedrockPlayers.isBedrock(player) ? player : null;
        if (args.length <= 1 && isHelp(subcommand)) {
            if (bedrockPlayer != null) {
                this.helpMenu.open(bedrockPlayer, this.commands);
            } else {
                sendOverview(sender);
            }
        } else if (topicName != null && isHelp(subcommand)) {
            Optional<HelpTopics.Topic> topic =
                    this.topics.find(topicName).filter(t -> t.visibleFor(sender::hasPermission));
            if (topic.isPresent() && bedrockPlayer != null) {
                this.helpMenu.topic(bedrockPlayer, topic.get(), this.commands);
            } else if (topic.isPresent()) {
                sendTopic(sender, topic.get());
            } else {
                this.messages.send(sender, "help.unknown-topic", topicName);
                sender.sendMessage(topicList(sender));
            }
        } else {
            this.messages.send(sender, "common.usage", this.getUsage());
        }
        return true;
    }

    void sendOverview(CommandSender sender) {
        this.messages.send(sender, "help.header");
        for (Command command : this.commands) {
            if (!command.testPermissionSilent(sender)) continue;
            // The name is a fixed command name, so it may go into the raw click argument
            String template = this.messages.raw("help.command").replace(COMMAND_TOKEN, command.getName());
            sender.sendMessage(Message.text(template, command.getDescription(), hover(command)));
        }
        for (Subcommand subcommand : SUBCOMMANDS) {
            if (!sender.hasPermission(subcommand.permission())) continue;
            // Fixed words, so they may go into the raw click argument
            String template = this.messages.raw("help.command").replace(COMMAND_TOKEN, subcommand.name());
            Component hover = this.messages
                    .text("help.hover.usage", this.messages.raw(subcommand.usageKey()))
                    .appendNewline()
                    .append(this.messages.text("help.hover.click"));
            sender.sendMessage(Message.text(template, this.messages.raw(subcommand.descriptionKey()), hover));
        }
        sender.sendMessage(topicList(sender));
    }

    void sendTopic(CommandSender sender, HelpTopics.Topic topic) {
        this.messages.send(sender, "help.topic-title", topic.title());
        // Help lines are fixed texts from help.json, no player input
        String template = this.messages.raw("help.topic-line");
        for (String line : topic.lines()) {
            sender.sendMessage(Message.text(template.replace(LINE_TOKEN, line)));
        }
    }

    Component hover(Command command) {
        Component hover = this.messages.text("help.hover.usage", command.getUsage());
        if (!command.getAliases().isEmpty()) {
            hover = hover.appendNewline()
                    .append(this.messages.text("help.hover.aliases", "/" + String.join(", /", command.getAliases())));
        }
        return hover.appendNewline().append(this.messages.text("help.hover.click"));
    }

    /** Clickable list of the help topics the sender may see. */
    Component topicList(CommandSender sender) {
        Component line = this.messages.text("help.topics");
        String template = this.messages.raw("help.topic-link");
        for (HelpTopics.Topic topic : this.topics.visible(sender::hasPermission)) {
            // Topic names are fixed lower-case words, so they may go into the raw click argument
            line = line.append(Component.space())
                    .append(Message.text(template.replace(TOPIC_TOKEN, topic.name()), topic.title()));
        }
        return line;
    }

    static boolean isHelp(String argument) {
        return HELP.contains(argument.toLowerCase(Locale.ROOT));
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (String help : HELP) {
            LiteralArgumentBuilder<CommandSourceStack> literal = nodes.literal(help);
            for (HelpTopics.Topic topic : this.topics.all()) {
                for (String key : topic.keys()) {
                    literal.then(
                            nodes.literal(key).requires(source -> topic.visibleFor(source.getSender()::hasPermission)));
                }
            }
            root.then(literal);
        }
        root.then(this.update.node(nodes));
        root.then(this.restart.node(nodes));
    }
}
