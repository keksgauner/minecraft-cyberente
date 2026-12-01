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
package de.datenente.cyberente.commands.stats;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /invsee <spieler> [ender]}: shows the inventory (or ender chest) of an online player.
 *
 * <ul>
 *   <li>Paper: the live inventory. Changes only with {@link #MODIFY_PERMISSION}, otherwise every
 *       click is cancelled.
 *   <li>Folia: viewer and target may be on different region threads, a live view is not thread
 *       safe. The contents are copied on the target's thread and shown read-only; run the command
 *       again to refresh.
 * </ul>
 *
 * Offline players are not supported (would need the player data file).
 */
public class InvseeCommand extends Command implements Listener, TreeCommand {

    static final String MODIFY_PERMISSION = "cyberente.invsee.modify";
    /** Player inventory: 36 storage slots + 4 armor + off hand, rounded up to full rows. */
    static final int SNAPSHOT_SIZE = 45;

    final TaskScheduler scheduler;
    final ServerPlatform platform;

    /** Viewer → inventory they may only look at. */
    final Map<UUID, Inventory> readOnly = new ConcurrentHashMap<>();

    public InvseeCommand(TaskScheduler scheduler, ServerPlatform platform) {
        super("invsee", "Zeigt das Inventar eines Spielers", "/invsee <spieler> [ender]", List.of());
        this.setPermission("cyberente.invsee");
        this.scheduler = scheduler;
        this.platform = platform;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player viewer)) {
            Message.send(sender, "<red>Dieser Befehl kann nur von einem Spieler ausgeführt werden.</red>");
            return true;
        }
        if (args.length < 1 || args.length > 2 || (args.length == 2 && !args[1].equalsIgnoreCase("ender"))) {
            Message.send(viewer, "<red>Benutze /invsee <spieler> [ender]</red>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            Message.send(viewer, "<red>{0} ist nicht online.</red>", args[0]);
            return true;
        }
        boolean ender = args.length == 2;
        boolean modify = viewer.hasPermission(MODIFY_PERMISSION);

        if (this.platform.isFolia()) {
            openSnapshot(viewer, target, ender);
        } else {
            Inventory inventory = ender ? target.getEnderChest() : target.getInventory();
            viewer.openInventory(inventory);
            if (!modify) this.readOnly.put(viewer.getUniqueId(), inventory);
            Message.send(
                    viewer,
                    modify
                            ? "<gray>Inventar von {0} \u2013 du kannst es bearbeiten.</gray>"
                            : "<gray>Inventar von {0} \u2013 nur ansehen.</gray>",
                    target.getName());
        }
        return true;
    }

    /** Folia: copy on the target's thread, show on the viewer's thread. */
    void openSnapshot(Player viewer, Player target, boolean ender) {
        String name = target.getName();
        var handle = this.scheduler.runOn(
                target,
                () -> {
                    ItemStack[] contents = ender
                            ? target.getEnderChest().getContents()
                            : target.getInventory().getContents();
                    ItemStack[] copy = new ItemStack[contents.length];
                    for (int i = 0; i < contents.length; i++) {
                        copy[i] = contents[i] == null ? null : contents[i].clone();
                    }
                    this.scheduler.runOn(viewer, () -> showSnapshot(viewer, name, ender, copy), null);
                },
                () -> this.scheduler.runOn(
                        viewer, () -> Message.send(viewer, "<red>{0} ist nicht mehr online.</red>", name), null));
        if (handle == null) Message.send(viewer, "<red>{0} ist nicht mehr online.</red>", name);
    }

    void showSnapshot(Player viewer, String name, boolean ender, ItemStack[] contents) {
        int size = ender ? 27 : SNAPSHOT_SIZE;
        Inventory snapshot = Bukkit.createInventory(
                null,
                size,
                Message.text(
                        ender ? "<dark_gray>Endertruhe von {0}</dark_gray>" : "<dark_gray>Inventar von {0}</dark_gray>",
                        name));
        for (int i = 0; i < contents.length && i < size; i++) snapshot.setItem(i, contents[i]);
        viewer.openInventory(snapshot);
        this.readOnly.put(viewer.getUniqueId(), snapshot);
        Message.send(
                viewer,
                "<gray>Schnappschuss von {0} \u2013 nur ansehen, zum Aktualisieren den Befehl erneut ausführen.</gray>",
                name);
    }

    boolean isReadOnly(org.bukkit.entity.HumanEntity viewer, Inventory top) {
        Inventory inventory = this.readOnly.get(viewer.getUniqueId());
        // equals: Bukkit may wrap the same inventory in different objects
        return inventory != null && inventory.equals(top);
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (isReadOnly(event.getWhoClicked(), event.getView().getTopInventory())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (isReadOnly(event.getWhoClicked(), event.getView().getTopInventory())) event.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        this.readOnly.remove(event.getPlayer().getUniqueId(), event.getInventory());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.readOnly.remove(event.getPlayer().getUniqueId());
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender)) return List.of();
        if (args.length == 1) {
            return Message.filter(
                    Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[0]);
        }
        if (args.length == 2) return Message.filter(List.of("ender"), args[1]);
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler").then(nodes.literal("ender")));
    }
}
