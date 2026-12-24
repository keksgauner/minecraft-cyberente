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
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.recipes.RecipeDiscoveries.Discovery;
import java.util.List;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class RecipeDiscoveriesTest {

    /** Two items: each gives the other. */
    static final RandomRecipeMapping MAPPING =
            RandomRecipeMapping.create(List.of(Material.CAKE, Material.STICK), 1, "chaos");

    @Test
    void textRoundTrip() {
        Discovery discovery = new Discovery("chaos", Material.CAKE, Material.STICK);
        assertEquals("chaos:CAKE:STICK", discovery.serialize());
        assertEquals(discovery, Discovery.parse(discovery.serialize()).orElseThrow());
    }

    @Test
    void brokenEntriesAreSkipped() {
        for (String text : List.of("", "chaos", "chaos:CAKE", "chaos:CAKE:NO_SUCH_ITEM", "a:CAKE:STICK:b")) {
            assertTrue(Discovery.parse(text).isEmpty(), text);
        }
    }

    @Test
    void outdatedEntriesOfTheSameWorldAreDropped() {
        Discovery outdated = new Discovery("chaos", Material.CAKE, Material.BREAD);
        Discovery otherWorld = new Discovery("chaos2", Material.CAKE, Material.BREAD);
        Discovery valid = new Discovery("chaos", Material.STICK, Material.CAKE);
        Discovery added = new Discovery("chaos", Material.CAKE, Material.STICK);
        assertEquals(
                List.of(otherWorld, valid, added),
                RecipeDiscoveries.with(List.of(outdated, otherWorld, valid), added, MAPPING));
    }

    @Test
    void pagesAndNumbers() {
        assertEquals(1, RecipesCommand.pages(0));
        assertEquals(1, RecipesCommand.pages(10));
        assertEquals(2, RecipesCommand.pages(11));
        assertEquals(-5, RecipesCommand.number("-5").orElseThrow());
        assertTrue(RecipesCommand.number("abc").isEmpty());
    }
}
