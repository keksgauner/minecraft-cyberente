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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackupsTest {

    static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
    static final Duration WEEK = Duration.ofDays(7);

    static Path copy(Path folder, String name, int daysAgo) throws IOException {
        Path file = Files.writeString(folder.resolve(name), name);
        Files.setLastModifiedTime(file, FileTime.from(NOW.minus(Duration.ofDays(daysAgo))));
        return file;
    }

    @Test
    void groupIsTheNameUpToTheVersion() {
        assertEquals("CyberEnte-paper.jar", Backups.group("CyberEnte-paper-3.4.0.jar"));
        assertEquals("CyberEnte-paper.jar", Backups.group("CyberEnte-paper.jar"));
        assertEquals("CyberEnte-Extended-paper.jar", Backups.group("CyberEnte-Extended-paper-3.1.0.jar"));
        assertEquals("Geyser-Spigot.jar", Backups.group("Geyser-Spigot-2.9.1__Build_1000_.jar"));
        assertEquals("CyberEnte-paper.jar", Backups.group("CyberEnte-paper-3.3.0-beta.1.jar"));
        // the name of the jar may contain a version itself: same group for original and copies
        assertEquals("BlueMap.jar", Backups.group("BlueMap-5.9-paper.jar"));
        assertEquals("BlueMap.jar", Backups.group("BlueMap-5.9-paper-5.10.jar"));
        assertEquals("BlueMap.jar", Backups.group("BlueMap-5.9-paper-unknown.jar"));
        assertEquals("Plan.jar", Backups.group("Plan-not-loaded.jar"));
        assertEquals(
                "CyberEnte-ResourcePack-Bedrock.mcpack", Backups.group("CyberEnte-ResourcePack-Bedrock-3.0.2.mcpack"));
        assertEquals("geyser_mappings.json", Backups.group("geyser_mappings-3.0.2.json"));
        assertEquals("README", Backups.group("README"));
    }

    @Test
    void oldCopiesAreDeletedButTheNewestStays(@TempDir Path folder) throws IOException {
        Path oldest = copy(folder, "ViaVersion-5.0.0.jar", 30);
        Path older = copy(folder, "ViaVersion-5.1.0.jar", 10);
        Path recent = copy(folder, "ViaVersion-5.2.0.jar", 3);
        // the only copy of a file stays, however old
        Path only = copy(folder, "Geyser-Spigot-2.9.0.jar", 100);
        // two old copies of a file: the newest of them stays
        Path packOld = copy(folder, "geyser_mappings-3.0.0.json", 40);
        Path packNewest = copy(folder, "geyser_mappings-3.0.1.json", 20);
        Backups backups = new Backups(Logger.getLogger("test"), folder);

        List<Path> deleted = backups.cleanUp(WEEK, NOW);

        assertEquals(3, deleted.size());
        assertFalse(Files.exists(oldest));
        assertFalse(Files.exists(older));
        assertFalse(Files.exists(packOld));
        assertTrue(Files.exists(recent));
        assertTrue(Files.exists(only));
        assertTrue(Files.exists(packNewest));
    }

    @Test
    void zeroKeepsEverythingAndAMissingFolderIsFine(@TempDir Path folder) throws IOException {
        Path old = copy(folder, "Plan-5.0.jar", 300);
        copy(folder, "Plan-5.1.jar", 200);
        Backups backups = new Backups(Logger.getLogger("test"), folder);
        assertTrue(backups.cleanUp(Duration.ZERO, NOW).isEmpty());
        assertTrue(Files.exists(old));
        Backups none = new Backups(Logger.getLogger("test"), folder.resolve("missing"));
        assertTrue(none.cleanUp(WEEK, NOW).isEmpty());
        assertEquals(Backups.Summary.NONE, none.summary(List.of("Plan.jar")));
    }

    @Test
    void summaryCountsTheCopiesOfTheGivenFiles(@TempDir Path folder) throws IOException {
        copy(folder, "CyberEnte-paper-3.3.0.jar", 5);
        copy(folder, "CyberEnte-paper-3.4.0.jar", 2);
        copy(folder, "CyberEnte-Extended-paper-3.0.0.jar", 1);
        Backups backups = new Backups(Logger.getLogger("test"), folder);

        Backups.Summary summary = backups.summary(List.of("CyberEnte-paper.jar"));

        assertEquals(2, summary.count());
        assertEquals("CyberEnte-paper-3.4.0.jar", summary.newest());
        assertEquals(NOW.minus(Duration.ofDays(2)), summary.newestTime());
        assertEquals(1, backups.summary(List.of("CyberEnte-Extended-paper.jar")).count());
        assertEquals(Backups.Summary.NONE, backups.summary(List.of()));
    }
}
