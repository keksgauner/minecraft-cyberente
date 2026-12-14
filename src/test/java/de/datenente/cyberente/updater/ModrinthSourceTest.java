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
import java.util.List;
import org.junit.jupiter.api.Test;

class ModrinthSourceTest {

    static final String SHA512 = "a".repeat(128);
    static final String SHA1 = "b".repeat(40);

    /** Shortened answer of the Modrinth API (newest first) with a beta, an odd entry and two releases. */
    static final String JSON = """
            [
              {
                "id": "beta0001", "version_number": "5.13.1-SNAPSHOT+1159", "version_type": "beta",
                "loaders": ["folia", "paper", "velocity"], "game_versions": ["26.2"],
                "files": [{"filename": "ViaVersion-5.13.1-SNAPSHOT.jar", "primary": true,
                  "url": "https://cdn.modrinth.com/data/x/versions/beta0001/ViaVersion-5.13.1-SNAPSHOT.jar",
                  "hashes": {"sha512": "%1$s", "sha1": "%2$s"}}]
              },
              { "id": "kaputt", "version_type": "release", "files": [] },
              {
                "id": "rel00002", "version_number": "5.13.0", "version_type": "release",
                "loaders": ["folia", "paper", "velocity"], "game_versions": ["26.1.2", "26.2"],
                "files": [
                  {"filename": "sources.jar", "primary": false, "url": "https://cdn.modrinth.com/s.jar", "hashes": {}},
                  {"filename": "ViaVersion-5.13.0.jar", "primary": true,
                   "url": "https://cdn.modrinth.com/data/x/versions/rel00002/ViaVersion-5.13.0.jar",
                   "hashes": {"sha512": "%1$s", "sha1": "%2$s"}}]
              },
              {
                "id": "rel00001", "version_number": "5.12.3", "version_type": "release",
                "loaders": ["paper"], "game_versions": ["26.1.2"],
                "files": [{"filename": "ViaVersion-5.12.3.jar",
                  "url": "https://cdn.modrinth.com/data/x/versions/rel00001/ViaVersion-5.12.3.jar",
                  "hashes": {"sha512": "kein hash"}}]
              }
            ]
            """.formatted(SHA512, SHA1);

    static ModrinthSource source(FakeHttp http, List<String> types) {
        return new ModrinthSource(http, "viaversion", List.of("paper"), types, "26.2");
    }

    @Test
    void parsesVersionsAndPrimaryFiles() {
        List<ModrinthParser.ModrinthVersion> versions = ModrinthParser.parse(JSON);
        assertEquals(
                List.of("5.13.1-SNAPSHOT+1159", "5.13.0", "5.12.3"),
                versions.stream().map(ModrinthParser.ModrinthVersion::number).toList());
        ModrinthParser.ModrinthVersion release = versions.get(1);
        assertEquals("release", release.type());
        assertEquals("ViaVersion-5.13.0.jar", release.file().name());
        assertEquals(
                SHA512,
                release.file().checksum(HashAlgorithm.SHA512).orElseThrow().hex());
        assertEquals(
                SHA1, release.file().checksum(HashAlgorithm.SHA1).orElseThrow().hex());
        // A broken hash counts as missing
        assertTrue(versions.get(2).file().checksums().isEmpty());
        assertThrows(RuntimeException.class, () -> ModrinthParser.parse("{\"error\": \"not_found\"}"));
    }

    @Test
    void asksForLoaderAndMinecraftVersion() {
        URI uri = source(new FakeHttp(), List.of("release")).versionsUri();
        assertEquals(
                "https://api.modrinth.com/v2/project/viaversion/version?loaders=%5B%22paper%22%5D"
                        + "&game_versions=%5B%2226.2%22%5D&include_changelog=false",
                uri.toString());
    }

    @Test
    void onlyReleasesForTheRunningMinecraftVersion() throws IOException {
        FakeHttp http = new FakeHttp();
        ModrinthSource source = source(http, List.of("release"));
        http.put(source.versionsUri(), JSON);
        Installed installed =
                Installed.plugin("5.12.3", Version.parseLoose("5.12.3").orElseThrow());
        UpdateCandidates candidates = source.check(installed);
        Candidate compatible = candidates.compatible();
        assertEquals("5.13.0", compatible.versionText());
        assertTrue(compatible.hasStrongChecksums());
        assertEquals(URI.create("https://modrinth.com/plugin/viaversion/version/rel00002"), compatible.page());
        assertNull(candidates.major());
    }

    @Test
    void betaOnlyWhenAllowed() throws IOException {
        FakeHttp http = new FakeHttp();
        ModrinthSource source = source(http, List.of("release", "beta"));
        http.put(source.versionsUri(), JSON);
        Installed installed =
                Installed.plugin("5.13.0", Version.parseLoose("5.13.0").orElseThrow());
        assertEquals(
                "5.13.1-SNAPSHOT+1159", source.check(installed).compatible().versionText());
    }

    @Test
    void rejectsOddProjectsAndLoaders() {
        FakeHttp http = new FakeHttp();
        assertThrows(
                IllegalArgumentException.class,
                () -> new ModrinthSource(http, "../x", List.of("paper"), List.of("release"), "26.2"));
        assertThrows(
                IllegalArgumentException.class,
                () -> new ModrinthSource(http, "x", List.of("Pa per"), List.of("release"), "26.2"));
    }
}
