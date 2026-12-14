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

import de.datenente.cyberente.updater.AutoUpdate;
import de.datenente.cyberente.updater.PluginEntry;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdaterConfigTest {

    static final Logger LOGGER = Logger.getLogger(UpdaterConfigTest.class.getName());

    static UpdaterConfig config(Path folder, String json) throws IOException {
        Files.writeString(folder.resolve(UpdaterConfig.FILE_NAME), json, StandardCharsets.UTF_8);
        return new UpdaterConfig(LOGGER, folder);
    }

    static String written(Path folder) throws IOException {
        return Files.readString(folder.resolve(UpdaterConfig.FILE_NAME), StandardCharsets.UTF_8);
    }

    @Test
    void newFileHasTheServerPlugins(@TempDir Path folder) {
        UpdaterConfig config = new UpdaterConfig(LOGGER, folder);
        assertTrue(config.isNotify());
        List<PluginEntry> entries = config.getPluginEntries();
        assertEquals(
                List.of(
                        "Geyser-Spigot",
                        "floodgate",
                        "ViaVersion",
                        "ViaBackwards",
                        "ViaRewind",
                        "InteractionVisualizer",
                        "NBTAPI",
                        "Plan",
                        "BlueMap"),
                entries.stream().map(PluginEntry::plugin).toList());
        // Calculator is an own plugin without a source
        assertTrue(entries.stream().noneMatch(entry -> entry.plugin().equalsIgnoreCase("Calculator")));
        PluginEntry geyser = entries.getFirst();
        assertFalse(geyser.install());
        assertEquals(List.of("release", "beta"), geyser.versionTypes());
        assertEquals(PluginEntry.SourceType.NONE, entries.get(1).source());
        assertTrue(entries.subList(2, entries.size()).stream()
                .allMatch(entry -> entry.install() && entry.source() == PluginEntry.SourceType.MODRINTH));
        ResourcePackSettings pack = config.getResourcePackSettings();
        assertTrue(pack.sendsJava());
        assertFalse(pack.required());
        assertEquals(Path.of("plugins", "Geyser-Spigot"), pack.geyserFolder());
        AutoUpdate auto = config.getAutoUpdate();
        assertEquals(Set.of("resourcepack"), auto.targets());
        assertEquals(Duration.ofHours(8), auto.interval());
    }

    @Test
    void autoInstallAndInterval(@TempDir Path folder) throws IOException {
        AutoUpdate auto = config(folder, """
                        {"autoInstall": ["all"], "checkIntervalHours": 0}""").getAutoUpdate();
        assertEquals(Set.of("all"), auto.targets());
        assertFalse(auto.periodic());
        AutoUpdate off = config(folder, """
                        {"autoInstall": [], "checkIntervalHours": -3}""").getAutoUpdate();
        assertTrue(off.targets().isEmpty());
        assertEquals(Duration.ZERO, off.interval());
        AutoUpdate missing = config(folder, """
                        {"autoInstall": null}""").getAutoUpdate();
        assertTrue(missing.targets().isEmpty());
    }

    @Test
    void missingKeysAreCompletedAndOwnListsKept(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"notify": false, "plugins": [
                  {"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion"},
                  {"plugin": "Kaputt", "source": "ftp"}
                ]}
                """);
        assertFalse(config.isNotify());
        assertEquals(
                List.of("ViaVersion"),
                config.getPluginEntries().stream().map(PluginEntry::plugin).toList());
        String written = written(folder);
        assertTrue(written.contains("\"resourcePack\""), written);
        assertTrue(written.contains("\"geyserFolder\": \"plugins/Geyser-Spigot\""), written);
        assertFalse(written.contains("BlueMap"), written);
        // Unset optional fields are not written as null
        assertFalse(written.contains("null"), written);
    }

    @Test
    void oddPackValuesFallBack(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"resourcePack": {"enabled": true, "repo": "kein repo", "java": "immer", "required": true}}
                """);
        ResourcePackSettings pack = config.getResourcePackSettings();
        assertEquals("keksgauner/minecraft-cyberente-resource-pack", pack.repository());
        assertEquals(ResourcePackSettings.JavaDelivery.JOIN, pack.java());
        assertTrue(pack.required());
        UpdaterConfig off = config(folder, "{\"resourcePack\": {\"java\": \"off\"}}");
        assertFalse(off.getResourcePackSettings().sendsJava());
    }
}
