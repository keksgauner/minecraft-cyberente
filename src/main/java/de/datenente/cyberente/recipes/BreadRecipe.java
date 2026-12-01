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

public class BreadRecipe {

    public static void register(Plugin plugin, Messages messages) {
        ItemStack halfBread = createItem(messages.text("item.half-bread"), "cyberente:half_bread", 1);
        CustomShapedRecipe.of()
                .key("half_bread")
                .shape("   ", " B ", "   ")
                .ingredient('B', Material.BREAD)
                .result(halfBread)
                .register(plugin);

        ItemStack quarterBread = createItem(messages.text("item.quarter-bread"), "cyberente:quarter_bread", 2);
        CustomShapedRecipe.of()
                .key("quarter_bread")
                .shape("   ", " H ", "   ")
                .ingredient('H', halfBread)
                .result(quarterBread)
                .register(plugin);

        CustomShapedRecipe.of()
                .key("rett_bread")
                .shape("   ", " Q ", "   ")
                .ingredient('Q', quarterBread)
                .result(createItem(messages.text("item.rett-bread"), "cyberente:rett_bread", 3))
                .register(plugin);

        ItemStack drillBread = createItem(messages.text("item.drill-bread"), "cyberente:drill_bread", 4);
        CustomShapedRecipe.of()
                .key("drill_bread")
                .shape(" S ", " B ", "   ")
                .ingredient('S', Material.SUGAR)
                .ingredient('B', Material.BREAD)
                .result(drillBread)
                .register(plugin);

        ItemStack bireBread = createItem(messages.text("item.bire-bread"), "cyberente:bire_bread", 5);
        CustomShapedRecipe.of()
                .key("bire_bread")
                .shape(" A ", " B ", "   ")
                .ingredient('A', Material.APPLE)
                .ingredient('B', Material.BREAD)
                .result(bireBread)
                .register(plugin);
    }

    static ItemStack createItem(Component name, String itemModel, int customModelData) {
        CustomItem customItem = new CustomItem(Material.BREAD);
        customItem.displayName(name);
        customItem.itemModel(itemModel);
        customItem.customModelData(customModelData);
        return customItem.asItemStack();
    }
}
