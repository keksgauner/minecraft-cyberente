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
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.updater.UpdaterSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StorageConfigTest {

    static final Logger LOGGER = Logger.getLogger(StorageConfigTest.class.getName());

    static StorageConfig config(Path folder, String json) throws IOException {
        Files.writeString(folder.resolve("storage.json"), json, StandardCharsets.UTF_8);
        return new StorageConfig(LOGGER, folder);
    }

    @Test
    void updaterDefaultsAreWrittenIntoOldFiles(@TempDir Path folder) throws IOException {
        StorageConfig config = config(folder, "{\"chickenRewardEnabled\": false}");
        assertEquals(new UpdaterSettings(true, true, Duration.ofHours(6)), config.getUpdaterSettings());
        String written = Files.readString(folder.resolve("storage.json"), StandardCharsets.UTF_8);
        assertTrue(written.contains("\"checkIntervalHours\": 6"), written);
    }

    @Test
    void updaterKeysMayBeMissingOrNull(@TempDir Path folder) throws IOException {
        StorageConfig partial = config(folder, "{\"updater\": {\"autoDownload\": false}}");
        assertEquals(new UpdaterSettings(true, false, Duration.ofHours(6)), partial.getUpdaterSettings());
        StorageConfig empty = config(folder, "{\"updater\": null}");
        assertEquals(new UpdaterSettings(true, true, Duration.ofHours(6)), empty.getUpdaterSettings());
    }

    @Test
    void intervalIsAtLeastOneHour(@TempDir Path folder) throws IOException {
        StorageConfig config = config(folder, "{\"updater\": {\"notify\": false, \"checkIntervalHours\": 0}}");
        assertEquals(new UpdaterSettings(false, true, Duration.ofHours(1)), config.getUpdaterSettings());
    }
}
