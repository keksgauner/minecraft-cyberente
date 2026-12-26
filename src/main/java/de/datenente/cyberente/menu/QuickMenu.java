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

import de.datenente.cyberente.commands.FlagCommand;
import de.datenente.cyberente.commands.SignCommand;
import de.datenente.cyberente.flags.FlagDesign;
import de.datenente.cyberente.flags.FlagDesigns;
import de.datenente.cyberente.flags.FlagItem;
import de.datenente.cyberente.hibernate.database.HomeDatabase;
import de.datenente.cyberente.listeners.VehicleListener;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * The quick menu ({@code /menu}): dialogs with buttons for the most used commands, for Java and
 * Bedrock players alike (Geyser shows dialogs as forms).
 *
 * <p>Dialogs are built on every open, so every player only sees buttons for commands they may use.
 * Buttons run server callbacks; the callback hops to the player's entity scheduler and runs the
 * command there, so inputs go through the same checks as in the chat.
 */
public final class QuickMenu {

    /** Permission for {@code /menu} and the quick actions entry. */
    public static final String PERMISSION = "cyberente.menu";

    /** Custom click identifier of the quick actions dialog in the datapack. */
    public static final Key OPEN_ACTION = Key.key("cyberente", "menu");

    /** Game modes offered by the game mode menu, in this order. */
    static final List<String> GAME_MODES = List.of("survival", "creative", "adventure", "spectator");

    // region Entries
    /** The buttons of the main menu, each only with the permission of its command. */
    public enum Entry {
        CAR("menu.car", "cyberente.vehicle"),
        HOMES("menu.homes", "cyberente.home"),
        AFK("menu.afk", "cyberente.afk"),
        TRASH("menu.trash", "cyberente.trash"),
        DEATH_MESSAGES("menu.deathmessages", "cyberente.deathmessages"),
        STATS("menu.stats", "cyberente.playtime"),
        SIGN("menu.sign", "cyberente.sign.color"),
        FLAG("menu.flag", "cyberente.flag"),
        HELP("menu.help", "cyberente.help"),
        GAME_MODE("menu.gamemode", "cyberente.gamemode"),
        WORLDS("menu.worlds", "cyberente.worlds");

        final String key;
        final String permission;

        Entry(String key, String permission) {
            this.key = key;
            this.permission = permission;
        }

        public String key() {
            return this.key;
        }

        public String permission() {
            return this.permission;
        }
    }

    /** The buttons of the statistics menu: label, command and permission. */
    record Stat(String key, String command, String permission) {}

    static final List<Stat> STATS = List.of(
            new Stat("menu.stats.playtime", "playtime", "cyberente.playtime"),
            new Stat("menu.stats.death", "death", "cyberente.death"),
            new Stat("menu.stats.seen", "seen", "cyberente.seen"),
            new Stat("menu.stats.info", "info", "cyberente.info"));
    // endregion

    final MenuDialogs dialogs;
    final Messages messages;
    final FlagDesigns flagDesigns;
    final CarMenu car;
    final HomesMenu homes;
    final SignMenu sign;

    /** Buttons of other plugins, below the own ones. */
    private final List<MenuButton> added = new CopyOnWriteArrayList<>();

    public QuickMenu(
            MenuDialogs dialogs,
            Messages messages,
            HomeDatabase homeDatabase,
            FlagDesigns flagDesigns,
            SignCommand signCommand,
            VehicleListener vehicleListener) {
        this.dialogs = dialogs;
        this.messages = messages;
        this.flagDesigns = flagDesigns;
        this.car = new CarMenu(dialogs, messages, vehicleListener, this::open);
        this.homes = new HomesMenu(dialogs, messages, homeDatabase, this::open);
        this.sign = new SignMenu(dialogs, messages, signCommand, this::open);
    }

    /** The menus for model, colour and horn, also opened by {@code /vehicle}. */
    public CarMenu car() {
        return this.car;
    }

    /** Adds a button of another plugin to the main menu. */
    public void addButton(MenuButton button) {
        this.added.add(button);
    }

    // region Menus
    /** Opens the main menu. Call on the player's thread. */
    public void open(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (Entry entry : Entry.values()) {
            if (!player.hasPermission(entry.permission)) continue;
            buttons.add(this.dialogs.button(this.messages.text(entry.key), (clicker, view) -> select(clicker, entry)));
        }
        for (MenuButton button : this.added) {
            if (!player.hasPermission(button.permission())) continue;
            buttons.add(this.dialogs.button(
                    button.label(), (clicker, view) -> button.onClick().accept(clicker)));
        }
        if (buttons.isEmpty()) {
            this.messages.send(player, "menu.empty");
            return;
        }
        ActionButton close =
                ActionButton.builder(this.messages.text("menu.close")).build();
        this.dialogs.show(
                player, this.messages.text("menu.title"), List.of(), List.of(), buttons, MenuDialogs.COLUMNS, close);
    }

