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

import de.datenente.cyberente.commands.SignCommand;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** The sign part of the {@link QuickMenu}: edits the looked-at sign. Call on the player's thread. */
final class SignMenu {

    /** Number of sign lines. */
    static final int SIGN_LINES = 4;

    final MenuDialogs dialogs;
    final Messages messages;
    final SignCommand signCommand;

    /** Opens the main menu. */
    final Consumer<Player> back;

    SignMenu(MenuDialogs dialogs, Messages messages, SignCommand signCommand, Consumer<Player> back) {
        this.dialogs = dialogs;
        this.messages = messages;
        this.signCommand = signCommand;
        this.back = back;
    }

    void signMenu(Player player) {
        // Reads the looked-at sign here, on the player's thread; null = message already sent
        List<String> lines = this.signCommand.editableLines(player);
        if (lines == null) return;
        List<DialogInput> inputs = new ArrayList<>();
        for (int i = 0; i < SIGN_LINES; i++) {
            inputs.add(DialogInput.text("line" + i, this.messages.text("menu.sign.line", i + 1))
                    .width(MenuDialogs.INPUT_WIDTH)
                    .maxLength(SignCommand.MAX_LINE_LENGTH)
                    .initial(i < lines.size() ? fit(lines.get(i)) : "")
                    .build());
        }
        // Every button but paste takes over the typed text first: on Bedrock the buttons are a choice
        // in the same form as the inputs, the text would otherwise be lost
        List<ActionButton> buttons = List.of(
                this.dialogs.button(this.messages.text("menu.sign.save"), this::saveSign),
                this.dialogs.button(
                        this.messages.text("menu.sign.gradient"),
                        (clicker, view) -> gradientMenu(clicker, typedLines(view))),
                this.dialogs.button(
                        this.messages.text("menu.sign.clear"),
                        (clicker, view) -> typedThen(clicker, view, "sign clear")),
                this.dialogs.button(
                        this.messages.text("menu.sign.copy"), (clicker, view) -> typedThen(clicker, view, "sign copy")),
                this.dialogs.button(
                        this.messages.text("menu.sign.paste"),
                        (clicker, view) -> this.dialogs.run(clicker, "sign paste")));
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.sign.hint")));
        this.dialogs.showSubmenu(player, "menu.sign.title", body, inputs, buttons, MenuDialogs.COLUMNS, this.back);
    }

    /** Text inputs reject initial values longer than their limit. */
    static String fit(String line) {
        return line.length() > SignCommand.MAX_LINE_LENGTH ? line.substring(0, SignCommand.MAX_LINE_LENGTH) : line;
    }

    void saveSign(Player player, DialogResponseView view) {
        this.signCommand.setLines(player, typedLines(view));
    }

    /** The four sign lines as typed in the sign menu. */
    static List<String> typedLines(DialogResponseView view) {
        List<String> lines = new ArrayList<>(SIGN_LINES);
        for (int i = 0; i < SIGN_LINES; i++) {
            String line = view.getText("line" + i);
            lines.add(line == null ? "" : line);
        }
        return lines;
    }

    /** Writes the typed lines to the sign, then runs the command on it. */
    void typedThen(Player player, DialogResponseView view, String command) {
        if (this.signCommand.prepareLines(player, typedLines(view))) this.dialogs.run(player, command);
    }

    /** @param lines the text typed in the sign menu, the gradient goes over it */
    void gradientMenu(Player player, List<String> lines) {
        List<String> colors = NamedTextColor.NAMES.keys().stream().sorted().toList();
        List<DialogInput> inputs = List.of(
                colorInput("from", this.messages.text("menu.sign.from"), colors),
                colorInput("to", this.messages.text("menu.sign.to"), colors));
        List<ActionButton> buttons =
                List.of(this.dialogs.button(this.messages.text("menu.sign.apply"), (clicker, view) -> {
                    String from = view.getText("from");
                    String to = view.getText("to");
                    if (from == null || to == null) return;
                    if (this.signCommand.prepareLines(clicker, lines))
                        this.dialogs.run(clicker, "sign gradient " + from + " " + to);
                }));
        this.dialogs.showSubmenu(
                player, "menu.sign.gradient", List.of(), inputs, buttons, MenuDialogs.COLUMNS, this.back);
    }

    static DialogInput colorInput(String key, Component label, List<String> colors) {
        List<SingleOptionDialogInput.OptionEntry> entries = new ArrayList<>();
        for (String color : colors) {
            NamedTextColor textColor = NamedTextColor.NAMES.value(color);
            Component display = Component.text(color, textColor);
            entries.add(SingleOptionDialogInput.OptionEntry.create(color, display, entries.isEmpty()));
        }
        return DialogInput.singleOption(key, label, entries)
                .width(MenuDialogs.INPUT_WIDTH)
                .build();
    }
}
