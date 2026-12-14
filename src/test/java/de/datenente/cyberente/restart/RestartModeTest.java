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
package de.datenente.cyberente.restart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RestartModeTest {

    @Test
    void parsesTheModes() {
        assertEquals(Optional.of(RestartMode.AUTO), RestartMode.parse("auto"));
        assertEquals(Optional.of(RestartMode.RESTART), RestartMode.parse(" Restart "));
        assertEquals(Optional.of(RestartMode.STOP), RestartMode.parse("STOP"));
        assertTrue(RestartMode.parse("reboot").isEmpty());
        assertTrue(RestartMode.parse(null).isEmpty());
    }

    @Test
    void autoRestartsOnlyWithAScript() {
        assertTrue(RestartMode.AUTO.usesRestartScript(true));
        assertFalse(RestartMode.AUTO.usesRestartScript(false));
        assertTrue(RestartMode.RESTART.usesRestartScript(false));
        assertFalse(RestartMode.STOP.usesRestartScript(true));
    }

    @Test
    void scriptHasToExist(@TempDir Path server) throws IOException {
        Files.writeString(server.resolve("start.sh"), "java -jar paper.jar", StandardCharsets.UTF_8);
        assertTrue(RestartMode.scriptExists("./start.sh", server));
        assertTrue(RestartMode.scriptExists("start.sh --nogui", server));
        assertFalse(RestartMode.scriptExists("./fehlt.sh", server));
        assertFalse(RestartMode.scriptExists(" ", server));
        assertFalse(RestartMode.scriptExists(null, server));
    }

    @Test
    void readsTheScriptFromSpigotYml(@TempDir Path server) throws IOException {
        Path spigot = server.resolve("spigot.yml");
        assertNull(RestartMode.restartScript(spigot));
        Files.writeString(spigot, "settings:\n  restart-script: ./start.sh\n", StandardCharsets.UTF_8);
        assertEquals("./start.sh", RestartMode.restartScript(spigot));
        Files.writeString(spigot, "messages:\n  whitelist: x\n", StandardCharsets.UTF_8);
        assertNull(RestartMode.restartScript(spigot));
    }
}
