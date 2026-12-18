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
package de.datenente.cyberente.updater;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sends the lines of {@link UpdateReport} to their receivers, on the right thread: a player through its own
 * scheduler ({@link TaskScheduler#runOn}), the console through the global one. Nothing is sent once the updater
 * has stopped. Only players with {@link Updater#PERMISSION} get notices. A {@link CommandLink} is a clickable label
 * for Java players and the readable command for Bedrock players (no clicks in their chat).
 */
public final class UpdateOutput {

    final TaskScheduler scheduler;
    final Messages messages;
    /** True once the updater has stopped (plugin disabled). */
    final BooleanSupplier stopped;
    /** True for Bedrock players: they get commands as text instead of clickable labels. */
    final Predicate<Player> bedrock;

    public UpdateOutput(
            TaskScheduler scheduler, Messages messages, BooleanSupplier stopped, Predicate<Player> bedrock) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.stopped = stopped;
        this.bedrock = bedrock;
    }

    /** A single line right away, e.g. "checking …" before the async work starts. Main/region thread only. */
    public void now(CommandSender receiver, String key, Object... values) {
        this.messages.send(receiver, key, values);
    }

    /** The answer to a command, from an async task. */
    public void reply(CommandSender sender, List<MessageLine> lines) {
        if (this.stopped.getAsBoolean()) return;
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, () -> send(player, lines), null);
        } else {
            this.scheduler.runGlobal(() -> send(sender, lines));
        }
    }

    /** Runs {@code action} on the sender's thread (player or global), from an async task. */
    public void run(CommandSender sender, Runnable action) {
        if (this.stopped.getAsBoolean()) return;
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, action, null);
        } else {
            this.scheduler.runGlobal(action);
        }
    }

    /** To every OP online (permission {@link Updater#PERMISSION}), from an async task. */
    void toOps(List<MessageLine> lines) {
        if (lines.isEmpty() || this.stopped.getAsBoolean()) return;
        this.scheduler.runGlobal(() -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.scheduler.runOn(player, () -> sendIfAllowed(player, lines), null);
            }
        });
    }

    /** To one player after {@code delayTicks} (join notices come after the join messages). */
    public void toPlayerLater(Player player, List<MessageLine> lines, long delayTicks) {
        if (lines.isEmpty()) return;
        this.scheduler.runOnLater(player, () -> sendIfAllowed(player, lines), null, delayTicks);
    }

    void sendIfAllowed(Player player, List<MessageLine> lines) {
        if (this.stopped.getAsBoolean() || !player.hasPermission(Updater.PERMISSION)) return;
        send(player, lines);
    }

    /** Sends the lines at once; on the receiver's thread only (e.g. in a command). */
    public void send(CommandSender receiver, List<MessageLine> lines) {
        boolean commandsAsText = receiver instanceof Player player && this.bedrock.test(player);
        for (MessageLine line : lines) receiver.sendMessage(component(line, commandsAsText));
    }

    Component component(MessageLine line, boolean commandsAsText) {
        Object[] values = line.values().stream()
                .map(value -> value(value, commandsAsText))
                .toArray();
        return this.messages.text(line.key(), values);
    }

    /** Nested lines (e.g. the state in a row) and commands become components, anything else stays text. */
    Object value(Object value, boolean commandsAsText) {
        return switch (value) {
            case MessageLine nested -> component(nested, commandsAsText);
            case MessageLine.Joined joined ->
                Component.join(
                        JoinConfiguration.newlines(),
                        joined.lines().stream()
                                .map(nested -> component(nested, commandsAsText))
                                .toList());
            case CommandLink link -> link(link, commandsAsText);
            default -> value;
        };
    }

    /** The clickable label (hover: the command) or, for Bedrock, the command as text. */
    Component link(CommandLink link, boolean commandsAsText) {
        if (commandsAsText) return this.messages.text("updater.link.command", link.command());
        return this.messages
                .text(link.labelKey())
                .clickEvent(ClickEvent.runCommand(link.command()))
                .hoverEvent(HoverEvent.showText(this.messages.text("updater.link.hover", link.command())));
    }
}
