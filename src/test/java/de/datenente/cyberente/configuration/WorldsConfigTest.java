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
package de.datenente.cyberente.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldsConfigTest {

    static final Logger LOGGER = Logger.getLogger(WorldsConfigTest.class.getName());

    static WorldsConfig config(Path folder, String json) throws IOException {
        Files.writeString(folder.resolve(WorldsConfig.FILE_NAME), json, StandardCharsets.UTF_8);
        return new WorldsConfig(LOGGER, folder, WorldTypes.bundled());
    }

    static String written(Path folder) throws IOException {
        return Files.readString(folder.resolve(WorldsConfig.FILE_NAME), StandardCharsets.UTF_8);
    }

    @Test
    void oldUpdaterKeyIsIgnoredAndDropped(@TempDir Path folder) throws IOException {
        config(folder, "{\"updater\": {\"notify\": false, \"autoDownload\": true, \"checkIntervalHours\": 6}}");
        assertFalse(written(folder).contains("updater"), written(folder));
        assertFalse(written(folder).contains("checkIntervalHours"), written(folder));
    }

    @Test
    void settingsMovedToConfigJsonAreDropped(@TempDir Path folder) throws IOException {
        config(
                folder,
                "{\"worldGroups\": {\"space\": [\"moon\"]}, \"flagMaxPerChunk\": 4, \"restart\": {\"mode\": \"auto\"}}");
        assertFalse(written(folder).contains("flagMaxPerChunk"), written(folder));
        assertFalse(written(folder).contains("restart"), written(folder));
        assertTrue(written(folder).contains("moon"), written(folder));
    }

    @Test
    void oldStorageJsonIsRenamedToWorldsJson(@TempDir Path folder) throws IOException {
        Files.writeString(
                folder.resolve(WorldsConfig.OLD_FILE_NAME),
                "{\"worldGroups\": {\"space\": [\"moon\"]}}",
                StandardCharsets.UTF_8);

        WorldsConfig config = new WorldsConfig(LOGGER, folder, WorldTypes.bundled());

        assertFalse(Files.exists(folder.resolve(WorldsConfig.OLD_FILE_NAME)));
        assertTrue(written(folder).contains("moon"), written(folder));
        assertTrue(config.isSpaceWorld("moon"));
    }

    @Test
    void randomRecipesAreSavedAndSurviveRegisteringAgain(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(folder, "{\"worlds\": {\"chaos\": {\"environment\": \"NORMAL\"}}}");
        assertFalse(config.hasRandomRecipes("chaos"));

        assertTrue(config.setRandomRecipes("chaos", true, 1234L));
        config.setWorld("chaos", World.Environment.NORMAL, null);

        WorldsConfig reloaded = new WorldsConfig(LOGGER, folder, WorldTypes.bundled());
        assertTrue(reloaded.hasRandomRecipes("chaos"));
        assertEquals(1234L, reloaded.getWorld("chaos").getRecipeSeed());
    }

    @Test
    void worldTypesKeepTheirNamesInTheFile(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(
                folder,
                "{\"worlds\": {\"luna\": {\"generator\": \"MOON\", \"environment\": \"NORMAL\"},"
                        + " \"flat\": {\"generator\": \"NONE\", \"environment\": \"NORMAL\"}}}");

        assertTrue(config.isSpaceWorld("luna"));
        assertFalse(config.isSpaceWorld("flat"));
        assertTrue(written(folder).contains("\"MOON\""), written(folder));
    }

    @Test
    void unknownWorldTypeStaysInTheFile(@TempDir Path folder) throws IOException {
        WorldsConfig config =
                config(folder, "{\"worlds\": {\"titan\": {\"generator\": \"TITAN\", \"environment\": \"NORMAL\"}}}");

        assertFalse(config.isSpaceWorld("titan"));
        assertTrue(written(folder).contains("\"TITAN\""), written(folder));
    }

    @Test
    void randomRecipesNeedARegisteredWorld(@TempDir Path folder) throws IOException {
        WorldsConfig config = config(folder, "{}");
        assertFalse(config.setRandomRecipes("world", true, null));
        assertFalse(config.hasRandomRecipes("world"));
    }
}
