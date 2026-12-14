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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeyserMcSourceTest {

    /** Geyser only says 2.12.2-SNAPSHOT, without the build. */
    static final Installed INSTALLED = Installed.plugin(
            "2.12.2-SNAPSHOT", Version.parseLoose("2.12.2-SNAPSHOT").orElseThrow());

    @TempDir
    Path folder;

    static String build(String sha256) {
        return """
                {"project_id": "geyser", "version": "2.12.2", "build": 1335, "downloads": {
                  "standalone": {"name": "Geyser-Standalone.jar", "sha256": "%s"},
                  "spigot": {"name": "Geyser-Spigot.jar", "sha256": "%s"}}}
                """.formatted("e".repeat(64), sha256);
    }

    @Test
    void otherJarIsAnUpdateWithSpigotFileAndSha256() throws IOException {
        FakeHttp http = new FakeHttp();
        Path jar = Files.writeString(this.folder.resolve("Geyser-Spigot.jar"), "old", StandardCharsets.UTF_8);
        GeyserMcSource source = new GeyserMcSource(http, "geyser", jar);
        http.put(source.latestUri(), build("a".repeat(64)));

        Candidate candidate = source.check(INSTALLED).compatible();

        assertEquals("2.12.2 (Build 1335)", candidate.versionText());
        assertTrue(candidate.hasStrongChecksums());
        Candidate.Artifact file = candidate.files().getFirst();
        assertEquals("Geyser-Spigot.jar", file.name());
        assertEquals(
                "a".repeat(64),
                file.checksum(HashAlgorithm.SHA256).orElseThrow().hex());
        assertEquals(
                URI.create(
                        "https://download.geysermc.org/v2/projects/geyser/versions/2.12.2/builds/1335/downloads/spigot"),
                file.download());
    }

    @Test
    void runningJarIsThisBuild() throws IOException {
        FakeHttp http = new FakeHttp();
        Path jar = Files.writeString(this.folder.resolve("Geyser-Spigot.jar"), "current", StandardCharsets.UTF_8);
        GeyserMcSource source = new GeyserMcSource(http, "geyser", jar);
        http.put(source.latestUri(), build(Checksums.hash(jar, HashAlgorithm.SHA256)));

        assertNull(source.check(INSTALLED).compatible());
    }

    @Test
    void brokenAnswerIsAnIoProblem() {
        FakeHttp http = new FakeHttp();
        GeyserMcSource source = new GeyserMcSource(http, "floodgate", null);
        http.put(source.latestUri(), "{\"error\": \"x\"}");

        assertThrows(IOException.class, () -> source.check(INSTALLED));
    }
}