    void select(Player player, Entry entry) {
        switch (entry) {
            case CAR -> this.car.carMenu(player);
            case HOMES -> this.homes.homesMenu(player);
            case AFK -> this.dialogs.run(player, "afk");
            case TRASH -> this.dialogs.run(player, "trash");
            case DEATH_MESSAGES -> this.dialogs.run(player, "deathmessages");
            case STATS -> statsMenu(player);
            case SIGN -> this.sign.signMenu(player);
            case FLAG -> flagMenu(player);
            case HELP -> this.dialogs.run(player, "cyberente help");
            case GAME_MODE -> gameModeMenu(player);
            case WORLDS -> worldsMenu(player);
        }
    }

    void statsMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (Stat stat : STATS) {
            if (!player.hasPermission(stat.permission())) continue;
            buttons.add(this.dialogs.button(
                    this.messages.text(stat.key()), (clicker, view) -> this.dialogs.run(clicker, stat.command())));
        }
        this.dialogs.showSubmenu(
                player, "menu.stats.title", List.of(), List.of(), buttons, MenuDialogs.COLUMNS, this::open);
    }

    void flagMenu(Player player) {
        List<SingleOptionDialogInput.OptionEntry> designs = new ArrayList<>();
        for (FlagDesign design : this.flagDesigns.all()) {
            Component display = Component.text(design.name());
            designs.add(SingleOptionDialogInput.OptionEntry.create(design.id(), display, designs.isEmpty()));
        }
        List<SingleOptionDialogInput.OptionEntry> sizes = new ArrayList<>();
        for (String size : FlagItem.Size.NAMES) {
            boolean initial = size.equals(FlagItem.Size.DEFAULT.label());
            sizes.add(SingleOptionDialogInput.OptionEntry.create(size, Component.text(size), initial));
        }
        List<DialogInput> inputs = new ArrayList<>();
        if (!designs.isEmpty()) {
            inputs.add(DialogInput.singleOption("design", this.messages.text("menu.flag.design"), designs)
                    .width(MenuDialogs.INPUT_WIDTH)
                    .build());
        }
        inputs.add(DialogInput.singleOption("size", this.messages.text("menu.flag.size"), sizes)
                .width(MenuDialogs.INPUT_WIDTH)
                .build());
        inputs.add(DialogInput.numberRange("amount", this.messages.text("menu.flag.amount"), 1, FlagCommand.MAX_AMOUNT)
                .step(1f)
                .initial(1f)
                .width(MenuDialogs.INPUT_WIDTH)
                .build());
        List<ActionButton> buttons = List.of(
                this.dialogs.button(this.messages.text("menu.flag.get"), this::giveFlag),
                this.dialogs.button(
                        this.messages.text("menu.flag.remove"),
                        (clicker, view) -> this.dialogs.run(clicker, "flag remove")),
                this.dialogs.button(
                        this.messages.text("menu.flag.list"),
                        (clicker, view) -> this.dialogs.run(clicker, "flag list")));
        this.dialogs.showSubmenu(
                player, "menu.flag.title", List.of(), inputs, buttons, MenuDialogs.COLUMNS, this::open);
    }

    void giveFlag(Player player, DialogResponseView view) {
        String design = view.getText("design");
        String size = view.getText("size");
        Float amount = view.getFloat("amount");
        if (design == null || size == null) return;
        int count = amount == null ? 1 : Math.round(amount);
        this.dialogs.run(player, "flag item " + design + " " + size + " " + count);
    }

    void gameModeMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (String mode : GAME_MODES) {
            Component label = this.messages.text("gamemode.name." + mode);
            buttons.add(this.dialogs.button(label, (clicker, view) -> this.dialogs.run(clicker, "gm " + mode)));
        }
        this.dialogs.showSubmenu(
                player, "menu.gamemode", List.of(), List.of(), buttons, MenuDialogs.COLUMNS, this::open);
    }

    void worldsMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            String name = world.getName();
            buttons.add(this.dialogs.button(
                    Component.text(name), (clicker, view) -> this.dialogs.run(clicker, "worlds tp " + name)));
        }
        this.dialogs.showSubmenu(player, "menu.worlds", List.of(), List.of(), buttons, MenuDialogs.COLUMNS, this::open);
    }
    // endregion
}
