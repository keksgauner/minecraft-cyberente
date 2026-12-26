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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RandomRecipesTest {

    static final Logger LOGGER = Logger.getLogger(RandomRecipesTest.class.getName());

    @Test
    void onlyAGroupOfRandomWorldsKeepsTheItems(@TempDir Path folder) throws IOException {
        String json = "{\"worlds\": {\"alone\": {\"randomRecipes\": true}, \"mixed\": {\"randomRecipes\": true},"
                + " \"free\": {\"randomRecipes\": true}, \"moon\": {}},"
                + " \"worldGroups\": {\"chaos\": [\"alone\"], \"space\": [\"moon\", \"mixed\"]}}";
        Files.writeString(folder.resolve(WorldsConfig.FILE_NAME), json, StandardCharsets.UTF_8);
        RandomRecipes recipes = new RandomRecipes(LOGGER, new WorldsConfig(LOGGER, folder, WorldTypes.bundled()));

        assertTrue(recipes.isIsolated("alone"));
        assertFalse(recipes.isIsolated("mixed"));
        assertFalse(recipes.isIsolated("free"));
        assertFalse(recipes.isRandom("moon"));
        assertTrue(recipes.disable("alone"));
        assertFalse(recipes.isRandom("alone"));
        assertFalse(recipes.shuffle("unknown", 1));
    }
}
