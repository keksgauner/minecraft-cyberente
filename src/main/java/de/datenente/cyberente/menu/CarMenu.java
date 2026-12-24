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

import de.datenente.cyberente.commands.VehicleCommand;
import de.datenente.cyberente.listeners.VehicleListener;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.vehicles.CarModel;
import de.datenente.cyberente.vehicles.HornKind;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** The car part of the {@link QuickMenu}: drive off, model, colour and horn. Call on the player's thread. */
public final class CarMenu {

    /** Columns of the car colors (12 colors). */
    static final int COLOR_COLUMNS = 3;

    final MenuDialogs dialogs;
    final Messages messages;

    /** Knows the player's current model, colour and horn. */
    final VehicleListener vehicleListener;

    /** Opens the main menu. */
    final Consumer<Player> back;

    CarMenu(MenuDialogs dialogs, Messages messages, VehicleListener vehicleListener, Consumer<Player> back) {
        this.dialogs = dialogs;
        this.messages = messages;
        this.vehicleListener = vehicleListener;
        this.back = back;
    }

    /**
     * Like the command: drive off ({@code /vehicle}) with the chosen model, colour and horn (shown on top), or choose
     * them. Call on the player's thread.
     */
    public void carMenu(Player player) {
        String model = this.messages.raw(VehicleCommand.MODEL_NAME_PREFIX
                + this.vehicleListener.modelOf(player).id());
        String color = this.messages.raw("menu.color." + this.vehicleListener.colorOf(player));
        String horn = this.messages.raw(this.vehicleListener.hornOf(player).messageKey());
        List<DialogBody> body =
                List.of(DialogBody.plainMessage(this.messages.text("menu.car.current", model, color, horn)));
        List<ActionButton> buttons = List.of(
                this.dialogs.button(
                        this.messages.text("menu.car.drive"), (clicker, view) -> this.dialogs.run(clicker, "vehicle")),
                this.dialogs.button(this.messages.text("menu.car.model"), (clicker, view) -> modelMenu(clicker)),
                this.dialogs.button(this.messages.text("menu.car.color"), (clicker, view) -> colorMenu(clicker)),
                this.dialogs.button(this.messages.text("menu.car.horn"), (clicker, view) -> hornMenu(clicker)));
        this.dialogs.showSubmenu(player, "menu.car.title", body, List.of(), buttons, 1, this.back);
    }

    /** The car models, the current one marked; a click chooses one and goes back to the car menu. */
    public void modelMenu(Player player) {
        String current = this.vehicleListener.modelOf(player).id();
        List<ActionButton> buttons = new ArrayList<>();
        for (String id : this.vehicleListener.models().ids()) {
            CarModel model = this.vehicleListener.models().orDefault(id);
            Component label = this.messages.text(
                    id.equals(current) ? "menu.car.model-selected" : "menu.car.model-entry",
                    this.messages.raw(VehicleCommand.MODEL_NAME_PREFIX + id),
                    this.vehicleListener.maxSpeedKmh(player, model),
                    model.places());
            buttons.add(this.dialogs.button(label, (clicker, view) -> choose(clicker, "vehicle model " + id)));
        }
        ActionButton back = this.dialogs.button(this.messages.text("menu.back"), (clicker, view) -> carMenu(clicker));
        this.dialogs.show(
                player,
                this.messages.text("menu.car.models"),
                List.of(),
                List.of(),
                buttons,
                MenuDialogs.COLUMNS,
                back);
    }

    /** The car colours, the current one marked; a click chooses one and goes back to the car menu. */
    public void colorMenu(Player player) {
        String current = this.vehicleListener.colorOf(player);
        List<ActionButton> buttons = new ArrayList<>();
        for (String color : VehicleListener.COLOR_NAMES) {
            Component label = selected("menu.color." + color, color.equals(current));
            buttons.add(this.dialogs.button(label, (clicker, view) -> choose(clicker, "vehicle color " + color)));
        }
        ActionButton back = this.dialogs.button(this.messages.text("menu.back"), (clicker, view) -> carMenu(clicker));
        this.dialogs.show(
                player, this.messages.text("menu.car.colors"), List.of(), List.of(), buttons, COLOR_COLUMNS, back);
    }

    /** The name behind the key, with a tick if it is the player's current choice. */
    Component selected(String nameKey, boolean current) {
        return current
                ? this.messages.text("menu.car.selected", this.messages.raw(nameKey))
                : this.messages.text(nameKey);
    }

    /** Runs the choosing command (it answers in the chat) and shows the car menu with the new choice. */
    void choose(Player player, String command) {
        this.dialogs.run(player, command);
        carMenu(player);
    }

    /** One button per horn, the current one marked; a click chooses it, plays it and shows the menu again. */
    public void hornMenu(Player player) {
        HornKind current = this.vehicleListener.hornOf(player);
        List<ActionButton> buttons = new ArrayList<>();
        for (HornKind kind : HornKind.values()) {
            Component label = selected(kind.messageKey(), kind == current);
            buttons.add(this.dialogs.button(label, (clicker, view) -> chooseHorn(clicker, kind)));
        }
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.horn.hint")));
        ActionButton back = this.dialogs.button(this.messages.text("menu.back"), (clicker, view) -> carMenu(clicker));
        this.dialogs.show(
                player, this.messages.text("menu.horn.title"), body, List.of(), buttons, MenuDialogs.COLUMNS, back);
    }

    void chooseHorn(Player player, HornKind kind) {
        this.dialogs.run(player, "vehicle horn " + kind.id());
        hornMenu(player);
    }
}
