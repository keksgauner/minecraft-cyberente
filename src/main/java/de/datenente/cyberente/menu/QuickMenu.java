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
import de.datenente.cyberente.commands.VehicleCommand;
import de.datenente.cyberente.flags.FlagDesign;
import de.datenente.cyberente.flags.FlagDesigns;
import de.datenente.cyberente.flags.FlagItem;
import de.datenente.cyberente.hibernate.database.HomeDatabase;
import de.datenente.cyberente.listeners.VehicleListener;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.vehicles.CarModel;
import de.datenente.cyberente.vehicles.HornKind;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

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

    /** Button callbacks expire after this time; the menu is built again on every open. */
    static final Duration CALLBACK_LIFETIME = Duration.ofMinutes(10);

    /** Columns of the main menu and of short lists. */
    static final int COLUMNS = 2;

    /** Columns of the car colors (12 colors). */
    static final int COLOR_COLUMNS = 3;

    /** Width of text inputs and sliders in pixels. */
    static final int INPUT_WIDTH = 300;

    /** Same limit as the home names of {@code /home}. */
    static final int HOME_NAME_LENGTH = 32;

    /** Game modes offered by the game mode menu, in this order. */
    static final List<String> GAME_MODES = List.of("survival", "creative", "adventure", "spectator");

    /** Number of sign lines. */
    static final int SIGN_LINES = 4;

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

    final TaskScheduler scheduler;
    final Messages messages;
    final HomeDatabase homeDatabase;
    final FlagDesigns flagDesigns;
    final SignCommand signCommand;

    /** For the player's current horn in the horn menu. */
    final VehicleListener vehicleListener;

    public QuickMenu(
            TaskScheduler scheduler,
            Messages messages,
            HomeDatabase homeDatabase,
            FlagDesigns flagDesigns,
            SignCommand signCommand,
            VehicleListener vehicleListener) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.homeDatabase = homeDatabase;
        this.flagDesigns = flagDesigns;
        this.signCommand = signCommand;
        this.vehicleListener = vehicleListener;
    }

    // region Menus
    /** Opens the main menu. Call on the player's thread. */
    public void open(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (Entry entry : Entry.values()) {
            if (!player.hasPermission(entry.permission)) continue;
            buttons.add(button(this.messages.text(entry.key), (clicker, view) -> select(clicker, entry)));
        }
        if (buttons.isEmpty()) {
            this.messages.send(player, "menu.empty");
            return;
        }
        ActionButton close =
                ActionButton.builder(this.messages.text("menu.close")).build();
        show(player, this.messages.text("menu.title"), List.of(), List.of(), buttons, COLUMNS, close);
    }

    void select(Player player, Entry entry) {
        switch (entry) {
            case CAR -> carMenu(player);
            case HOMES -> homesMenu(player);
            case AFK -> run(player, "afk");
            case TRASH -> run(player, "trash");
            case DEATH_MESSAGES -> run(player, "deathmessages");
            case STATS -> statsMenu(player);
            case SIGN -> signMenu(player);
            case FLAG -> flagMenu(player);
            case HELP -> run(player, "cyberente help");
            case GAME_MODE -> gameModeMenu(player);
            case WORLDS -> worldsMenu(player);
        }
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
                button(this.messages.text("menu.car.drive"), (clicker, view) -> run(clicker, "vehicle")),
                button(this.messages.text("menu.car.model"), (clicker, view) -> modelMenu(clicker)),
                button(this.messages.text("menu.car.color"), (clicker, view) -> colorMenu(clicker)),
                button(this.messages.text("menu.car.horn"), (clicker, view) -> hornMenu(clicker)));
        showSubmenu(player, "menu.car.title", body, List.of(), buttons, 1);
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
            buttons.add(button(label, (clicker, view) -> choose(clicker, "vehicle model " + id)));
        }
        ActionButton back = button(this.messages.text("menu.back"), (clicker, view) -> carMenu(clicker));
        show(player, this.messages.text("menu.car.models"), List.of(), List.of(), buttons, COLUMNS, back);
    }

    /** The car colours, the current one marked; a click chooses one and goes back to the car menu. */
    public void colorMenu(Player player) {
        String current = this.vehicleListener.colorOf(player);
        List<ActionButton> buttons = new ArrayList<>();
        for (String color : VehicleListener.COLOR_NAMES) {
            Component label = selected("menu.color." + color, color.equals(current));
            buttons.add(button(label, (clicker, view) -> choose(clicker, "vehicle color " + color)));
        }
        ActionButton back = button(this.messages.text("menu.back"), (clicker, view) -> carMenu(clicker));
        show(player, this.messages.text("menu.car.colors"), List.of(), List.of(), buttons, COLOR_COLUMNS, back);
    }

    /** The name behind the key, with a tick if it is the player's current choice. */
    Component selected(String nameKey, boolean current) {
        return current
                ? this.messages.text("menu.car.selected", this.messages.raw(nameKey))
                : this.messages.text(nameKey);
    }

    /** Runs the choosing command (it answers in the chat) and shows the car menu with the new choice. */
    void choose(Player player, String command) {
        run(player, command);
        carMenu(player);
    }

    /** One button per horn, the current one marked; a click chooses it, plays it and shows the menu again. */
    public void hornMenu(Player player) {
        HornKind current = this.vehicleListener.hornOf(player);
        List<ActionButton> buttons = new ArrayList<>();
        for (HornKind kind : HornKind.values()) {
            Component label = selected(kind.messageKey(), kind == current);
            buttons.add(button(label, (clicker, view) -> chooseHorn(clicker, kind)));
        }
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.horn.hint")));
        ActionButton back = button(this.messages.text("menu.back"), (clicker, view) -> carMenu(clicker));
        show(player, this.messages.text("menu.horn.title"), body, List.of(), buttons, COLUMNS, back);
    }

    void chooseHorn(Player player, HornKind kind) {
        run(player, "vehicle horn " + kind.id());
        hornMenu(player);
    }

    /**
     * Homes as buttons (click = teleport), plus setting and deleting. Only buttons, no inputs: Geyser
     * shows dialogs with inputs and several buttons as a form with a drop-down for the action.
     */
    void homesMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        List<String> homes = cachedHomes(player);
        for (String home : homes) {
            buttons.add(button(Component.text(home), (clicker, view) -> run(clicker, "home " + home)));
        }
        buttons.add(button(this.messages.text("menu.homes.new"), (clicker, view) -> setHomeMenu(clicker)));
        if (!homes.isEmpty()) {
            buttons.add(button(this.messages.text("menu.homes.delete"), (clicker, view) -> deleteHomeMenu(clicker)));
        }
        List<DialogBody> body =
                homes.isEmpty() ? List.of(DialogBody.plainMessage(this.messages.text("menu.homes.none"))) : List.of();
        showSubmenu(player, "menu.homes.title", body, List.of(), buttons, COLUMNS);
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
                .width(INPUT_WIDTH)
                .maxLength(HOME_NAME_LENGTH)
                .build();
        ActionButton set = button(this.messages.text("menu.homes.set"), this::setHome);
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.homes.set.hint")));
        DialogBase base = DialogBase.builder(this.messages.text("menu.homes.set.title"))
                .body(body)
                .inputs(List.of(name))
                .build();
        showDialog(player, base, DialogType.notice(set));
    }

    void setHome(Player player, DialogResponseView view) {
        String name = view.getText("name");
        if (name == null || name.isBlank()) {
            homesMenu(player);
            return;
        }
        run(player, "home set " + name.strip());
    }

    void deleteHomeMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (String home : cachedHomes(player)) {
            buttons.add(button(Component.text(home), (clicker, view) -> confirmDeleteHome(clicker, home)));
        }
        if (buttons.isEmpty()) {
            homesMenu(player);
            return;
        }
        ActionButton back = button(this.messages.text("menu.back"), (clicker, view) -> homesMenu(clicker));
        show(player, this.messages.text("menu.homes.delete.title"), List.of(), List.of(), buttons, COLUMNS, back);
    }

    void confirmDeleteHome(Player player, String home) {
        ActionButton yes = button(
                this.messages.text("menu.homes.delete.yes"), (clicker, view) -> run(clicker, "home delete " + home));
        ActionButton no =
                button(this.messages.text("menu.homes.delete.no"), (clicker, view) -> deleteHomeMenu(clicker));
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.homes.delete.confirm", home)));
        DialogBase base = DialogBase.builder(this.messages.text("menu.homes.delete.title"))
                .body(body)
                .build();
        showDialog(player, base, DialogType.confirmation(yes, no));
    }

    void statsMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (Stat stat : STATS) {
            if (!player.hasPermission(stat.permission())) continue;
            buttons.add(button(this.messages.text(stat.key()), (clicker, view) -> run(clicker, stat.command())));
        }
        showSubmenu(player, "menu.stats.title", List.of(), List.of(), buttons, COLUMNS);
    }

    void signMenu(Player player) {
        // Reads the looked-at sign here, on the player's thread; null = message already sent
        List<String> lines = this.signCommand.editableLines(player);
        if (lines == null) return;
        List<DialogInput> inputs = new ArrayList<>();
        for (int i = 0; i < SIGN_LINES; i++) {
            inputs.add(DialogInput.text("line" + i, this.messages.text("menu.sign.line", i + 1))
                    .width(INPUT_WIDTH)
                    .maxLength(SignCommand.MAX_LINE_LENGTH)
                    .initial(i < lines.size() ? fit(lines.get(i)) : "")
                    .build());
        }
        // Every button but paste takes over the typed text first: on Bedrock the buttons are a choice
        // in the same form as the inputs, the text would otherwise be lost
        List<ActionButton> buttons = List.of(
                button(this.messages.text("menu.sign.save"), this::saveSign),
                button(
                        this.messages.text("menu.sign.gradient"),
                        (clicker, view) -> gradientMenu(clicker, typedLines(view))),
                button(
                        this.messages.text("menu.sign.clear"),
                        (clicker, view) -> typedThen(clicker, view, "sign clear")),
                button(this.messages.text("menu.sign.copy"), (clicker, view) -> typedThen(clicker, view, "sign copy")),
                button(this.messages.text("menu.sign.paste"), (clicker, view) -> run(clicker, "sign paste")));
        List<DialogBody> body = List.of(DialogBody.plainMessage(this.messages.text("menu.sign.hint")));
        showSubmenu(player, "menu.sign.title", body, inputs, buttons, COLUMNS);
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
        if (this.signCommand.prepareLines(player, typedLines(view))) run(player, command);
    }

    /** @param lines the text typed in the sign menu, the gradient goes over it */
    void gradientMenu(Player player, List<String> lines) {
        List<String> colors = NamedTextColor.NAMES.keys().stream().sorted().toList();
        List<DialogInput> inputs = List.of(
                colorInput("from", this.messages.text("menu.sign.from"), colors),
                colorInput("to", this.messages.text("menu.sign.to"), colors));
        List<ActionButton> buttons = List.of(button(this.messages.text("menu.sign.apply"), (clicker, view) -> {
            String from = view.getText("from");
            String to = view.getText("to");
            if (from == null || to == null) return;
            if (this.signCommand.prepareLines(clicker, lines)) run(clicker, "sign gradient " + from + " " + to);
        }));
        showSubmenu(player, "menu.sign.gradient", List.of(), inputs, buttons, COLUMNS);
    }

    static DialogInput colorInput(String key, Component label, List<String> colors) {
        List<SingleOptionDialogInput.OptionEntry> entries = new ArrayList<>();
        for (String color : colors) {
            NamedTextColor textColor = NamedTextColor.NAMES.value(color);
            Component display = Component.text(color, textColor);
            entries.add(SingleOptionDialogInput.OptionEntry.create(color, display, entries.isEmpty()));
        }
        return DialogInput.singleOption(key, label, entries).width(INPUT_WIDTH).build();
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
                    .width(INPUT_WIDTH)
                    .build());
        }
        inputs.add(DialogInput.singleOption("size", this.messages.text("menu.flag.size"), sizes)
                .width(INPUT_WIDTH)
                .build());
        inputs.add(DialogInput.numberRange("amount", this.messages.text("menu.flag.amount"), 1, FlagCommand.MAX_AMOUNT)
                .step(1f)
                .initial(1f)
                .width(INPUT_WIDTH)
                .build());
        List<ActionButton> buttons = List.of(
                button(this.messages.text("menu.flag.get"), this::giveFlag),
                button(this.messages.text("menu.flag.remove"), (clicker, view) -> run(clicker, "flag remove")),
                button(this.messages.text("menu.flag.list"), (clicker, view) -> run(clicker, "flag list")));
        showSubmenu(player, "menu.flag.title", List.of(), inputs, buttons, COLUMNS);
    }

    void giveFlag(Player player, DialogResponseView view) {
        String design = view.getText("design");
        String size = view.getText("size");
        Float amount = view.getFloat("amount");
        if (design == null || size == null) return;
        int count = amount == null ? 1 : Math.round(amount);
        run(player, "flag item " + design + " " + size + " " + count);
    }

    void gameModeMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (String mode : GAME_MODES) {
            Component label = this.messages.text("gamemode.name." + mode);
            buttons.add(button(label, (clicker, view) -> run(clicker, "gm " + mode)));
        }
        showSubmenu(player, "menu.gamemode", List.of(), List.of(), buttons, COLUMNS);
    }

    void worldsMenu(Player player) {
        List<ActionButton> buttons = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            String name = world.getName();
            buttons.add(button(Component.text(name), (clicker, view) -> run(clicker, "worlds tp " + name)));
        }
        showSubmenu(player, "menu.worlds", List.of(), List.of(), buttons, COLUMNS);
    }
    // endregion

    // region Helpers
    /** Runs a command as the player, with the same checks as typed in the chat. */
    void run(Player player, String command) {
        player.performCommand(command);
    }

    /** A button whose callback runs on the player's thread; dropped if the player is gone. */
    public ActionButton button(Component label, BiConsumer<Player, DialogResponseView> onClick) {
        ClickCallback.Options options = ClickCallback.Options.builder()
                .uses(1)
                .lifetime(CALLBACK_LIFETIME)
                .build();
        DialogAction action = DialogAction.customClick(
                (view, audience) -> {
                    if (!(audience instanceof Player player)) return;
                    this.scheduler.runOn(player, () -> onClick.accept(player, view), null);
                },
                options);
        return ActionButton.builder(label).action(action).build();
    }

    /** A submenu with a back button to the main menu. */
    void showSubmenu(
            Player player,
            String titleKey,
            List<DialogBody> body,
            List<DialogInput> inputs,
            List<ActionButton> buttons,
            int columns) {
        ActionButton back = button(this.messages.text("menu.back"), (clicker, view) -> open(clicker));
        show(player, this.messages.text(titleKey), body, inputs, buttons, columns, back);
    }

    void show(
            Player player,
            Component title,
            List<DialogBody> body,
            List<DialogInput> inputs,
            List<ActionButton> buttons,
            int columns,
            @Nullable ActionButton exit) {
        if (buttons.isEmpty()) {
            this.messages.send(player, "menu.empty");
            return;
        }
        DialogBase base = DialogBase.builder(title).body(body).inputs(inputs).build();
        DialogType type = DialogType.multiAction(buttons)
                .columns(columns)
                .exitAction(exit)
                .build();
        showDialog(player, base, type);
    }

    public void showDialog(Player player, DialogBase base, DialogType type) {
        Dialog dialog = Dialog.create(builder -> builder.empty().base(base).type(type));
        player.showDialog(dialog);
    }
    // endregion
}
