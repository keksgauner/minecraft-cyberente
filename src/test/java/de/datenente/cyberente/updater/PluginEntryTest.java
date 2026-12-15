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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PluginEntryTest {

    static PluginEntry modrinth(String project, List<String> loaders, List<String> types) {
        return PluginEntry.of("ViaVersion", "Modrinth", project, null, null, loaders, types, null, null, null);
    }

    @Test
    void modrinthWithDefaults() {
        PluginEntry entry = modrinth("viaversion", null, null);
        assertEquals(PluginEntry.SourceType.MODRINTH, entry.source());
        assertEquals(List.of("paper"), entry.loaders());
        // missing switches are on (User, 2026-12-15): pre-releases = every Modrinth version type
        assertEquals(PluginEntry.ALL_VERSION_TYPES, entry.versionTypes());
        assertTrue(entry.autoUpdate());
        assertTrue(entry.preReleases());
        assertTrue(entry.majorUpdates());
        PluginEntry stable = PluginEntry.of(
                "ViaVersion",
                "modrinth",
                "viaversion",
                null,
                null,
                null,
                null,
                false,
                false,
                null,
                null,
                null,
                PluginEntry.Access.NONE);
        assertEquals(List.of("release"), stable.versionTypes());
        assertFalse(stable.autoUpdate());
        assertInstanceOf(ModrinthSource.class, entry.createSource(new FakeHttp(), "26.2"));
    }

    @Test
    void githubAndNone() {
        PluginEntry github = PluginEntry.of(
                "Example", "github", null, "owner/example", "Example-*.jar", null, null, true, null, "Example.jar");
        assertTrue(github.autoUpdate());
        assertEquals("Example.jar", github.fileName());
        assertInstanceOf(GitHubSource.class, github.createSource(new FakeHttp(), "26.2"));
        PluginEntry none = PluginEntry.of(
                "floodgate", "none", null, null, null, null, null, null, "https://geysermc.org/download", null);
        UpdateSource source = none.createSource(new FakeHttp(), "26.2");
        assertFalse(source.automatic());
    }

    @Test
    void brokenEntriesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> modrinth(null, null, null));
        assertThrows(IllegalArgumentException.class, () -> modrinth("via version", null, null));
        assertThrows(IllegalArgumentException.class, () -> modrinth("viaversion", List.of("pa per"), null));
        assertThrows(IllegalArgumentException.class, () -> modrinth("viaversion", null, List.of("nightly")));
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of("X", "ftp", null, null, null, null, null, null, null, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of("X", "github", null, "owner/x", "../x.jar", null, null, null, null, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of("X", "none", null, null, null, null, null, null, "http://example.org", null));
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of(" ", "modrinth", "x", null, null, null, null, null, null, null));
        for (String fileName : List.of("../x.jar", "plugins/x.jar", "x.zip", ".jar", "x y.jar")) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> PluginEntry.of("X", "modrinth", "x", null, null, null, null, null, null, fileName));
        }
    }

    static PluginEntry url(String link, PluginEntry.Access access) {
        return PluginEntry.of("Example", "url", null, null, null, null, null, null, null, null, null, null, access);
    }

    @Test
    void urlSourceWithToken() {
        PluginEntry entry = url(
                "https://downloads.example.org/files/Example-1.2.jar",
                new PluginEntry.Access(
                        true, "site", "https://downloads.example.org/files/Example-1.2.jar", null, null, false));
        assertEquals(PluginEntry.SourceType.URL, entry.source());
        assertFalse(entry.link().requireChecksum());
        assertEquals("Example-1.2.jar", entry.downloadName(entry.link().url()));
        assertEquals("Example.jar", entry.downloadName(URI.create("https://example.org/download?id=5")));
        Credentials credentials = new Credentials(Map.of(
                "site",
                new Credentials.Token(
                        "site", Credentials.Service.URL, "abc", "downloads.example.org", "Authorization", "Bearer")));
        UrlSource source =
                assertInstanceOf(UrlSource.class, entry.createSource(new FakeHttp(), "26.2", credentials, null));
        assertEquals("Bearer abc", source.credential.value());
        // a missing token is reported when the targets are built
        assertThrows(IllegalArgumentException.class, () -> entry.createSource(new FakeHttp(), "26.2"));
    }

    @Test
    void brokenAccessIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> url(null, new PluginEntry.Access(null, null, null, null, null, null)));
        assertThrows(
                IllegalArgumentException.class,
                () -> url(null, new PluginEntry.Access(null, null, "http://example.org/x.jar", null, null, null)));
        assertThrows(
                IllegalArgumentException.class,
                () -> url(
                        null,
                        new PluginEntry.Access(null, null, "https://user:pw@example.org/x.jar", null, null, null)));
        assertThrows(
                IllegalArgumentException.class,
                () -> url(null, new PluginEntry.Access(null, null, "https://example.org/x.jar", null, "abc", null)));
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of(
                        "floodgate",
                        "none",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        "https://geysermc.org/download",
                        null,
                        new PluginEntry.Access(true, "github", null, null, null, null)));
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of(
                        "X",
                        "modrinth",
                        "x",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        new PluginEntry.Access(null, null, "https://example.org/x.jar", null, null, null)));
    }

    @Test
    void secretKeyWithoutUseSecretIsOff() {
        PluginEntry entry = PluginEntry.of(
                "Example",
                "github",
                null,
                "owner/example",
                "Example-*.jar",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                new PluginEntry.Access(false, "github-private", null, null, null, null));
        assertEquals(null, entry.secret());
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of(
                        "Example",
                        "github",
                        null,
                        "owner/example",
                        "Example-*.jar",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        new PluginEntry.Access(true, null, null, null, null, null)));
    }

    @Test
    void geysermcSource() {
        PluginEntry entry =
                PluginEntry.of("Geyser-Spigot", "geysermc", "geyser", null, null, null, null, null, null, null);
        assertInstanceOf(GeyserMcSource.class, entry.createSource(new FakeHttp(), "26.2"));
        assertThrows(
                IllegalArgumentException.class,
                () -> PluginEntry.of("Geyser-Spigot", "geysermc", null, null, null, null, null, null, null, null));
    }

    @Test
    void preReleasesTakeEveryModrinthVersionType() {
        PluginEntry entry = PluginEntry.of(
                "ViaVersion",
                "modrinth",
                "viaversion",
                null,
                null,
                null,
                List.of("release"),
                true,
                true,
                null,
                null,
                null,
                PluginEntry.Access.NONE);
        assertTrue(entry.autoUpdate());
        assertTrue(entry.preReleases());
        assertEquals(PluginEntry.ALL_VERSION_TYPES, entry.versionTypes());
        ModrinthSource source = assertInstanceOf(ModrinthSource.class, entry.createSource(new FakeHttp(), "26.2"));
        assertEquals(PluginEntry.ALL_VERSION_TYPES, source.versionTypes);
    }

    @Test
    void preReleasesReachTheGitHubSource() {
        PluginEntry entry = PluginEntry.of(
                "Example",
                "github",
                null,
                "owner/example",
                "Example-*.jar",
                null,
                null,
                null,
                true,
                null,
                null,
                null,
                PluginEntry.Access.NONE);
        GitHubSource source = assertInstanceOf(GitHubSource.class, entry.createSource(new FakeHttp(), "26.2"));
        assertTrue(source.preReleases);
        PluginEntry stableEntry = PluginEntry.of(
                "Example",
                "github",
                null,
                "owner/example",
                "Example-*.jar",
                null,
                null,
                null,
                false,
                null,
                null,
                null,
                PluginEntry.Access.NONE);
        GitHubSource stable = assertInstanceOf(GitHubSource.class, stableEntry.createSource(new FakeHttp(), "26.2"));
        assertFalse(stable.preReleases);
    }
}
