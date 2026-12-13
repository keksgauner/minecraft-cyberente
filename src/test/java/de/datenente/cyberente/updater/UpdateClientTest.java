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

import static de.datenente.cyberente.updater.Releases.JAR;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdateClientTest {

    static final Logger LOGGER = Logger.getLogger(UpdateClientTest.class.getName());
    static final byte[] NEW_JAR = "neue Jar".getBytes(StandardCharsets.UTF_8);
    static final byte[] OLD_JAR = "alte Jar".getBytes(StandardCharsets.UTF_8);
    static final String TAG = "v3.2.0";

    /** Answers from a map instead of the network. */
    static final class FakeHttp implements UpdateHttp {
        final Map<URI, byte[]> answers = new HashMap<>();

        @Override
        public String text(URI uri, long maxBytes) throws IOException {
            return new String(body(uri), StandardCharsets.UTF_8);
        }

        @Override
        public void download(URI uri, Path target, long maxBytes) throws IOException {
            Files.write(target, body(uri));
        }

        byte[] body(URI uri) throws IOException {
            byte[] body = this.answers.get(uri);
            if (body == null) throw new IOException("HTTP 404 for " + uri);
            return body;
        }
    }

    @TempDir
    Path folder;

    FakeHttp http;
    AtomicBoolean stopped;
    UpdateClient client;
    UpdateTarget target;
    Path updateFolder;
    Path backupFolder;

    @BeforeEach
    void setUp() throws IOException {
        this.http = new FakeHttp();
        this.stopped = new AtomicBoolean();
        this.updateFolder = this.folder.resolve("update");
        this.backupFolder = this.folder.resolve("CyberEnte").resolve("backup");
        this.client = new UpdateClient(LOGGER, this.http, this.updateFolder, this.backupFolder, this.stopped::get);
        Path jar = this.folder.resolve("CyberEnte-paper.jar");
        Files.write(jar, OLD_JAR);
        this.target = new UpdateTarget(
                "CyberEnte",
                UpdateTargets.PLUGIN_REPOSITORY,
                JAR,
                Version.parse("3.1.0").orElseThrow(),
                jar);
        this.http.answers.put(Releases.asset(TAG, JAR), NEW_JAR);
    }

    void checksum(byte[] content) {
        String line = sha256(content) + "  " + JAR + "\n";
        this.http.answers.put(Releases.asset(TAG, Checksums.FILE_NAME), line.getBytes(StandardCharsets.UTF_8));
    }

    static String sha256(byte[] content) {
        return HexFormat.of().formatHex(Checksums.digest().digest(content));
    }

    Path installed() {
        return this.updateFolder.resolve("CyberEnte-paper.jar");
    }

    @Test
    void installsVerifiedJarAndKeepsABackup() throws IOException {
        checksum(NEW_JAR);
        assertEquals(UpdateClient.InstallResult.INSTALLED, this.client.install(this.target, Releases.stable(TAG)));
        assertArrayEquals(NEW_JAR, Files.readAllBytes(installed()));
        assertArrayEquals(OLD_JAR, Files.readAllBytes(this.backupFolder.resolve("CyberEnte-paper-3.1.0.jar")));
        assertEquals(List.of(installed()), files(this.updateFolder));
    }

    @Test
    void sameJarIsNotDownloadedTwice() throws IOException {
        checksum(NEW_JAR);
        this.client.install(this.target, Releases.stable(TAG));
        this.http.answers.remove(Releases.asset(TAG, JAR));
        assertEquals(
                UpdateClient.InstallResult.ALREADY_PRESENT, this.client.install(this.target, Releases.stable(TAG)));
    }

    @Test
    void wrongChecksumDiscardsTheDownload() throws IOException {
        checksum(OLD_JAR);
        assertEquals(
                UpdateClient.InstallResult.CHECKSUM_MISMATCH, this.client.install(this.target, Releases.stable(TAG)));
        assertEquals(List.of(), files(this.updateFolder));
        assertFalse(Files.exists(this.backupFolder));
    }

    @Test
    void withoutChecksumNothingIsDownloaded() throws IOException {
        Release withoutFile = Releases.release(TAG, false, false, JAR);
        assertEquals(UpdateClient.InstallResult.NO_CHECKSUM, this.client.install(this.target, withoutFile));
        this.http.answers.put(
                Releases.asset(TAG, Checksums.FILE_NAME),
                (sha256(NEW_JAR) + "  Anderes.jar\n").getBytes(StandardCharsets.UTF_8));
        assertEquals(UpdateClient.InstallResult.NO_CHECKSUM, this.client.install(this.target, Releases.stable(TAG)));
        assertFalse(Files.exists(installed()));
    }

    @Test
    void stoppedUpdaterMovesNothing() throws IOException {
        checksum(NEW_JAR);
        this.stopped.set(true);
        assertEquals(UpdateClient.InstallResult.STOPPED, this.client.install(this.target, Releases.stable(TAG)));
        assertEquals(List.of(), files(this.updateFolder));
    }

    @Test
    void failedDownloadLeavesNoFile() {
        checksum(NEW_JAR);
        this.http.answers.remove(Releases.asset(TAG, JAR));
        assertThrows(IOException.class, () -> this.client.install(this.target, Releases.stable(TAG)));
        assertFalse(Files.exists(installed()));
    }

    @Test
    void checkReadsTheReleaseList() throws IOException {
        String json = "[{\"tag_name\": \"v3.2.0\", \"html_url\": \"https://example.org/v3.2.0\", \"assets\": "
                + "[{\"name\": \"CyberEnte-paper.jar\", \"browser_download_url\": \"https://example.org/a.jar\"}]},"
                + "{\"tag_name\": \"v4.0.0\", \"html_url\": \"https://example.org/v4.0.0\", \"assets\": []}]";
        this.http.answers.put(this.target.releasesUri(), json.getBytes(StandardCharsets.UTF_8));
        UpdateCandidates candidates = this.client.check(this.target);
        assertEquals("v3.2.0", candidates.compatible().tag());
        assertEquals("v4.0.0", candidates.major().tag());

        this.http.answers.put(
                this.target.releasesUri(), "{\"message\": \"Not Found\"}".getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> this.client.check(this.target));
    }

    @Test
    void releasesUriPointsToTheApi() {
        assertEquals(
                URI.create("https://api.github.com/repos/keksgauner/minecraft-cyberente/releases?per_page=30"),
                this.target.releasesUri());
    }

    static List<Path> files(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) return List.of();
        try (var stream = Files.list(folder)) {
            return stream.sorted().toList();
        }
    }
}
