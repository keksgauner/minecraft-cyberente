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
import de.datenente.cyberente.flags.FlagData;
import de.datenente.cyberente.flags.FlagDesign;
import de.datenente.cyberente.flags.FlagDesigns;
import de.datenente.cyberente.flags.FlagItem;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.listeners.FlagListener;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /flag item|give|remove|list|designs}. Flags are placed with the flag item (right click on
 * the top of a mast), this command only hands out items and manages placed flags.
 */
public class FlagCommand extends Command implements TreeCommand {

    static final String GIVE_PERMISSION = "cyberente.flag.give";
    static final int MAX_AMOUNT = 64;
    static final int TARGET_RANGE = 5;
    static final int LIST_LIMIT = 10;
    /** Presets, a few lengths in blocks and a few length × height sizes. */
    static final List<String> SIZE_SUGGESTIONS = java.util.stream.Stream.concat(
                    FlagItem.Size.NAMES.stream(), java.util.stream.Stream.of("2", "4", "6", "8", "3x2", "4x2", "6x3"))
            .toList();

    final FlagRegistry registry;
    final FlagDesigns designs;
    final FlagItem flagItem;
    final TaskScheduler scheduler;

    public FlagCommand(FlagRegistry registry, FlagDesigns designs, FlagItem flagItem, TaskScheduler scheduler) {
        super("flag", "Flaggen an Fahnenmasten", "/flag <item|give|remove|list|designs>", List.of("flagge", "flags"));
        this.setPermission(FlagListener.PERMISSION);
        this.registry = registry;
        this.designs = designs;
        this.flagItem = flagItem;
        this.scheduler = scheduler;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length == 0) {
            usage(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "item" -> item(sender, args);
            case "give" -> give(sender, args);
            case "remove" -> remove(sender);
            case "list" -> list(sender);
            case "designs" -> designs(sender);
            default -> usage(sender);
        }
        return true;
    }

    // region Subcommands
    void usage(CommandSender sender) {
        Message.send(
                sender,
                "<gray>/flag item <design> [größe] [anzahl] \u00B7 /flag give <spieler> <design> [größe] [anzahl] \u00B7 /flag remove \u00B7 /flag list \u00B7 /flag designs</gray>");
    }

