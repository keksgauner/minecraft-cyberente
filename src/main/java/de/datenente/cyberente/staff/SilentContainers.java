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
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.EnderChest;
import org.bukkit.block.Lidded;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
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
 * <p>If player and world change the same slot in the same tick, or the copy can no longer be synced, the player's
 * change is undone on the player (taken back from cursor/inventory, given back or dropped), so nothing is duplicated
 * or lost.
 *
 * <p>Folia: the sync runs on the player's thread and touches the block only while the player's region owns it (a
 * container within reach); otherwise the copy is closed.
 */
public final class SilentContainers implements Listener {

    static final ContainerMerge.Items<ItemStack> ANY_ITEM = new StackItems(false);
    static final ContainerMerge.Items<ItemStack> NO_SHULKER_BOXES = new StackItems(true);

    final TaskScheduler scheduler;
    final Logger logger;
    final Set<View> views = ConcurrentHashMap.newKeySet();

    public SilentContainers(TaskScheduler scheduler, Logger logger) {
        this.scheduler = scheduler;
        this.logger = logger;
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
        boolean shulkerBox =
                state instanceof ShulkerBox && real.getSize() == InventoryType.SHULKER_BOX.getDefaultSize();
        View view = new View(this.logger, block.getLocation(), real.getSize(), shulkerBox, title, player);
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

    /** {@link ItemStack} operations for {@link ContainerMerge}; optionally without shulker boxes (box in a box). */
    record StackItems(boolean noShulkerBoxes) implements ContainerMerge.Items<ItemStack> {

        @Override
        public boolean same(@Nullable ItemStack first, @Nullable ItemStack second) {
            boolean firstEmpty = first == null || first.isEmpty();
            boolean secondEmpty = second == null || second.isEmpty();
            if (firstEmpty || secondEmpty) return firstEmpty == secondEmpty;
            return first.equals(second);
        }

        @Override
        public boolean similar(ItemStack first, ItemStack second) {
            return first.isSimilar(second);
        }

        @Override
        public int amount(@Nullable ItemStack item) {
            return item == null || item.isEmpty() ? 0 : item.getAmount();
        }

        @Override
        public int maxStack(ItemStack item) {
            return item.getMaxStackSize();
        }

        @Override
        public @Nullable ItemStack withAmount(ItemStack item, int amount) {
            return amount <= 0 ? null : item.asQuantity(amount);
        }

        @Override
        public boolean allowed(ItemStack item) {
            return !this.noShulkerBoxes || !Tag.SHULKER_BOXES.isTagged(item.getType());
        }
    }

    /** The copy shown to one player; holder of its inventory. */
    static final class View implements InventoryHolder {

        final Logger logger;
        final Location location;
        final Inventory copy;
        final Player player;
        final ContainerMerge.Items<ItemStack> items;

        @Nullable ItemStack[] base;

        TaskHandle task = TaskHandle.NONE;

        /** Set once the copy could not be synced and the player's last changes were undone; no further sync. */
        boolean ended;

        View(Logger logger, Location location, int size, boolean shulkerBox, Component title, Player player) {
            this.logger = logger;
            this.location = location;
            this.player = player;
            this.items = shulkerBox ? NO_SHULKER_BOXES : ANY_ITEM;
            // the shulker box menu itself refuses shulker boxes; the merge checks it again
            this.copy = shulkerBox
                    ? Bukkit.createInventory(this, InventoryType.SHULKER_BOX, title)
                    : Bukkit.createInventory(this, size, title);
        }

        @Override
        public @NotNull Inventory getInventory() {
            return this.copy;
        }

        /**
         * Merges copy and real inventory; false if the container is gone or not reachable from here. Then the
         * player's changes since the last sync are undone once (no item duplicated or lost) and the view ends.
         */
        boolean sync() {
            if (this.ended) return false;
            @Nullable ItemStack[] copied = copies(this.copy.getContents());
            Inventory real = realInventory();
            if (real == null) {
                this.ended = true;
                settle(ContainerMerge.revert(copied, this.base, this.items));
                this.base = copies(copied);
                return false;
            }
            ContainerMerge.Result<ItemStack> result = mergeInto(real, copied);
            settle(result);
            // taking back may have changed the copy (an item dragged to another slot): carry that over right away
            if (!result.takeBack().isEmpty()) settle(mergeInto(real, copies(this.copy.getContents())));
            return true;
        }

        private ContainerMerge.Result<ItemStack> mergeInto(Inventory real, @Nullable ItemStack[] copied) {
            @Nullable ItemStack[] current = copies(real.getContents());
            ContainerMerge.Result<ItemStack> result = ContainerMerge.merge(copied, this.base, current, this.items);
            for (ContainerMerge.Change<ItemStack> change : result.changes()) {
                ItemStack item = copy(change.item());
                if (change.toReal()) {
                    real.setItem(change.slot(), item);
                } else {
                    this.copy.setItem(change.slot(), item);
                }
            }
            return result;
        }

        private @Nullable Inventory realInventory() {
            if (!Bukkit.isOwnedByCurrentRegion(this.location)) return null;
            if (!(this.location.getBlock().getState(false) instanceof Container container)) return null;
            Inventory real = container.getInventory();
            return real.getSize() == this.copy.getSize() ? real : null;
        }

        /** Gives back and takes back on the player what the merge could not keep. */
        private void settle(ContainerMerge.Result<ItemStack> result) {
            for (ItemStack item : result.giveBack()) giveBack(item);
            for (ItemStack item : result.takeBack()) takeBack(item);
        }

        private void giveBack(ItemStack item) {
            ItemStack cursor = this.player.getItemOnCursor();
            if (cursor.isEmpty()) {
                this.player.setItemOnCursor(item.clone());
                return;
            }
            int room = cursor.isSimilar(item) ? cursor.getMaxStackSize() - cursor.getAmount() : 0;
            int onCursor = Math.min(room, item.getAmount());
            if (onCursor > 0) cursor.add(onCursor);
            this.player.setItemOnCursor(cursor);
            if (onCursor == item.getAmount()) return;
            ItemStack rest = item.asQuantity(item.getAmount() - onCursor);
            for (ItemStack left : this.player.getInventory().addItem(rest).values()) {
                this.player.getWorld().dropItem(this.player.getLocation(), left);
            }
        }

        private void takeBack(ItemStack item) {
            int missing = item.getAmount();
            ItemStack cursor = this.player.getItemOnCursor();
            if (!cursor.isEmpty() && cursor.isSimilar(item)) {
                int taken = Math.min(missing, cursor.getAmount());
                this.player.setItemOnCursor(cursor.subtract(taken));
                missing -= taken;
            }
            missing = remove(this.player.getInventory(), item, missing);
            // finally from the copy itself (e.g. dragged into another slot); the next sync carries it over
            if (!this.ended) missing = remove(this.copy, item, missing);
            if (missing > 0) {
                this.logger.warning("Silent container at " + this.location.toVector() + ": could not take back "
                        + missing + " x " + item.getType() + " from " + this.player.getName());
            }
        }

        private static int remove(Inventory inventory, ItemStack item, int missing) {
            if (missing <= 0) return 0;
            ItemStack[] contents = inventory.getContents();
            for (int slot = 0; slot < contents.length && missing > 0; slot++) {
                ItemStack stack = contents[slot];
                if (stack == null || stack.isEmpty() || !stack.isSimilar(item)) continue;
                int taken = Math.min(missing, stack.getAmount());
                inventory.setItem(slot, stack.subtract(taken));
                missing -= taken;
            }
            return missing;
        }
    }
}
