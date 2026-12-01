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
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /cyberente [help|hilfe] [topic]}: lists the plugin commands and help topics the sender may use, or
 * shows a short guide for a feature without a command of its own ({@link HelpTopics}).
 */
public class CyberEnteCommand extends Command implements TreeCommand {

    static final List<String> HELP = List.of("help", "hilfe");

    final List<Command> commands;

    /**
     * @param commands the other plugin commands, as registered in {@code CyberEnte#registerCommands}
     */
    public CyberEnteCommand(List<Command> commands) {
        super(
                "cyberente",
                "Hilfe zu den Befehlen und Funktionen des Servers",
                "/cyberente help [thema]",
                List.of("ce"));
        this.setPermission("cyberente.help");
        this.commands =
                commands.stream().sorted(Comparator.comparing(Command::getName)).toList();
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length == 0 || (args.length == 1 && isHelp(args[0]))) {
            sendOverview(sender);
        } else if (args.length == 2 && isHelp(args[0])) {
            Optional<HelpTopics.Topic> topic =
                    HelpTopics.find(args[1]).filter(t -> t.visibleFor(sender::hasPermission));
            if (topic.isPresent()) {
                sendTopic(sender, topic.get());
            } else {
                Message.send(sender, "<red>Unbekanntes Thema: {0}</red>", args[1]);
                sender.sendMessage(topicList(sender));
            }
        } else {
            Message.send(sender, "<red>Benutze {0}</red>", this.getUsage());
        }
        return true;
    }

    void sendOverview(CommandSender sender) {
        Message.send(sender, "<gold><bold>CyberEnte \u2013 Hilfe</bold></gold>");
        for (Command command : this.commands) {
            if (!command.testPermissionSilent(sender)) continue;
            // The name is a fixed command name, so it may go into the raw click argument
            String name = command.getName();
            Message.send(
                    sender,
                    "<click:suggest_command:'/" + name + " '><hover:show_text:'{1}'><yellow>/" + name
                            + "</yellow></hover></click> <gray>\u2013 {0}</gray>",
                    command.getDescription(),
                    hover(command));
        }
        sender.sendMessage(topicList(sender));
    }

    static void sendTopic(CommandSender sender, HelpTopics.Topic topic) {
        Message.send(sender, "<gold><bold>{0}</bold></gold>", topic.title());
        for (String line : topic.lines()) {
            Message.send(sender, "<gray>" + line + "</gray>");
        }
    }

    static String hover(Command command) {
        String hover = "Benutzung: " + command.getUsage();
        if (!command.getAliases().isEmpty()) {
            hover += "\nAlias: /" + String.join(", /", command.getAliases());
        }
        return hover + "\nKlick: Befehl vorschlagen";
    }

    /** Clickable list of the help topics the sender may see. */
    static Component topicList(CommandSender sender) {
        Component line = Message.text("<gray>Themen (anklicken):</gray>");
        for (HelpTopics.Topic topic : HelpTopics.visible(sender::hasPermission)) {
            // Topic names are fixed lower-case words, so they may go into the raw click argument
            line = line.append(Component.space())
                    .append(Message.text(
                            "<click:run_command:'/cyberente help " + topic.name() + "'><hover:show_text:'{0}'><aqua>"
                                    + topic.name() + "</aqua></hover></click>",
                            topic.title()));
        }
        return line;
    }

    static boolean isHelp(String argument) {
        return HELP.contains(argument.toLowerCase(Locale.ROOT));
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender)) return List.of();
        if (args.length == 1) return Message.filter(List.of("help"), args[0]);
        if (args.length == 2 && isHelp(args[0])) {
            return Message.filter(HelpTopics.completions(sender::hasPermission), args[1]);
        }
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        for (String help : HELP) {
            LiteralArgumentBuilder<CommandSourceStack> literal = nodes.literal(help);
            for (HelpTopics.Topic topic : HelpTopics.TOPICS) {
                for (String key : topic.keys()) {
                    literal.then(nodes.literal(key)
                            .requires(source -> topic.visibleFor(source.getSender()::hasPermission)));
                }
            }
            root.then(literal);
        }
    }
}
