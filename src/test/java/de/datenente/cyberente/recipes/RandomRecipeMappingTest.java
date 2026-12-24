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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class RandomRecipeMappingTest {

    static final List<Material> POOL = List.of(
            Material.STICK,
            Material.OAK_PLANKS,
            Material.FISHING_ROD,
            Material.CAKE,
            Material.BREAD,
            Material.CHEST,
            Material.LADDER,
            Material.TORCH);

    static List<Material> results(RandomRecipeMapping mapping) {
        return POOL.stream().map(mapping::result).toList();
    }

    @Test
    void everyItemIsGivenOnceAndNeverForItself() {
        for (long seed = 0; seed < 50; seed++) {
            RandomRecipeMapping mapping = RandomRecipeMapping.create(POOL, seed, "chaos");
            assertEquals(new HashSet<>(POOL), new HashSet<>(results(mapping)));
            for (Material item : POOL) assertNotEquals(item, mapping.result(item));
        }
    }

    @Test
    void sameSeedGivesTheSameMappingInAnyOrder() {
        List<Material> other = new ArrayList<>(POOL);
        Collections.reverse(other);
        other.add(Material.CAKE);
        assertEquals(
                results(RandomRecipeMapping.create(POOL, 42, "chaos")),
                results(RandomRecipeMapping.create(other, 42, "chaos")));
    }

    @Test
    void seedAndWorldChangeTheMapping() {
        Set<List<Material>> different = new HashSet<>();
        for (long seed = 0; seed < 20; seed++) {
            different.add(results(RandomRecipeMapping.create(POOL, seed, "chaos")));
            different.add(results(RandomRecipeMapping.create(POOL, seed, "chaos2")));
        }
        assertNotEquals(1, different.size());
    }

    @Test
    void smallPools() {
        assertEquals(0, RandomRecipeMapping.create(List.of(), 1, "chaos").size());
        assertNull(
                RandomRecipeMapping.create(List.of(Material.CAKE), 1, "chaos").result(Material.CAKE));
        RandomRecipeMapping two = RandomRecipeMapping.create(List.of(Material.CAKE, Material.STICK), 1, "chaos");
        assertEquals(Material.STICK, two.result(Material.CAKE));
        assertEquals(Material.CAKE, two.result(Material.STICK));
    }

    @Test
    void unknownItemsStay() {
        assertNull(RandomRecipeMapping.create(POOL, 1, "chaos").result(Material.BEDROCK));
    }
}
