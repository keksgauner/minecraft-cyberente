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
import de.datenente.cyberente.messages.Messages;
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
    /** Most flag items per command (one stack). */
    public static final int MAX_AMOUNT = 64;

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
    /** Largest custom flag size (config.json flags.maxLength, flags.maxHeight). */
    final FlagItem.Limits limits;

    final Messages messages;

    public FlagCommand(
            FlagRegistry registry,
            FlagDesigns designs,
            FlagItem flagItem,
            TaskScheduler scheduler,
            Messages messages,
            FlagItem.Limits limits) {
        super(
                "flag",
                messages.raw("command.flag.description"),
                messages.raw("command.flag.usage"),
                List.of("flagge", "flags"));
        this.setPermission(FlagListener.PERMISSION);
        this.registry = registry;
        this.designs = designs;
        this.flagItem = flagItem;
        this.scheduler = scheduler;
        this.messages = messages;
        this.limits = limits;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length == 0) {
            usage(sender);
            return true;
        }
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        switch (subcommand) {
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
        this.messages.send(sender, "flag.usage");
    }

    /** {@code /flag item <design> [größe] [anzahl]} */
    void item(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "flag.console");
            return;
        }
        if (args.length < 2) {
            this.messages.send(sender, "flag.item-usage");
            return;
        }
        ItemStack items = items(sender, args, 1);
        if (items == null) return;
        int amount = items.getAmount(); // addItem may change the stack
        handOut(player, items);
        this.messages.send(player, "flag.received", amount);
    }

    /** {@code /flag give <spieler> <design> [größe] [anzahl]} */
    void give(CommandSender sender, String[] args) {
        if (!sender.hasPermission(GIVE_PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        if (args.length < 3) {
            this.messages.send(sender, "flag.give-usage");
            return;
        }
        String targetName = args[1];
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            this.messages.send(sender, "common.player-offline", targetName);
            return;
        }
        ItemStack items = items(sender, args, 2);
        if (items == null) return;
        int amount = items.getAmount(); // addItem may change the stack
        // Folia: the target may be on another region
        this.scheduler.runOn(target, () -> handOut(target, items), null);
        this.messages.send(sender, "flag.given", target.getName(), amount);
    }

    /** Parses {@code <design> [größe] [anzahl]} starting at {@code index}; sends an error and returns null if invalid. */
    ItemStack items(CommandSender sender, String[] args, int index) {
        String designId = args[index];
        String sizeText = args.length > index + 1 ? args[index + 1] : null;
        String amountText = args.length > index + 2 ? args[index + 2] : null;
        Optional<FlagDesign> design = this.designs.get(designId);
        if (design.isEmpty()) {
            this.messages.send(sender, "flag.unknown-design", String.join(", ", this.designs.ids()));
            return null;
        }
        FlagItem.Scale scale = FlagItem.Scale.uniform(FlagItem.Size.DEFAULT.scale());
        if (sizeText != null) {
            Optional<FlagItem.Scale> parsed =
                    FlagItem.size(sizeText, design.get().width(), design.get().height(), this.limits);
            if (parsed.isEmpty()) {
                this.messages.send(
                        sender,
                        "flag.unknown-size",
                        String.join(", ", FlagItem.Size.NAMES),
                        (int) FlagItem.MIN_LENGTH,
                        FlagItem.number(this.limits.maxLength()),
                        FlagItem.number(FlagItem.MIN_HEIGHT),
                        FlagItem.number(this.limits.maxHeight()));
                return null;
            }
            scale = parsed.get();
        }
        int amount = 1;
        if (amountText != null) {
            try {
                amount = Integer.parseInt(amountText);
            } catch (NumberFormatException ex) {
                amount = -1;
            }
            if (amount < 1 || amount > MAX_AMOUNT) {
                this.messages.send(sender, "flag.amount", MAX_AMOUNT);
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
            this.messages.send(sender, "common.player-only");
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
            this.messages.send(player, "flag.look-at");
            return;
        }
        if (this.registry.remove(flag.get().id(), FlagRegistry.Removal.DROP)) {
            this.messages.send(player, "flag.removed");
        }
    }

    /** {@code /flag list}: flags in the player's world, nearest first; the console gets a count per world. */
    void list(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "flag.count", this.registry.all().size());
            return;
        }
        Location location = player.getLocation();
        List<FlagData> flags = this.registry.inWorld(player.getWorld().getName()).stream()
                .sorted(Comparator.comparingDouble(data -> distanceSquared(location, data)))
                .toList();
        if (flags.isEmpty()) {
            this.messages.send(player, "flag.none-in-world");
            return;
        }
        this.messages.send(player, "flag.list-header", flags.size());
        for (FlagData data : flags.subList(0, Math.min(LIST_LIMIT, flags.size()))) {
            Optional<FlagDesign> design = this.registry.design(data);
            String name = design.map(FlagDesign::name).orElse(data.design());
            String size = design.map(d -> sizeName(data, d)).orElse("?");
            this.messages.send(
                    player,
                    "flag.list-entry",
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

    String sizeName(FlagData data, FlagDesign design) {
        return FlagItem.sizeName(this.messages, data.scale(), data.scaleY(), design.width(), design.height());
    }

    void designs(CommandSender sender) {
        this.messages.send(sender, "flag.designs-header");
        for (FlagDesign design : this.designs.all()) {
            this.messages.send(
                    sender, "flag.designs-entry", design.id(), design.name(), design.width(), design.height());
        }
    }
    // endregion

    // region Command tree and suggestions
    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender) || args.length == 0) return List.of();
        // The word being typed; the subcommand decides what fits there
        String typed = args[args.length - 1];
        String subcommand = args[0];
        boolean give = subcommand.equalsIgnoreCase("give");
        if (args.length == 1) {
            List<String> subcommands = sender.hasPermission(GIVE_PERMISSION)
                    ? List.of("item", "give", "remove", "list", "designs")
                    : List.of("item", "remove", "list", "designs");
            return Message.filter(subcommands, typed);
        }
        if (give && !sender.hasPermission(GIVE_PERMISSION)) return List.of();
        if (!give && !subcommand.equalsIgnoreCase("item")) return List.of();

        int designIndex = give ? 2 : 1;
        if (give && args.length == 2) {
            return Message.filter(
                    Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), typed);
        }
        if (args.length == designIndex + 1) return Message.filter(this.designs.ids(), typed);
        if (args.length == designIndex + 2) return Message.filter(SIZE_SUGGESTIONS, typed);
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
