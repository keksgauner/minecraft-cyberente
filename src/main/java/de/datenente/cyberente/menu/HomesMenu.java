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

import de.datenente.cyberente.hibernate.database.HomeDatabase;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** The homes part of the {@link QuickMenu}: teleport, set and delete. Call on the player's thread. */
final class HomesMenu {

    /** Same limit as the home names of {@code /home}. */
    static final int HOME_NAME_LENGTH = 32;

    final MenuDialogs dialogs;
    final Messages messages;
    final HomeDatabase homeDatabase;

    /** Opens the main menu. */
    final Consumer<Player> back;

    HomesMenu(MenuDialogs dialogs, Messages messages, HomeDatabase homeDatabase, Consumer<Player> back) {
        this.dialogs = dialogs;
        this.messages = messages;
        this.homeDatabase = homeDatabase;
        this.back = back;
    }

    /**
     * Homes as buttons (click = teleport), plus setting and deleting. Only buttons, no inputs: Geyser
     * shows dialogs with inputs and several buttons as a form with a drop-down for the action.
     */
    void homesMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        List<String> homes = cachedHomes(player);
        for (String home : homes) {
            buttons.add(this.dialogs.button(
                    Component.text(home), (clicker, view) -> this.dialogs.run(clicker, "home " + home)));
        }
        buttons.add(this.dialogs.button(this.messages.text("menu.homes.new"), (clicker, view) -> setHomeMenu(clicker)));
        if (!homes.isEmpty()) {
            buttons.add(this.dialogs.button(
                    this.messages.text("menu.homes.delete"), (clicker, view) -> deleteHomeMenu(clicker)));
        }
        List<DialogBody> body =
                homes.isEmpty() ? List.of(DialogBody.plainMessage(this.messages.text("menu.homes.none"))) : List.of();
        this.dialogs.showSubmenu(player, "menu.homes.title", body, List.of(), buttons, MenuDialogs.COLUMNS, this.back);
    }

    /** Cached per player (refreshed on join and after set/delete), no DB query in a dialog. */
    List<String> cachedHomes(Player player) {
        return this.homeDatabase.getCachedHomeNames(player.getUniqueId());
    }

    /**
     * Name input with a single button: a notice dialog, on Bedrock a form with only the submit
     * button. Closing it runs the button as well (notice behaviour); without a name that is "back".
     */
    void setHomeMenu(Player player) {
        DialogInput name = DialogInput.text("name", this.messages.text("menu.homes.name"))
                .width(MenuDialogs.INPUT_WIDTH)
                .maxLength(HOME_NAME_LENGTH)
                .build();
        ActionButton set = this.dialogs.button(this.messages.text("menu.homes.set"), this::setHome);
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.homes.set.hint")));
        DialogBase base = DialogBase.builder(this.messages.text("menu.homes.set.title"))
                .body(body)
                .inputs(List.of(name))
                .build();
        this.dialogs.showDialog(player, base, DialogType.notice(set));
    }

    void setHome(Player player, DialogResponseView view) {
        String name = view.getText("name");
        if (name == null || name.isBlank()) {
            homesMenu(player);
            return;
        }
        this.dialogs.run(player, "home set " + name.strip());
    }

    void deleteHomeMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (String home : cachedHomes(player)) {
            buttons.add(this.dialogs.button(Component.text(home), (clicker, view) -> confirmDeleteHome(clicker, home)));
        }
        if (buttons.isEmpty()) {
            homesMenu(player);
            return;
        }
        ActionButton back = this.dialogs.button(this.messages.text("menu.back"), (clicker, view) -> homesMenu(clicker));
        this.dialogs.show(
                player,
                this.messages.text("menu.homes.delete.title"),
                List.of(),
                List.of(),
                buttons,
                MenuDialogs.COLUMNS,
                back);
    }

    void confirmDeleteHome(Player player, String home) {
        ActionButton yes = this.dialogs.button(
                this.messages.text("menu.homes.delete.yes"),
                (clicker, view) -> this.dialogs.run(clicker, "home delete " + home));
        ActionButton no = this.dialogs.button(
                this.messages.text("menu.homes.delete.no"), (clicker, view) -> deleteHomeMenu(clicker));
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.homes.delete.confirm", home)));
        DialogBase base = DialogBase.builder(this.messages.text("menu.homes.delete.title"))
                .body(body)
                .build();
        this.dialogs.showDialog(player, base, DialogType.confirmation(yes, no));
    }
}
