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
package de.datenente.cyberente.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.*;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;

@Getter
@Setter
public class CustomItem {

    ItemStack itemStack;
    ItemFactory itemFactory;
    ItemMeta itemMeta;

    /**
     * Translates a MiniMessage formatted string into a Component.
     *
     * @param text the MiniMessage formatted string to translate
     * @return the translated Component
     */
    public static Component text(final String text) {
        return MiniMessage.miniMessage().deserialize(text);
    }

    public static CustomItem of(final Material material) {
        return new CustomItem(material);
    }

    public CustomItem(final Material material) {
        this.itemFactory = Bukkit.getItemFactory();
        this.itemStack = ItemStack.of(material);

        if (this.getItemStack().getItemMeta() == null) {
            this.itemMeta =
                    this.getItemFactory().getItemMeta(this.getItemStack().getType());
        } else {
            this.itemMeta = this.getItemStack().getItemMeta();
        }
    }

    public ItemStack asItemStack() {
        if (this.getItemStack().getType() == Material.AIR) {
            return this.getItemStack();
        }

        this.getItemStack().setItemMeta(this.getItemFactory().asMetaFor(this.getItemMeta(), this.getItemStack()));
        return this.getItemStack();
    }

    // region Name, lore and model
    public CustomItem displayName(final Component component) {
        this.getItemMeta().displayName(component);
        return this;
    }

    public CustomItem displayName(final String name) {
        this.displayName(text(name));
        return this;
    }

    public CustomItem lore(final Component... lore) {
        final List<Component> loreList = new ArrayList<>(Arrays.asList(lore));
        this.getItemMeta().lore(loreList);
        return this;
    }

    public CustomItem lore(final String... lore) {
        final List<Component> loreList = new ArrayList<>();
        Arrays.stream(lore).forEach(l -> loreList.add(text(l)));
        this.getItemMeta().lore(loreList);
        return this;
    }

    public CustomItem itemModel(final String key) {
        final String[] splitKey = key.split(":");
        if (splitKey.length == 2) {
            this.getItemMeta().setItemModel(new NamespacedKey(splitKey[0], splitKey[1]));
            return this;
        }
        throw new IllegalStateException("Invalid item model key: " + key);
    }

    public CustomItem itemModel(final NamespacedKey namespacedKey) {
        this.getItemMeta().setItemModel(namespacedKey);

        return this;
    }

    /**
     * Custom model data as a single float, the same value the old {@code setCustomModelData(int)}
     * wrote (resource packs select it with {@code minecraft:custom_model_data}, index 0).
     */
    public CustomItem customModelData(final float value) {
        final CustomModelDataComponent component = this.getItemMeta().getCustomModelDataComponent();
        component.setFloats(List.of(value));
        this.getItemMeta().setCustomModelDataComponent(component);
        return this;
    }
    // endregion

    // region Amount and potions
    public CustomItem amount(final int size) {
        this.getItemStack().setAmount(size);
        return this;
    }

    public CustomItem potionType(final PotionType potionType) {
        if (this.getItemMeta() instanceof final PotionMeta potionMeta) {
            potionMeta.setBasePotionType(potionType);
            return this;
        }
        throw new IllegalStateException("Item is not a potion");
    }

    public CustomItem addCustomPotionEffect(final PotionEffect potionEffect, final boolean overwrite) {
        if (this.getItemMeta() instanceof final PotionMeta potionMeta) {
            potionMeta.addCustomEffect(potionEffect, overwrite);
            return this;
        }
        throw new IllegalStateException("Item is not a potion");
    }
    // endregion
}
