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
package de.datenente.cyberente.listeners;

import java.util.HashMap;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Dropping an item while looking at a chest puts it into the chest. */
public class DropChestListener implements Listener {

    /** How far away the chest may be (config.json dropChest.range). */
    final int range;

    public DropChestListener(int range) {
        this.range = range;
    }

    @EventHandler
    public void onDropChest(PlayerDropItemEvent playerDropItemEvent) {
        Item item = playerDropItemEvent.getItemDrop();
        Player player = playerDropItemEvent.getPlayer();

        Block block = player.getTargetBlockExact(this.range);
        if (block == null || block.getType() != Material.CHEST) return;

        Chest chest = (Chest) block.getState();
        Inventory inventory = chest.getBlockInventory();

        // Only what did not fit stays on the ground; keeping the full stack would duplicate the rest
        HashMap<Integer, ItemStack> leftover = inventory.addItem(item.getItemStack());
        if (leftover.isEmpty()) {
            item.remove();
        } else {
            item.setItemStack(leftover.values().iterator().next());
        }
    }
}
