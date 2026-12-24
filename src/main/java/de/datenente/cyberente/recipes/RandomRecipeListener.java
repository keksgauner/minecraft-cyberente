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
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

/**
 * Swaps the results of crafting tables, the inventory grid and crafters in random recipe worlds, and keeps the items in
 * those worlds: ender chests and portals are closed there. All events come on the thread of the player or block.
 */
public final class RandomRecipeListener implements Listener {

    private final RandomRecipes recipes;
    private final RecipeDiscoveries discoveries;
    private final Messages messages;

    public RandomRecipeListener(RandomRecipes recipes, RecipeDiscoveries discoveries, Messages messages) {
        this.recipes = recipes;
        this.discoveries = discoveries;
        this.messages = messages;
    }

    // region Crafting
    /** Shows the swapped result. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        CraftingInventory inventory = event.getInventory();
        Recipe recipe = event.getRecipe();
        ItemStack result = inventory.getResult();
        if (recipe == null || result == null || result.isEmpty()) return;
        World world = event.getView().getPlayer().getWorld();
        this.recipes.replace(world, recipe, result).ifPresent(inventory::setResult);
    }

    /** Taking the result; crafting several at once is refused, the server would hand out the normal result again. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        World world = player.getWorld();
        ItemStack original = event.getRecipe().getResult();
        ItemStack swapped =
                this.recipes.replace(world, event.getRecipe(), original).orElse(null);
        if (swapped == null) return;
        if (event.isShiftClick() || event.getClick() == ClickType.CONTROL_DROP) {
            event.setCancelled(true);
            this.messages.send(player, "recipes.no-shift");
            return;
        }
        Material result = swapped.getType();
        RecipeDiscoveries.Discovery discovery =
                new RecipeDiscoveries.Discovery(world.getName(), original.getType(), result);
        this.recipes.mapping(world).ifPresent(mapping -> this.discoveries.add(player, discovery, mapping));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        World world = event.getBlock().getWorld();
        this.recipes.replace(world, event.getRecipe(), event.getResult()).ifPresent(event::setResult);
    }
    // endregion

    // region Keeping the items in the world
    /** The own ender chest is the same in all worlds. */
    @EventHandler(ignoreCancelled = true)
    public void onEnderChest(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        if (!this.recipes.isRandom(player.getWorld().getName())) return;
        if (!event.getInventory().equals(player.getEnderChest())) return;
        event.setCancelled(true);
        this.messages.send(player, "recipes.no-ender-chest");
    }

    /** Portals lead to the normal nether and end; called every tick for players, items and mobs inside one. */
    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEnterEvent event) {
        if (!this.recipes.isRandom(event.getEntity().getWorld().getName())) return;
        event.setCancelled(true);
        if (event.getEntity() instanceof Player player) {
            player.sendActionBar(this.messages.text("recipes.no-portal"));
        }
    }
    // endregion
}
