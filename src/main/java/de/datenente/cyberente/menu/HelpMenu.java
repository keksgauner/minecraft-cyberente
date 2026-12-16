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
package de.datenente.cyberente.menu;

import de.datenente.cyberente.commands.CyberEnteCommand;
import de.datenente.cyberente.commands.help.HelpTopics;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;

/**
 * {@code /cyberente help} as dialogs for Bedrock players: the chat help is built on click and hover
 * events, which Bedrock does not have. Geyser shows the dialogs as forms. The overview has a button
 * for the command list and one per help topic the player may see; every page leads back to it.
 *
 * <p>Call on the player's thread; the buttons hop there themselves ({@link QuickMenu#button}).
 */
public final class HelpMenu {

    /** Width of the help text in pixels. */
    static final int TEXT_WIDTH = 300;

    final QuickMenu quickMenu;
    final Messages messages;

    public HelpMenu(QuickMenu quickMenu, Messages messages) {
        this.quickMenu = quickMenu;
        this.messages = messages;
    }

    /** The overview: command list and help topics. */
    public void open(Player player, List<Command> commands) {
        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(this.quickMenu.button(
                this.messages.text("help.dialog.commands"), (clicker, view) -> commandPage(clicker, commands)));
        for (HelpTopics.Topic topic : HelpTopics.visible(player::hasPermission)) {
            Component label = Component.text(topic.title());
            buttons.add(this.quickMenu.button(label, (clicker, view) -> topic(clicker, topic, commands)));
        }
        ActionButton close =
                ActionButton.builder(this.messages.text("menu.close")).build();
        Component title = this.messages.text("help.header");
        this.quickMenu.show(player, title, List.of(), List.of(), buttons, QuickMenu.COLUMNS, close);
    }

    /** One help topic. Its lines are fixed texts from help.json, no player input. */
    public void topic(Player player, HelpTopics.Topic topic, List<Command> commands) {
        List<Component> lines = new ArrayList<>();
        for (String line : topic.lines()) {
            lines.add(Message.text(line));
        }
        page(player, this.messages.text("help.topic-title", topic.title()), lines, commands);
    }

    /** The commands the player may use, with their description. */
    void commandPage(Player player, List<Command> commands) {
        List<Component> lines = new ArrayList<>();
        for (Command command : commands) {
            if (!command.testPermissionSilent(player)) continue;
            lines.add(this.messages.text("help.dialog.command", command.getName(), command.getDescription()));
        }
        for (CyberEnteCommand.Subcommand subcommand : CyberEnteCommand.SUBCOMMANDS) {
            if (!player.hasPermission(subcommand.permission())) continue;
            lines.add(this.messages.text(
                    "help.dialog.command", subcommand.name(), this.messages.raw(subcommand.descriptionKey())));
        }
        page(player, this.messages.text("help.dialog.commands"), lines, commands);
    }

    /** A text page with a single back button (on Bedrock a form with one button). */
    void page(Player player, Component title, List<Component> lines, List<Command> commands) {
        Component text = Component.join(JoinConfiguration.newlines(), lines);
        ActionButton back =
                this.quickMenu.button(this.messages.text("menu.back"), (clicker, view) -> open(clicker, commands));
        DialogBase base = DialogBase.builder(title)
                .body(List.of(DialogBody.plainMessage(text, TEXT_WIDTH)))
                .build();
        this.quickMenu.showDialog(player, base, DialogType.notice(back));
    }
}
