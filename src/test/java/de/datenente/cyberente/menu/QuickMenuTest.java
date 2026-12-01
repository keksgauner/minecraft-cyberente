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
package de.datenente.cyberente.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.commands.SignCommand;
import de.datenente.cyberente.listeners.VehicleListener;
import de.datenente.cyberente.messages.Messages;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class QuickMenuTest {

    static final Logger LOGGER = Logger.getLogger(QuickMenuTest.class.getName());

    @Test
    void everyPermissionIsDeclared() throws IOException {
        String pluginYml = Files.readString(Path.of("src/main/resources/paper-plugin.yml"), StandardCharsets.UTF_8);
        List<String> permissions = new ArrayList<>();
        permissions.add(QuickMenu.PERMISSION);
        for (QuickMenu.Entry entry : QuickMenu.Entry.values()) permissions.add(entry.permission());
        for (QuickMenu.Stat stat : QuickMenu.STATS) permissions.add(stat.permission());
        for (String permission : permissions) {
            assertTrue(pluginYml.contains("  " + permission + ":"), () -> "Fehlt in paper-plugin.yml: " + permission);
        }
    }

    @Test
    void everyCarColorHasALabel() {
        Messages messages = Messages.bundled(LOGGER);
        for (String color : VehicleListener.COLOR_NAMES) {
            assertTrue(messages.keys().contains("menu.color." + color), () -> "Fehlt: menu.color." + color);
        }
    }

    @Test
    void longSignLinesAreCut() {
        String line = "x".repeat(SignCommand.MAX_LINE_LENGTH + 5);
        assertEquals(SignCommand.MAX_LINE_LENGTH, QuickMenu.fit(line).length());
        assertEquals("kurz", QuickMenu.fit("kurz"));
    }
}
