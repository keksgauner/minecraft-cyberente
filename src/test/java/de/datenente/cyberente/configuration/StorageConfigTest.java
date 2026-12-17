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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StorageConfigTest {

    static final Logger LOGGER = Logger.getLogger(StorageConfigTest.class.getName());

    static StorageConfig config(Path folder, String json) throws IOException {
        Files.writeString(folder.resolve("storage.json"), json, StandardCharsets.UTF_8);
        return new StorageConfig(LOGGER, folder);
    }

    static String written(Path folder) throws IOException {
        return Files.readString(folder.resolve("storage.json"), StandardCharsets.UTF_8);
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
}
