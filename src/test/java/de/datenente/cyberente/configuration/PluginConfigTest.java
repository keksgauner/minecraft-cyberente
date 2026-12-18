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

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.restart.RestartMode;
import de.datenente.cyberente.vehicles.HornKind;
import de.datenente.cyberente.vehicles.HornTune;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginConfigTest {

    static final Logger LOGGER = Logger.getLogger(PluginConfigTest.class.getName());

    static void write(Path folder, String file, String json) throws IOException {
        Files.writeString(folder.resolve(file), json, StandardCharsets.UTF_8);
    }

    static JsonObject written(Path folder) throws IOException {
        return JsonParser.parseString(Files.readString(folder.resolve(PluginConfig.FILE_NAME), StandardCharsets.UTF_8))
                .getAsJsonObject();
    }

    @Test
    void newFileHasAllKeysWithTheOldBuiltInValues(@TempDir Path folder) throws IOException {
        PluginConfig config = new PluginConfig(LOGGER, folder);

        JsonObject json = written(folder);
        assertEquals(PluginConfig.CONFIG_VERSION, json.get("configVersion").getAsInt());
        for (String section : new String[] {
            "features",
            "restart",
            "flags",
            "vehicle",
            "homes",
            "afk",
            "chatImage",
            "sign",
            "dropChest",
            "stats",
            "teleport",
            "vanish"
        }) {
            assertTrue(json.has(section), section);
        }
        assertTrue(config.isChickenRewardEnabled());
        assertFalse(config.isCheatBlockEnabled());
        assertTrue(config.isDeathMessagesEnabled());
        assertEquals(RestartMode.STOP, config.getRestartMode());
        assertEquals(30, config.getRestartCountdownSeconds());
        assertEquals(8, config.getFlagMaxPerChunk());
        assertEquals(128, config.getFlagMaxDisplays());
        assertEquals(4, config.getFlagUpdatePeriod());
        assertEquals(64, config.getFlagMaxDesignSize());
        assertEquals(8.0, config.getFlagMaxLength());
        assertEquals(6.0, config.getFlagMaxHeight());
        assertEquals(43.2, config.getVehicleMaxSpeedKmh());
        assertEquals(3, config.getMaxHomes());
        assertEquals(300, config.getAfkTimeoutSeconds());
        assertEquals(30, config.getChatImageCooldownSeconds());
        assertEquals(60, config.getChatImageMaxWidth());
        assertEquals(40, config.getChatImageMaxHeight());
        assertEquals(5, config.getSignRange());
        assertEquals(10, config.getDropChestRange());
        assertEquals(10, config.getStatsTopLimit());
    }

    @Test
    void settingsFromStorageJsonAreTakenOnce(@TempDir Path folder) throws IOException {
        write(
                folder,
                "storage.json",
                "{\"chickenRewardEnabled\": false, \"cheatBlockEnabled\": true, \"deathMessagesEnabled\": false,"
                        + " \"flagMaxPerChunk\": 4, \"flagMaxDisplays\": 256, \"flagUpdatePeriod\": 2,"
                        + " \"restart\": {\"mode\": \"auto\"}}");

        PluginConfig config = new PluginConfig(LOGGER, folder);

        assertFalse(config.isChickenRewardEnabled());
        assertTrue(config.isCheatBlockEnabled());
        assertFalse(config.isDeathMessagesEnabled());
        assertEquals(4, config.getFlagMaxPerChunk());
        assertEquals(256, config.getFlagMaxDisplays());
        assertEquals(2, config.getFlagUpdatePeriod());
        assertEquals(RestartMode.AUTO, config.getRestartMode());

        // storage.json drops the keys on its next save; config.json keeps them
        new StorageConfig(LOGGER, folder);
        assertFalse(Files.readString(folder.resolve("storage.json")).contains("flagMaxPerChunk"));
        assertEquals(4, new PluginConfig(LOGGER, folder).getFlagMaxPerChunk());
    }

    @Test
    void existingConfigJsonIsNotOverwrittenFromStorageJson(@TempDir Path folder) throws IOException {
        write(folder, "storage.json", "{\"flagMaxPerChunk\": 4}");
        write(folder, PluginConfig.FILE_NAME, "{\"configVersion\": 1, \"flags\": {\"maxPerChunk\": 12}}");

        assertEquals(12, new PluginConfig(LOGGER, folder).getFlagMaxPerChunk());
    }

    @Test
    void missingKeysAndSectionsGetTheirDefault(@TempDir Path folder) throws IOException {
        write(
                folder,
                PluginConfig.FILE_NAME,
                "{\"configVersion\": 1, \"flags\": {\"maxLength\": 10}, \"homes\": null}");

        PluginConfig config = new PluginConfig(LOGGER, folder);

        assertEquals(10.0, config.getFlagMaxLength());
        assertEquals(6.0, config.getFlagMaxHeight());
        assertEquals(3, config.getMaxHomes());
        JsonObject flags = written(folder).getAsJsonObject("flags");
        assertEquals(10.0, flags.get("maxLength").getAsDouble());
        assertTrue(flags.has("maxHeight"));
        assertTrue(written(folder).getAsJsonObject("homes").has("maxHomes"));
    }

    @Test
    void valuesOutsideTheirRangeAreClampedButKeptInTheFile(@TempDir Path folder) throws IOException {
        write(
                folder,
                PluginConfig.FILE_NAME,
                "{\"configVersion\": 1, \"flags\": {\"maxLength\": 100, \"updatePeriod\": 0, \"maxDesignSize\": 2},"
                        + " \"vehicle\": {\"maxSpeedKmh\": 500}, \"afk\": {\"timeoutSeconds\": 5},"
                        + " \"chatImage\": {\"cooldownSeconds\": -1}, \"restart\": {\"mode\": \"reboot\","
                        + " \"countdownSeconds\": 0}}");

        PluginConfig config = new PluginConfig(LOGGER, folder);

        assertEquals(PluginConfig.MAX_FLAG_LENGTH, config.getFlagMaxLength());
        assertEquals(1, config.getFlagUpdatePeriod());
        assertEquals(PluginConfig.MIN_DESIGN_SIZE, config.getFlagMaxDesignSize());
        assertEquals(PluginConfig.MAX_SPEED_KMH, config.getVehicleMaxSpeedKmh());
        assertEquals(PluginConfig.MIN_AFK_SECONDS, config.getAfkTimeoutSeconds());
        assertEquals(0, config.getChatImageCooldownSeconds());
        assertEquals(RestartMode.STOP, config.getRestartMode());
        assertEquals(1, config.getRestartCountdownSeconds());
        assertEquals(
                100.0, written(folder).getAsJsonObject("flags").get("maxLength").getAsDouble());
    }

    @Test
    void hornsHaveTheirDefaultsAlsoInAnOldVehicleSection(@TempDir Path folder) throws IOException {
        write(folder, PluginConfig.FILE_NAME, "{\"configVersion\": 1, \"vehicle\": {\"maxSpeedKmh\": 40}}");

        PluginConfig config = new PluginConfig(LOGGER, folder);

        HornTune classic = config.getHorn(HornKind.CLASSIC);
        assertEquals("minecraft:block.note_block.didgeridoo", classic.sound());
        assertEquals(2, classic.notes().size());
        assertEquals(5, config.getHorn(HornKind.MELODY).notes().size());
        JsonObject horns = written(folder).getAsJsonObject("vehicle").getAsJsonObject("horns");
        for (HornKind kind : HornKind.values()) {
            assertTrue(horns.has(kind.id()), kind.id());
            assertFalse(config.getHorn(kind).notes().isEmpty(), kind.id());
        }
        // The siren alternates two tones and fits into the 5 seconds
        HornTune siren = config.getHorn(HornKind.SIREN);
        assertEquals(
                2, siren.notes().stream().map(HornTune.Note::note).distinct().count());
        assertTrue(siren.length() <= PluginConfig.MAX_HORN_TICKS);
    }

    @Test
    void brokenHornsFallBackToTheDefault(@TempDir Path folder) throws IOException {
        write(
                folder,
                PluginConfig.FILE_NAME,
                "{\"configVersion\": 1, \"vehicle\": {\"horns\": {"
                        + "\"classic\": {\"sound\": \"Not A Sound!\", \"volume\": 99, \"notes\": []},"
                        + "\"melody\": {\"sound\": \"block.note_block.bell\", \"volume\": 1,"
                        + " \"notes\": [{\"note\": 30, \"ticks\": 60}, {\"note\": -3, \"ticks\": 60},"
                        + " {\"note\": 12, \"ticks\": 60}]}}}}");

        PluginConfig config = new PluginConfig(LOGGER, folder);

        HornTune classic = config.getHorn(HornKind.CLASSIC);
        assertEquals("minecraft:block.note_block.didgeridoo", classic.sound());
        assertEquals((float) PluginConfig.MAX_HORN_VOLUME, classic.volume());
        assertEquals(2, classic.notes().size());
        HornTune melody = config.getHorn(HornKind.MELODY);
        assertEquals("block.note_block.bell", melody.sound());
        // Notes clamped to 0..24 and 20 ticks; cut off after 5 seconds
        assertEquals(
                List.of(new HornTune.Note(24, 20), new HornTune.Note(0, 20), new HornTune.Note(12, 20)),
                melody.notes());
    }
}
