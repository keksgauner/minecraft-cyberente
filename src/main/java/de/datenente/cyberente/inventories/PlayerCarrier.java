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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.utils.serialization.NbtInventory;
import java.io.IOException;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/** The real player behind {@link Carrier}. */
final class PlayerCarrier implements Carrier {

    private final Player player;
    private final NamespacedKey groupKey;
    private final NamespacedKey keptGroupKey;

    /**
     * @param groupKey key of the group mark in the player's PersistentDataContainer
     * @param keptGroupKey the mark of 3.10.4, only set when saving had failed: items kept in the wrong world
     */
    PlayerCarrier(Player player, NamespacedKey groupKey, NamespacedKey keptGroupKey) {
        this.player = player;
        this.groupKey = groupKey;
        this.keptGroupKey = keptGroupKey;
    }

    @Override
    public @Nullable String group() {
        PersistentDataContainer data = this.player.getPersistentDataContainer();
        String group = data.get(this.groupKey, PersistentDataType.STRING);
        return group != null ? group : data.get(this.keptGroupKey, PersistentDataType.STRING);
    }

    @Override
    public void setGroup(String group) {
        PersistentDataContainer data = this.player.getPersistentDataContainer();
        data.set(this.groupKey, PersistentDataType.STRING, group);
        data.remove(this.keptGroupKey);
    }

    @Override
    public GroupItems read() {
        // Returns the items on the cursor and in the crafting grid to the inventory
        this.player.closeInventory();
        String contents =
                NbtInventory.itemStackArrayToBase64(this.player.getInventory().getContents());
        return new GroupItems(contents, this.player.getLevel(), this.player.getExp());
    }

    @Override
    public Runnable prepare(@Nullable GroupItems items) throws IOException {
        if (items == null) return () -> this.replace(new ItemStack[0], 0, 0f);
        ItemStack[] contents = decode(items.contents());
        int size = this.player.getInventory().getSize();
        if (contents.length > size) throw new IOException(contents.length + " slots do not fit into " + size);
        int level = Math.max(items.level(), 0);
        float exp = Float.isNaN(items.exp()) ? 0f : Math.clamp(items.exp(), 0f, 1f);
        return () -> this.replace(contents, level, exp);
    }

    private static ItemStack[] decode(String contents) throws IOException {
        try {
            return NbtInventory.itemStackArrayFromBase64(contents);
        } catch (RuntimeException | LinkageError ex) {
            throw new IOException("The NBT API could not read the items", ex);
        }
    }

    private void replace(ItemStack[] contents, int level, float exp) {
        PlayerInventory inventory = this.player.getInventory();
        ItemStack[] oldContents = inventory.getContents();
        int oldLevel = this.player.getLevel();
        float oldExp = this.player.getExp();
        try {
            this.set(inventory, contents, level, exp);
        } catch (RuntimeException ex) {
            this.set(inventory, oldContents, oldLevel, oldExp);
            throw ex;
        }
    }

    /** Slots beyond the given contents become empty. */
    private void set(PlayerInventory inventory, ItemStack[] contents, int level, float exp) {
        inventory.setContents(contents);
        this.player.setLevel(level);
        this.player.setExp(exp);
    }

    @Override
    public void saveFile() {
        this.player.saveData();
    }
}
