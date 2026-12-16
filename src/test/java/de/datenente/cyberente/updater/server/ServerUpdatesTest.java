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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.updater.FakeHttp;
import de.datenente.cyberente.updater.FileInstaller;
import de.datenente.cyberente.updater.PreReleases;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerUpdatesTest {

    static final Logger LOGGER = Logger.getLogger(ServerUpdatesTest.class.getName());
    static final String API = "https://fill.papermc.io/v3/projects/paper";
    static final ServerPlatform PAPER = new ServerPlatform("paper", "Paper", "26.3", 270);

    @TempDir
    Path folder;

    FakeHttp http;
    Path jar;
    Path backups;
    byte[] oldJar;
    byte[] patchJar;
    byte[] nextJar;
    PreReleases preReleases = PreReleases.NONE;
    Optional<Path> runningJar;

    @BeforeEach
    void setUp() throws IOException {
        this.http = new FakeHttp();
        this.oldJar = FillData.paperclip("Paper 26.3 Build 270");
        this.patchJar = FillData.paperclip("Paper 26.3 Build 277");
        this.nextJar = FillData.paperclip("Paper 26.4 Build 71");
        this.jar = FillData.write(this.folder.resolve("server.jar"), this.oldJar);
        this.backups = this.folder.resolve("plugins/CyberEnte/backup");
        this.runningJar = Optional.of(this.jar);
        this.http.put(URI.create(API), FillData.project("paper"));
        String oldSha = FillData.sha256(this.oldJar);
        String patchSha = FillData.sha256(this.patchJar);
        String nextSha = FillData.sha256(this.nextJar);
        this.http.put(
                URI.create(API + "/versions/26.3/builds"),
                FillData.builds(
                        FillData.build("paper", "26.3", 270, "STABLE", oldSha),
                        FillData.build("paper", "26.3", 277, "STABLE", patchSha),
                        FillData.build("paper", "26.3", 278, "ALPHA", "c".repeat(64))));
        this.http.put(
                URI.create(API + "/versions/26.4/builds"),
                FillData.builds(FillData.build("paper", "26.4", 71, "ALPHA", nextSha)));
        this.http.put(URI.create(API + "/versions/26.4-rc-1/builds"), FillData.builds());
        download("26.3", 277, patchSha, this.patchJar);
        download("26.4", 71, nextSha, this.nextJar);
    }

    void download(String version, int id, String sha, byte[] content) {
        this.http.put(
                URI.create("https://fill-data.papermc.io/v1/objects/" + sha + "/paper-" + version + "-" + id + ".jar"),
                content);
    }

    ServerUpdates updates(ServerPlatform platform) {
        FileInstaller installer = new FileInstaller(LOGGER, this.http, this.backups);
        return new ServerUpdates(
                LOGGER,
                platform,
                new FillApi(this.http, "paper"),
                new ServerInstaller(LOGGER, installer),
                new CriticalWork(),
                () -> new ServerUpdates.Settings(this.preReleases),
                () -> this.runningJar);
    }

    @Test
    void checkFindsThePatchAndNewerVersions() throws IOException {
        ServerUpdates updates = updates(PAPER);
        ServerCheck check = updates.check();
        assertTrue(check.patchAvailable());
        assertEquals(277, check.newestSame().id());
        assertEquals(ServerChannel.STABLE, check.runningChannel());
        assertEquals(this.jar, check.jar());
        // 26.4 has only alpha builds, the release candidate is not listed without alpha
        assertEquals(List.of(new ServerCheck.Offer("26.4", null)), check.newer());
        assertEquals(List.of("26.3"), updates.versions());
        assertTrue(updates.lastCheck().isPresent());

        this.preReleases = PreReleases.of(PreReleases.Kind.ALPHA);
        ServerCheck experimental = updates.check();
        assertEquals(278, experimental.newestSame().id());
        assertEquals(
                List.of("26.4", "26.4-rc-1"),
                experimental.newer().stream().map(ServerCheck.Offer::version).toList());
        assertEquals(71, experimental.newer().getFirst().build().id());
        assertNull(experimental.newer().get(1).build());
        assertEquals(List.of("26.3", "26.4"), updates.versions());
    }

    @Test
    void patchReplacesTheRunningJarUnderItsName() throws IOException {
        ServerUpdates updates = updates(PAPER);
        ServerInstall result = updates.install(null, false);
        assertEquals(ServerInstall.Kind.INSTALLED, result.kind());
        assertEquals(277, result.build().id());
        assertArrayEquals(this.patchJar, Files.readAllBytes(this.jar));
        assertArrayEquals(this.oldJar, Files.readAllBytes(this.backups.resolve("paper-26.3-270.jar")));
        assertFalse(Files.exists(ServerInstaller.staged(this.jar)));
        assertEquals(Optional.of("Paper 26.3 Build 277"), updates.pending());

        // The jar on disk is that build already
        assertEquals(
                ServerInstall.Kind.UP_TO_DATE, updates.install("26.3", false).kind());
    }

    @Test
    void noPatchWhenTheNewestBuildRuns() throws IOException {
        ServerUpdates updates = updates(new ServerPlatform("paper", "Paper", "26.3", 277));
        assertFalse(updates.check().patchAvailable());
        assertEquals(ServerInstall.Kind.UP_TO_DATE, updates.install(null, false).kind());
        assertArrayEquals(this.oldJar, Files.readAllBytes(this.jar));
    }

    @Test
    void anotherVersionNeedsConfirmation() throws IOException {
        this.preReleases = PreReleases.of(PreReleases.Kind.ALPHA);
        ServerUpdates updates = updates(PAPER);
        ServerInstall asked = updates.install("26.4", false);
        assertEquals(ServerInstall.Kind.CONFIRM, asked.kind());
        assertEquals(71, asked.build().id());
        assertArrayEquals(this.oldJar, Files.readAllBytes(this.jar));

        assertEquals(ServerInstall.Kind.INSTALLED, updates.install("26.4", true).kind());
        assertArrayEquals(this.nextJar, Files.readAllBytes(this.jar));
        assertEquals(Optional.of("Paper 26.4 Build 71"), updates.pending());
    }

    @Test
    void unsuitableVersionsAreRefused() throws IOException {
        ServerUpdates updates = updates(PAPER);
        // only alpha builds, stable channel
        assertEquals(ServerInstall.Kind.NO_BUILD, updates.install("26.4", true).kind());
        assertEquals(ServerInstall.Kind.OLDER, updates.install("26.2", true).kind());
        ServerInstall unknown = updates.install("27.1", true);
        assertEquals(ServerInstall.Kind.UNKNOWN_VERSION, unknown.kind());
        assertEquals("26.4", unknown.versions());
        assertEquals(
                ServerInstall.Kind.UNKNOWN_VERSION,
                updates.install("../26.4", true).kind());
        assertArrayEquals(this.oldJar, Files.readAllBytes(this.jar));
        assertTrue(updates.pending().isEmpty());
    }

    @Test
    void withoutRunningJarOnlyAHint() throws IOException {
        this.runningJar = Optional.empty();
        ServerUpdates updates = updates(PAPER);
        ServerInstall result = updates.install(null, false);
        assertEquals(ServerInstall.Kind.NO_JAR, result.kind());
        assertEquals(277, result.build().id());
    }

    @Test
    void wrongChecksumKeepsTheRunningJar() throws IOException {
        download("26.3", 277, FillData.sha256(this.patchJar), FillData.paperclip("manipuliert"));
        ServerUpdates updates = updates(PAPER);
        assertEquals(
                ServerInstall.Kind.CHECKSUM_MISMATCH,
                updates.install(null, false).kind());
        assertArrayEquals(this.oldJar, Files.readAllBytes(this.jar));
        assertFalse(Files.exists(ServerInstaller.staged(this.jar)));
        assertTrue(updates.pending().isEmpty());
    }

    @Test
    void unsupportedServerIsNotChecked() {
        ServerUpdates updates = updates(null);
        assertThrows(IllegalStateException.class, updates::check);
        assertTrue(updates.versions().isEmpty());
    }

    @Test
    void newerVersionsAreLimited() {
        List<String> versions = List.of("9", "8", "7", "6-rc-1", "6", "5", "4", "3");
        assertEquals(
                List.of("8", "7", "6", "5", "4"),
                ServerUpdates.newerVersions(versions, "3", ServerChannel.allowed(PreReleases.NONE)));
        assertTrue(ServerUpdates.newerVersions(versions, "1", ServerChannel.allowed(PreReleases.NONE))
                .isEmpty());
    }
}
