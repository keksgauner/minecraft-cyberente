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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginTargetTest {

    static final Logger LOGGER = Logger.getLogger(PluginTargetTest.class.getName());
    static final byte[] NEW_JAR = "neue Jar".getBytes(StandardCharsets.UTF_8);
    static final byte[] OLD_JAR = "alte Jar".getBytes(StandardCharsets.UTF_8);
    static final URI DOWNLOAD = URI.create("https://example.org/ViaVersion-5.2.0.jar");

    @TempDir
    Path folder;

    Path plugins;
    Path update;
    Path jar;
    FileInstaller installer;

    @BeforeEach
    void setUp() throws IOException {
        FakeHttp http = new FakeHttp();
        http.put(DOWNLOAD, NEW_JAR);
        this.installer = new FileInstaller(LOGGER, http, this.folder.resolve("backup"));
        this.plugins = Files.createDirectories(this.folder.resolve("plugins"));
        this.update = this.plugins.resolve("update");
        this.jar = this.plugins.resolve("ViaVersion-5.1.0.jar");
        Files.write(this.jar, OLD_JAR);
    }

    PluginTarget target(@Nullable String fileName) {
        return target(fileName, true);
    }

    PluginTarget target(@Nullable String fileName, boolean requireChecksum) {
        return new PluginTarget(
                "ViaVersion",
                Installed.plugin("5.1.0", Version.of(5, 1, 0)),
                new Candidates.Fixed(UpdateCandidates.NONE),
                false,
                fileName,
                this.jar,
                this.update,
                this.installer,
                requireChecksum);
    }

    static Candidate release() {
        String hex = HexFormat.of().formatHex(HashAlgorithm.SHA512.digest().digest(NEW_JAR));
        Candidate.Artifact jar = new Candidate.Artifact(
                "ViaVersion-5.2.0.jar", DOWNLOAD, List.of(new Checksum(HashAlgorithm.SHA512, hex)));
        return new Candidate("5.2.0", Version.of(5, 2, 0), DOWNLOAD, List.of(jar));
    }

    @Test
    void withoutFileNameTheJarGoesIntoTheUpdateFolder() throws IOException {
        InstallOutcome outcome = target(null).install(release());
        assertEquals(FileInstaller.Result.INSTALLED, outcome.result());
        assertArrayEquals(NEW_JAR, Files.readAllBytes(this.update.resolve("ViaVersion-5.1.0.jar")));
        assertArrayEquals(OLD_JAR, Files.readAllBytes(this.jar));
        // Same name as the running jar: nothing to rename
        assertFalse(target("ViaVersion-5.1.0.jar").renames());
    }

    @Test
    void fileNameReplacesTheRunningJar() throws IOException {
        InstallOutcome outcome = target("ViaVersion.jar").install(release());
        assertEquals(FileInstaller.Result.INSTALLED, outcome.result());
        assertTrue(outcome.restartNeeded());
        assertArrayEquals(NEW_JAR, Files.readAllBytes(this.plugins.resolve("ViaVersion.jar")));
        assertFalse(Files.exists(this.jar));
        assertFalse(Files.exists(this.update.resolve("ViaVersion-5.1.0.jar")));
        assertArrayEquals(
                OLD_JAR, Files.readAllBytes(this.folder.resolve("backup").resolve("ViaVersion-5.1.0-5.1.0.jar")));
        assertEquals(
                List.of(MessageLine.of("updater.install.renamed", "ViaVersion", Path.of("ViaVersion.jar"))),
                outcome.notes());
    }

    @Test
    void takenFileNameKeepsTheOldName() throws IOException {
        Files.writeString(this.plugins.resolve("ViaVersion.jar"), "anderes Plugin");
        InstallOutcome outcome = target("ViaVersion.jar").install(release());
        assertEquals(FileInstaller.Result.INSTALLED, outcome.result());
        assertArrayEquals(NEW_JAR, Files.readAllBytes(this.update.resolve("ViaVersion-5.1.0.jar")));
        assertEquals("anderes Plugin", Files.readString(this.plugins.resolve("ViaVersion.jar")));
        assertEquals(
                "updater.install.file-name-taken", outcome.notes().getFirst().key());
    }

    static Candidate withoutChecksum() {
        Candidate.Artifact jar = new Candidate.Artifact("ViaVersion-5.2.0.jar", DOWNLOAD, List.of());
        return new Candidate("5.2.0", Version.of(5, 2, 0), DOWNLOAD, List.of(jar));
    }

    @Test
    void withoutChecksumOnlyWhenNotRequired() throws IOException {
        assertFalse(target(null).verifiable(withoutChecksum()));
        assertEquals(
                FileInstaller.Result.NO_CHECKSUM,
                target(null).install(withoutChecksum()).result());
        assertFalse(Files.exists(this.update.resolve("ViaVersion-5.1.0.jar")));

        PluginTarget optIn = target(null, false);
        assertTrue(optIn.verifiable(withoutChecksum()));
        assertEquals(
                FileInstaller.Result.INSTALLED, optIn.install(withoutChecksum()).result());
        assertArrayEquals(NEW_JAR, Files.readAllBytes(this.update.resolve("ViaVersion-5.1.0.jar")));
        // a published checksum is still checked
        assertTrue(optIn.verifiable(release()));
    }
}
