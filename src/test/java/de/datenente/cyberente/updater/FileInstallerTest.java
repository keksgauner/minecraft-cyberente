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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileInstallerTest {

    static final Logger LOGGER = Logger.getLogger(FileInstallerTest.class.getName());
    static final byte[] NEW_JAR = "neue Jar".getBytes(StandardCharsets.UTF_8);
    static final byte[] OLD_JAR = "alte Jar".getBytes(StandardCharsets.UTF_8);
    static final URI DOWNLOAD = URI.create("https://example.org/CyberEnte-paper.jar");

    @TempDir
    Path folder;

    FakeHttp http;
    FileInstaller installer;
    Path jar;
    Path destination;
    Path backups;

    @BeforeEach
    void setUp() throws IOException {
        this.http = new FakeHttp();
        this.backups = this.folder.resolve("CyberEnte").resolve("backup");
        this.installer = new FileInstaller(LOGGER, this.http, this.backups);
        this.jar = this.folder.resolve("CyberEnte-paper.jar");
        Files.write(this.jar, OLD_JAR);
        this.destination = this.folder.resolve("update").resolve("CyberEnte-paper.jar");
        this.http.put(DOWNLOAD, NEW_JAR);
    }

    static Candidate.Artifact artifact(byte[] content, HashAlgorithm algorithm) {
        String hex = HexFormat.of().formatHex(algorithm.digest().digest(content));
        return new Candidate.Artifact("CyberEnte-paper.jar", DOWNLOAD, List.of(new Checksum(algorithm, hex)));
    }

    FileInstaller.Result install(Candidate.Artifact artifact) throws IOException {
        return this.installer.install(artifact, this.destination, this.jar, "3.1.0", Long.MAX_VALUE);
    }

    @Test
    void verifiedDownloadIsMovedAndTheOldJarBackedUp() throws IOException {
        assertEquals(FileInstaller.Result.INSTALLED, install(artifact(NEW_JAR, HashAlgorithm.SHA512)));
        assertArrayEquals(NEW_JAR, Files.readAllBytes(this.destination));
        assertArrayEquals(OLD_JAR, Files.readAllBytes(this.backups.resolve("CyberEnte-paper-3.1.0.jar")));
        assertFalse(Files.exists(UpdateFiles.temporary(this.destination)));
        assertEquals(FileInstaller.Result.ALREADY_PRESENT, install(artifact(NEW_JAR, HashAlgorithm.SHA512)));
    }

    @Test
    void mismatchIsDiscarded() throws IOException {
        assertEquals(FileInstaller.Result.CHECKSUM_MISMATCH, install(artifact(OLD_JAR, HashAlgorithm.SHA256)));
        assertFalse(Files.exists(this.destination));
        assertFalse(Files.exists(UpdateFiles.temporary(this.destination)));
        assertFalse(Files.exists(this.backups));
    }

    @Test
    void withoutChecksumNothingIsDownloaded() throws IOException {
        Candidate.Artifact bare = new Candidate.Artifact("CyberEnte-paper.jar", DOWNLOAD, List.of());
        assertEquals(FileInstaller.Result.NO_CHECKSUM, install(bare));
        assertTrue(this.http.requests.isEmpty());
    }

    @Test
    void stoppedMovesNothing() throws IOException {
        this.installer.stop();
        assertEquals(FileInstaller.Result.STOPPED, install(artifact(NEW_JAR, HashAlgorithm.SHA256)));
        assertFalse(Files.exists(this.destination));
    }

    @Test
    void verifyOnlyComparesHashes() throws IOException {
        assertEquals(
                FileInstaller.Result.INSTALLED, this.installer.verify(artifact(NEW_JAR, HashAlgorithm.SHA1), 1024));
        assertEquals(
                FileInstaller.Result.CHECKSUM_MISMATCH,
                this.installer.verify(artifact(OLD_JAR, HashAlgorithm.SHA1), 1024));
        assertFalse(Files.exists(this.destination));
    }
}
