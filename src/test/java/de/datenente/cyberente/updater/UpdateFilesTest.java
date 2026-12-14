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
package de.datenente.cyberente.updater;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class UpdateFilesTest {

    static final Path UPDATE = Path.of("server", "plugins", "update");
    static final Path BACKUP = Path.of("server", "plugins", "CyberEnte", "backup");

    @Test
    void targetHasTheNameOfTheRunningJar() {
        // The admin renamed the jar: Paper only swaps a file with the same name
        Path running = Path.of("server", "plugins", "CyberEnte-3.1.0.jar");
        assertEquals(UPDATE.resolve("CyberEnte-3.1.0.jar"), UpdateFiles.target(UPDATE, running));
    }

    @Test
    void temporaryFileLiesNextToTheTarget() {
        Path target = UPDATE.resolve("CyberEnte-paper.jar");
        assertEquals(UPDATE.resolve("CyberEnte-paper.jar.download"), UpdateFiles.temporary(target));
    }

    @Test
    void backupNameContainsTheVersion() {
        Path running = Path.of("server", "plugins", "CyberEnte-paper.jar");
        assertEquals(BACKUP.resolve("CyberEnte-paper-3.1.0.jar"), UpdateFiles.backup(BACKUP, running, "3.1.0"));
        assertEquals(
                BACKUP.resolve("CyberEnte-paper-3.1.0-SNAPSHOT.jar"),
                UpdateFiles.backup(BACKUP, running, "3.1.0-SNAPSHOT"));
        assertEquals(BACKUP.resolve("plugin-1.0_x"), UpdateFiles.backup(BACKUP, Path.of("plugin"), "1.0/x"));
        assertEquals(
                BACKUP.resolve("geyser_mappings-3.0.1.json"),
                UpdateFiles.backup(BACKUP, Path.of("geyser_mappings.json"), "3.0.1"));
    }
}
