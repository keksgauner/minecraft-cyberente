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
package de.datenente.cyberente.moon.laser;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.CustomShapedRecipe;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * The defense laser as item and as block: a blast furnace with a mark in its PersistentDataContainer. Only this class
 * knows the key; a normal blast furnace never becomes a laser.
 */
public final class LaserItem {

    static final Material BLOCK = Material.BLAST_FURNACE;

    private final Messages messages;
    private final NamespacedKey key;

    public LaserItem(Plugin plugin, Messages messages) {
        this.messages = messages;
        this.key = new NamespacedKey(plugin, "moon_laser");
    }

    /** Everything for it can be found on the moon. */
    public void registerRecipe(Plugin plugin) {
        CustomShapedRecipe.of()
                .key("moon_laser")
                .shape(" A ", "IDI", "IRI")
                .ingredient('A', Material.AMETHYST_SHARD)
                .ingredient('I', Material.IRON_INGOT)
                .ingredient('D', Material.DIAMOND)
                .ingredient('R', Material.REDSTONE_BLOCK)
                .result(create())
                .register(plugin);
    }

    ItemStack create() {
        ItemStack item = ItemStack.of(BLOCK);
        item.editMeta(meta -> {
            meta.displayName(this.messages.text("laser.item.name").decoration(TextDecoration.ITALIC, false));
            meta.lore(this.messages.lines("laser.item.lore").stream()
                    .map(line -> line.decoration(TextDecoration.ITALIC, false))
                    .toList());
            meta.setEnchantmentGlintOverride(true);
            meta.getPersistentDataContainer().set(this.key, PersistentDataType.BOOLEAN, true);
        });
        return item;
    }

    boolean isLaser(ItemStack item) {
        return item.getType() == BLOCK && item.getPersistentDataContainer().has(this.key);
    }

    /** On the region of the block. */
    boolean isLaser(Block block) {
        return block.getType() == BLOCK
                && block.getState(false) instanceof TileState state
                && state.getPersistentDataContainer().has(this.key);
    }

    void mark(Block block) {
        if (!(block.getState() instanceof TileState state)) return;
        state.getPersistentDataContainer().set(this.key, PersistentDataType.BOOLEAN, true);
        state.update();
    }
}
