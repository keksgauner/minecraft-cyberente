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
package de.datenente.cyberente.staff;

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.EnderChest;
import org.bukkit.block.Lidded;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.Lootable;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Opening chests, barrels and shulker boxes without lid animation and sound (vanish). Without packets the server
 * plays both as soon as a player opens the real container, so the player gets a copy that is synced with the real
 * inventory every tick ({@link ContainerMerge}); the ender chest opens the player's own inventory directly, which plays
 * nothing. Containers with an unopened loot table open normally (the loot is only rolled on a real open).
 *
 * <p>Folia: the sync runs on the player's thread and touches the block only while the player's region owns it (a
 * container within reach); otherwise the copy is closed.
 */
public final class SilentContainers implements Listener {

    final TaskScheduler scheduler;
    final Set<View> views = ConcurrentHashMap.newKeySet();

    public SilentContainers(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    /** Opens the container silently; false if the block is none (then the normal interaction goes on). */
    public boolean open(Player player, Block block) {
        BlockState state = block.getState(false);
        if (state instanceof EnderChest) {
            player.openInventory(player.getEnderChest());
            return true;
        }
        if (!(state instanceof Container container) || !(state instanceof Lidded)) return false;
        if (state instanceof Lootable lootable && lootable.hasLootTable()) return false;
        if (container.isLocked()) return false;

        Inventory real = container.getInventory();
        Component title = container.customName() != null
                ? container.customName()
                : Component.translatable(block.getType().translationKey());
        View view = new View(block.getLocation(), real.getSize(), title, player);
        view.copy.setContents(copies(real.getContents()));
        view.base = copies(real.getContents());
        player.openInventory(view.copy);
        TaskHandle task =
                this.scheduler.runOnTimer(player, handle -> tick(view, handle), () -> this.views.remove(view), 1L, 1L);
        if (task == null) {
            player.closeInventory();
            return true;
        }
        view.task = task;
        this.views.add(view);
        return true;
    }

    void tick(View view, TaskHandle handle) {
        Player player = view.player;
        if (player.getOpenInventory().getTopInventory().getHolder() != view) {
            handle.cancel();
            this.views.remove(view);
            return;
        }
        if (!view.sync()) player.closeInventory();
    }

    @EventHandler
    public void onClose(InventoryCloseEvent closeEvent) {
        if (!(closeEvent.getInventory().getHolder() instanceof View view)) return;
        view.sync();
        view.task.cancel();
        this.views.remove(view);
    }

    /** Plugin disable (Paper only): closes the copies after a last sync. */
    public void closeAll() {
        for (View view : List.copyOf(this.views)) {
            view.player.closeInventory();
        }
        this.views.clear();
    }

    static @Nullable ItemStack[] copies(@Nullable ItemStack[] items) {
        @Nullable ItemStack[] copies = new ItemStack[items.length];
        for (int slot = 0; slot < items.length; slot++) copies[slot] = copy(items[slot]);
        return copies;
    }

    static @Nullable ItemStack copy(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }

    static boolean same(@Nullable ItemStack first, @Nullable ItemStack second) {
        boolean firstEmpty = first == null || first.isEmpty();
        boolean secondEmpty = second == null || second.isEmpty();
        if (firstEmpty || secondEmpty) return firstEmpty == secondEmpty;
        return first.equals(second);
    }

    /** The copy shown to one player; holder of its inventory. */
    static final class View implements InventoryHolder {

        final Location location;
        final Inventory copy;
        final Player player;

        @Nullable ItemStack[] base;

        TaskHandle task = TaskHandle.NONE;

        View(Location location, int size, Component title, Player player) {
            this.location = location;
            this.player = player;
            this.copy = Bukkit.createInventory(this, size, title);
        }

        @Override
        public @NotNull Inventory getInventory() {
            return this.copy;
        }

        /** Merges copy and real inventory; false if the container is gone or not reachable from here. */
        boolean sync() {
            if (!Bukkit.isOwnedByCurrentRegion(this.location)) return false;
            if (!(this.location.getBlock().getState(false) instanceof Container container)) return false;
            Inventory real = container.getInventory();
            if (real.getSize() != this.copy.getSize()) return false;
            @Nullable ItemStack[] copied = copies(this.copy.getContents());
            @Nullable ItemStack[] current = copies(real.getContents());
            for (ContainerMerge.Change<ItemStack> change :
                    ContainerMerge.merge(copied, this.base, current, SilentContainers::same)) {
                ItemStack item = copy(change.item());
                if (change.toReal()) {
                    real.setItem(change.slot(), item);
                } else {
                    this.copy.setItem(change.slot(), item);
                }
            }
            return true;
        }
    }
}
