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

import de.datenente.cyberente.configuration.WorldsConfig;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.inventory.ComplexRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

/**
 * The random recipe worlds ({@code randomRecipes} in {@code worlds.json}): crafting gives another item there, fixed per
 * world and seed. Thread-safe (Folia: worlds craft on different threads).
 */
public final class RandomRecipes {

    /** A mapping belongs to a world and its seed, so a new seed needs no clearing of the cache. */
    private record Key(String world, long seed) {}

    private final Logger logger;
    private final WorldsConfig worldsConfig;
    private final Map<Key, RandomRecipeMapping> mappings = new ConcurrentHashMap<>();

    /** The results of all recipes; empty until {@link #load}. */
    private volatile Set<Material> pool = Set.of();

    public RandomRecipes(Logger logger, WorldsConfig worldsConfig) {
        this.logger = logger;
        this.worldsConfig = worldsConfig;
    }

    /** Collects the results of all recipes, once all plugins have added theirs, and checks the world groups. */
    public void load(Iterator<Recipe> recipes) {
        Set<Material> results = ConcurrentHashMap.newKeySet();
        recipes.forEachRemaining(recipe -> {
            Material material = recipe.getResult().getType();
            if (!material.isAir()) results.add(material);
        });
        this.pool = Set.copyOf(results);
        this.mappings.clear();
        for (String world : this.worldsConfig.getWorlds().keySet()) {
            if (!isRandom(world)) continue;
            this.logger.info("World " + world + " has random recipes (" + results.size() + " items)");
            if (!isIsolated(world)) {
                this.logger.warning("World " + world
                        + " has random recipes but no world group of its own: its items can "
                        + "be taken to other worlds. Use /worlds groups add and /worlds group <group> add " + world);
            }
        }
    }

    boolean isRandom(String world) {
        return this.worldsConfig.hasRandomRecipes(world);
    }

    /** Whether the world is in a world group and shares it only with other random recipe worlds. */
    boolean isIsolated(String world) {
        String group = this.worldsConfig.getWorldGroupKey(world);
        return group != null && this.worldsConfig.getWorldGroup(group).stream().allMatch(this::isRandom);
    }

    /** The mapping of a random recipe world; empty for all other worlds. */
    Optional<RandomRecipeMapping> mapping(World world) {
        String name = world.getName();
        if (!isRandom(name)) return Optional.empty();
        Long configured = this.worldsConfig.getWorld(name).getRecipeSeed();
        Key key = new Key(name, configured == null ? world.getSeed() : configured);
        return Optional.of(
                this.mappings.computeIfAbsent(key, ignored -> RandomRecipeMapping.create(this.pool, key.seed(), name)));
    }

    /**
     * What crafting gives in this world instead of {@code result}; empty if nothing changes. Special recipes stay
     * normal: their result takes over data of the ingredients (dyed shulker boxes with content, repaired tools, copied
     * maps), which would be lost.
     */
    Optional<ItemStack> replace(World world, Recipe recipe, ItemStack result) {
        if (recipe instanceof ComplexRecipe) return Optional.empty();
        return mapping(world)
                .map(mapping -> mapping.result(result.getType()))
                .map(item -> new ItemStack(item, Math.min(result.getAmount(), item.getMaxStackSize())));
    }

    /** Switches random recipes on with a new mapping; false if the world is not in {@code worlds.json}. */
    boolean shuffle(String world, long seed) {
        return this.worldsConfig.setRandomRecipes(world, true, seed);
    }

    /** Back to normal recipes; false if the world is not in {@code worlds.json}. */
    boolean disable(String world) {
        return this.worldsConfig.setRandomRecipes(world, false, null);
    }

    /** All worlds in {@code worlds.json}, for suggestions. */
    List<String> worlds() {
        return this.worldsConfig.getWorlds().keySet().stream().sorted().toList();
    }
}