    /** {@code /flag item <design> [größe] [anzahl]} */
    void item(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Message.send(sender, "<red>Benutze /flag give <spieler> \u2026 in der Konsole.</red>");
            return;
        }
        if (args.length < 2) {
            Message.send(sender, "<red>Benutze /flag item <design> [größe] [anzahl]</red>");
            return;
        }
        ItemStack items = items(sender, args, 1);
        if (items == null) return;
        int amount = items.getAmount(); // addItem may change the stack
        handOut(player, items);
        Message.send(player, "<green>Du hast {0}\u00D7 die Flagge bekommen.</green>", amount);
    }

    /** {@code /flag give <spieler> <design> [größe] [anzahl]} */
    void give(CommandSender sender, String[] args) {
        if (!sender.hasPermission(GIVE_PERMISSION)) {
            Message.send(sender, "<red>Dazu hast du keine Berechtigung.</red>");
            return;
        }
        if (args.length < 3) {
            Message.send(sender, "<red>Benutze /flag give <spieler> <design> [größe] [anzahl]</red>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Message.send(sender, "<red>{0} ist nicht online.</red>", args[1]);
            return;
        }
        ItemStack items = items(sender, args, 2);
        if (items == null) return;
        int amount = items.getAmount(); // addItem may change the stack
        // Folia: the target may be on another region
        this.scheduler.runOn(target, () -> handOut(target, items), null);
        Message.send(sender, "<green>{0} hat {1}\u00D7 die Flagge bekommen.</green>", target.getName(), amount);
    }

    /** Parses {@code <design> [größe] [anzahl]} starting at {@code index}; sends an error and returns null if invalid. */
    ItemStack items(CommandSender sender, String[] args, int index) {
        Optional<FlagDesign> design = this.designs.get(args[index]);
        if (design.isEmpty()) {
            Message.send(
                    sender,
                    "<red>Unbekannte Flagge.</red> <gray>Verfügbar: {0}</gray>",
                    String.join(", ", this.designs.ids()));
            return null;
        }
        FlagItem.Scale scale = FlagItem.Scale.uniform(FlagItem.Size.DEFAULT.scale());
        if (args.length > index + 1) {
            Optional<FlagItem.Scale> parsed = FlagItem.size(
                    args[index + 1], design.get().width(), design.get().height());
            if (parsed.isEmpty()) {
                Message.send(
                        sender,
                        "<red>Unbekannte Größe.</red> <gray>{0}, die Länge in Blöcken ({1}\u2013{2}) oder Länge x Höhe"
                                + " (z. B. 4x2, Höhe {3}\u2013{4})</gray>",
                        String.join(", ", FlagItem.Size.NAMES),
                        (int) FlagItem.MIN_LENGTH,
                        (int) FlagItem.MAX_LENGTH,
                        FlagItem.number(FlagItem.MIN_HEIGHT),
                        (int) FlagItem.MAX_HEIGHT);
                return null;
            }
            scale = parsed.get();
        }
        int amount = 1;
        if (args.length > index + 2) {
            try {
                amount = Integer.parseInt(args[index + 2]);
            } catch (NumberFormatException ex) {
                amount = -1;
            }
            if (amount < 1 || amount > MAX_AMOUNT) {
                Message.send(sender, "<red>Die Anzahl muss zwischen 1 und {0} liegen.</red>", MAX_AMOUNT);
                return null;
            }
        }
        return this.flagItem.create(design.get(), scale.x(), scale.y(), amount);
    }

    static void handOut(Player player, ItemStack items) {
        // Banners stack to 16: addItem splits larger amounts, the rest is dropped
        player.getInventory()
                .addItem(items)
                .values()
                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
    }

    /** {@code /flag remove}: the flag the player looks at (hitbox or mast). */
    void remove(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Message.send(sender, "<red>Dieser Befehl kann nur von einem Spieler ausgeführt werden.</red>");
            return;
        }
        Optional<FlagData> flag = Optional.empty();
        Entity entity = player.getTargetEntity(TARGET_RANGE);
        if (entity != null) flag = this.registry.byHitbox(entity);
        if (flag.isEmpty()) {
            Block block = player.getTargetBlockExact(TARGET_RANGE);
            if (block != null) flag = this.registry.atMast(block);
        }
        if (flag.isEmpty()) {
            Message.send(player, "<red>Schau auf eine Flagge oder ihren Mast.</red>");
            return;
        }
        if (this.registry.remove(flag.get().id(), true, true)) {
            Message.send(player, "<green>Flagge entfernt.</green>");
        }
    }

    /** {@code /flag list}: flags in the player's world, nearest first; the console gets a count per world. */
    void list(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Message.send(sender, "Flaggen: {0}", this.registry.all().size());
            return;
        }
        Location location = player.getLocation();
        List<FlagData> flags = this.registry.inWorld(player.getWorld().getName()).stream()
                .sorted(Comparator.comparingDouble(data -> distanceSquared(location, data)))
                .toList();
        if (flags.isEmpty()) {
            Message.send(player, "<gray>In dieser Welt hängen keine Flaggen.</gray>");
            return;
        }
        Message.send(player, "<gold>Flaggen in dieser Welt: {0}</gold>", flags.size());
        for (FlagData data : flags.subList(0, Math.min(LIST_LIMIT, flags.size()))) {
            Optional<FlagDesign> design = this.registry.design(data);
            String name = design.map(FlagDesign::name).orElse(data.design());
            String size = design.map(d -> FlagItem.sizeName(data.scale(), data.scaleY(), d.width(), d.height()))
                    .orElse("?");
            Message.send(
                    player,
                    "<gray>\u00B7 {0} ({1}) bei {2} {3} {4}, {5} Blöcke entfernt \u2013 {6}</gray>",
                    name,
                    size,
                    data.x(),
                    data.y(),
                    data.z(),
                    (long) Math.sqrt(distanceSquared(location, data)),
                    data.createdByName());
        }
    }

    static double distanceSquared(Location location, FlagData data) {
        double dx = location.getX() - data.x();
        double dy = location.getY() - data.y();
        double dz = location.getZ() - data.z();
        return dx * dx + dy * dy + dz * dz;
    }

    void designs(CommandSender sender) {
        Message.send(sender, "<gold>Flaggen:</gold>");
        for (FlagDesign design : this.designs.all()) {
            Message.send(
                    sender,
                    "<gray>\u00B7 {0} \u2013 {1} ({2} \u00D7 {3} Pixel)</gray>",
                    design.id(),
                    design.name(),
                    design.width(),
                    design.height());
        }
    }
    // endregion

    // region Command tree and suggestions
    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender)) return List.of();
        boolean give = args.length > 0 && args[0].equalsIgnoreCase("give");
        if (args.length == 1) {
            List<String> subcommands = sender.hasPermission(GIVE_PERMISSION)
                    ? List.of("item", "give", "remove", "list", "designs")
                    : List.of("item", "remove", "list", "designs");
            return Message.filter(subcommands, args[0]);
        }
        if (give && !sender.hasPermission(GIVE_PERMISSION)) return List.of();
        if (!give && !args[0].equalsIgnoreCase("item")) return List.of();

        int designIndex = give ? 2 : 1;
        if (give && args.length == 2) {
            return Message.filter(
                    Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }
        if (args.length == designIndex + 1) return Message.filter(this.designs.ids(), args[designIndex]);
        if (args.length == designIndex + 2) return Message.filter(SIZE_SUGGESTIONS, args[designIndex + 1]);
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        List<String> ids = this.designs.ids();
        root.then(nodes.choices(nodes.literal("item"), ids, nodes.rest("groesse")));
        root.then(nodes.literal("give", GIVE_PERMISSION)
                .then(nodes.choices(nodes.player("spieler"), ids, nodes.rest("groesse"))));
        nodes.choices(root, List.of("remove", "list", "designs"), null);
    }
    // endregion
}
