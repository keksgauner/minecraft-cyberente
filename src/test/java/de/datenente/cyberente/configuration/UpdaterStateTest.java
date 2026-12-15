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

import de.datenente.cyberente.updater.pack.ActivePack;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdaterStateTest {

    static final Logger LOGGER = Logger.getLogger(UpdaterStateTest.class.getName());
    static final ActivePack PACK = new ActivePack(
            URI.create("https://github.com/keksgauner/minecraft-cyberente-resource-pack/releases/download/v3.0.2/"
                    + "CyberEnte-ResourcePack-Java.zip"),
            "57a65afb1c66c9ace304aec53088bc04e6d78c4d",
            "3.0.2");

    @Test
    void activePackSurvivesARestart(@TempDir Path folder) {
        UpdaterState state = new UpdaterState(LOGGER, folder);
        assertTrue(state.activePack().isEmpty());
        state.activate(PACK);
        assertEquals(PACK, new UpdaterState(LOGGER, folder).activePack().orElseThrow());
    }

    @Test
    void oldStateFileIsRenamed(@TempDir Path folder) throws IOException {
        new UpdaterState(LOGGER, folder).activate(PACK);
        Files.move(folder.resolve(UpdaterState.FILE_NAME), folder.resolve(UpdaterState.OLD_FILE_NAME));
        assertEquals(PACK, new UpdaterState(LOGGER, folder).activePack().orElseThrow());
        assertFalse(Files.exists(folder.resolve(UpdaterState.OLD_FILE_NAME)));
        assertTrue(Files.exists(folder.resolve(UpdaterState.FILE_NAME)));
    }

    @Test
    void newLockFileWinsOverTheOldOne(@TempDir Path folder) throws IOException {
        new UpdaterState(LOGGER, folder).activate(PACK);
        Files.writeString(folder.resolve(UpdaterState.OLD_FILE_NAME), "{}", StandardCharsets.UTF_8);
        assertEquals(PACK, new UpdaterState(LOGGER, folder).activePack().orElseThrow());
        assertTrue(Files.exists(folder.resolve(UpdaterState.OLD_FILE_NAME)));
    }

    @Test
    void lastCheckSurvivesARestart(@TempDir Path folder) throws IOException {
        UpdaterState state = new UpdaterState(LOGGER, folder);
        assertTrue(state.lastCheck().isEmpty());
        Instant time = Instant.parse("2026-12-14T08:00:00Z");
        state.checked(time);
        state.activate(PACK);
        UpdaterState reloaded = new UpdaterState(LOGGER, folder);
        assertEquals(time, reloaded.lastCheck().orElseThrow());
        assertEquals(PACK, reloaded.activePack().orElseThrow());
        Files.writeString(
                folder.resolve(UpdaterState.FILE_NAME), "{\"lastCheck\": \"gestern\"}", StandardCharsets.UTF_8);
        assertTrue(new UpdaterState(LOGGER, folder).lastCheck().isEmpty());
    }

    @Test
    void editedValuesAreNotSent(@TempDir Path folder) throws IOException {
        Files.writeString(
                folder.resolve(UpdaterState.FILE_NAME),
                "{\"resourcePack\": {\"url\": \"http://example.org/x.zip\", \"sha1\": \"" + PACK.sha1()
                        + "\", \"version\": \"3.0.2\"}}",
                StandardCharsets.UTF_8);
        assertTrue(new UpdaterState(LOGGER, folder).activePack().isEmpty());
        Files.writeString(
                folder.resolve(UpdaterState.FILE_NAME),
                "{\"resourcePack\": {\"url\": \"" + PACK.url() + "\", \"sha1\": \"kurz\", \"version\": \"3.0.2\"}}",
                StandardCharsets.UTF_8);
        assertTrue(new UpdaterState(LOGGER, folder).activePack().isEmpty());
    }
}
