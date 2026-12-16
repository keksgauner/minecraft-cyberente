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
package de.datenente.cyberente.updater.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunningJarTest {

    @TempDir
    Path folder;

    @Test
    void onlyPaperclipJarsCount() throws IOException {
        Path paperclip = FillData.write(this.folder.resolve("server.jar"), FillData.paperclip("x"));
        Path other = FillData.write(this.folder.resolve("other.jar"), FillData.jar("org.example.Main", "x"));
        assertTrue(RunningJar.isLauncher(paperclip));
        assertFalse(RunningJar.isLauncher(other));
        assertFalse(RunningJar.isLauncher(this.folder.resolve("missing.jar")));

        ClassLoader loader = RunningJarTest.class.getClassLoader();
        assertEquals(Optional.of(paperclip.toAbsolutePath()), RunningJar.find(loader, paperclip.toString()));
        assertTrue(RunningJar.find(loader, other.toString()).isEmpty());
        // -cp with several entries: the jar is not known
        assertTrue(
                RunningJar.find(loader, paperclip + File.pathSeparator + other).isEmpty());
        assertTrue(RunningJar.find(loader, null).isEmpty());
    }

    @Test
    void onlyPaperAndFoliaAreSupported() {
        ServerPlatform folia = ServerPlatform.of("papermc:folia", "Folia", "26.3", OptionalInt.of(31))
                .orElseThrow();
        assertEquals("folia", folia.project());
        assertEquals("26.3-31", folia.backupVersion());
        ServerPlatform local = ServerPlatform.of("papermc:paper", "Paper", "26.3", OptionalInt.empty())
                .orElseThrow();
        assertEquals("?", local.buildText());
        assertEquals("26.3-unknown", local.backupVersion());
        assertTrue(ServerPlatform.of("canvasmc:canvas", "Canvas", "26.3", OptionalInt.of(1))
                .isEmpty());
    }
}
