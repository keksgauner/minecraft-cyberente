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
package de.datenente.cyberente.recipes;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.CustomItem;
import de.datenente.cyberente.utils.CustomShapedRecipe;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

public class PotionRecipe {

    public static void register(Plugin plugin, Messages messages) {
        ItemStack colaPotion = createItem(messages.text("item.cola-potion"), "cyberente:cola_potion", 1);
        CustomShapedRecipe.of()
                .key("cola_potion")
                .shape(" S ", " P ", "   ")
                .ingredient('S', Material.SUGAR)
                .ingredient(
                        'P',
                        CustomItem.of(Material.POTION)
                                .potionType(PotionType.WATER)
                                .asItemStack())
                .result(colaPotion)
                .register(plugin);
    }

    static ItemStack createItem(Component name, String itemModel, int customModelData) {
        CustomItem customItem = CustomItem.of(Material.POTION);
        customItem.displayName(name);
        customItem.itemModel(itemModel);
        customItem.customModelData(customModelData);
        customItem.addCustomPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 10, 2), false);
        return customItem.asItemStack();
    }
}
