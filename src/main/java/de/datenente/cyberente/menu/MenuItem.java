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

import de.datenente.cyberente.messages.Messages;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * The menu item: a glowing clock that opens the quick menu on right click. A vanilla item, so it
 * looks the same on Java and Bedrock without the resource pack. Marked with a key in its
 * PersistentDataContainer; only this class knows the key.
 *
 * <p>A clock is no crafting ingredient and no villager buys it, so handing it out for free gives
 * nothing away.
 */
public final class MenuItem {

    /** Base item, see the class comment. */
    static final Material MATERIAL = Material.CLOCK;

    /** Value of the marker key. */
    static final byte MARKER = 1;

    final NamespacedKey key;
    final Messages messages;

    public MenuItem(Plugin plugin, Messages messages) {
        this.key = new NamespacedKey(plugin, "menu_item");
        this.messages = messages;
    }

    public ItemStack create() {
        ItemStack item = ItemStack.of(MATERIAL);
        item.editMeta(meta -> {
            meta.displayName(this.messages.text("menu.item.name").decoration(TextDecoration.ITALIC, false));
            List<Component> lore = new ArrayList<>();
            for (Component line : this.messages.lines("menu.item.lore")) {
                lore.add(line.decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(lore);
            meta.setEnchantmentGlintOverride(true);
            meta.setMaxStackSize(1);
            meta.getPersistentDataContainer().set(this.key, PersistentDataType.BYTE, MARKER);
        });
        return item;
    }

    public boolean isMenuItem(@Nullable ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(this.key, PersistentDataType.BYTE);
    }

    /** Whether the player already carries a menu item (whole inventory including the off hand). */
    public boolean hasMenuItem(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isMenuItem(item)) return true;
        }
        return false;
    }
}
