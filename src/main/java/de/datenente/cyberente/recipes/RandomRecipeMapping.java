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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.bukkit.Material;
import org.jspecify.annotations.Nullable;

/**
 * Which item a recipe gives instead of its own result in one random recipe world. Every item of the pool is given for
 * exactly one other item, so nothing appears that could not be crafted before.
 */
final class RandomRecipeMapping {

    private final Map<Material, Material> results;

    private RandomRecipeMapping(Map<Material, Material> results) {
        this.results = results;
    }

    /**
     * Shuffles the pool with the seed and maps every item to the next one. The same items, seed and world always give
     * the same mapping, whatever the order of the pool. Empty for less than two items.
     */
    static RandomRecipeMapping create(Collection<Material> pool, long seed, String world) {
        List<Material> shuffled = new ArrayList<>(pool.stream()
                .distinct()
                .sorted(Comparator.comparing(Material::name))
                .toList());
        Map<Material, Material> results = new EnumMap<>(Material.class);
        if (shuffled.size() < 2) return new RandomRecipeMapping(results);
        Collections.shuffle(shuffled, new Random(seed ^ world.hashCode()));
        for (int i = 0; i < shuffled.size(); i++) {
            results.put(shuffled.get(i), shuffled.get((i + 1) % shuffled.size()));
        }
        return new RandomRecipeMapping(results);
    }

    /** The item given instead of {@code original}; null if it is not in the pool. */
    @Nullable Material result(Material original) {
        return this.results.get(original);
    }

    int size() {
        return this.results.size();
    }
}
