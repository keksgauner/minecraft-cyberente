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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UrlSourceTest {

    static final URI JAR = URI.create("https://downloads.example.org/Example.jar");
    static final URI SUMS = URI.create("https://downloads.example.org/Example.jar.sha256");
    static final Installed INSTALLED = Installed.plugin("1.0.0", Version.of(1, 0, 0));

    @TempDir
    Path folder;

    static byte[] jar(String descriptor, String content) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry(descriptor));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }

    String sha256(byte[] content) throws IOException {
        Path file = Files.write(this.folder.resolve("x.jar"), content);
        return Checksums.hash(file, HashAlgorithm.SHA256);
    }

    static UrlSource source(FakeHttp http, URI checksumUrl, Checksum checksum, boolean requireChecksum) {
        return new UrlSource(http, JAR, checksumUrl, checksum, requireChecksum, null, "Example.jar");
    }

    @Test
    void versionFromPaperPluginYml() throws IOException {
        FakeHttp http = new FakeHttp();
        byte[] content = jar("paper-plugin.yml", "name: Example\nversion: '1.2.0'\nmain: x.Y\n");
        http.put(JAR, content);
        http.put(SUMS, sha256(content) + "  Example.jar\n");

        Candidate candidate = source(http, SUMS, null, true).check(INSTALLED).compatible();

        assertEquals("1.2.0", candidate.versionText());
        assertTrue(candidate.hasStrongChecksums());
    }

    @Test
    void withoutChecksumOnlyAHint() throws IOException {
        FakeHttp http = new FakeHttp();
        http.put(JAR, jar("plugin.yml", "name: Example\nversion: 1.3.0\n"));

        Candidate candidate = source(http, null, null, true).check(INSTALLED).compatible();

        assertEquals("1.3.0", candidate.versionText());
        assertFalse(candidate.hasStrongChecksums());
    }

    @Test
    void optInWithoutChecksumPinsTheCheckedFile() throws IOException {
        FakeHttp http = new FakeHttp();
        byte[] content = jar("plugin.yml", "version: 1.3.0\n");
        http.put(JAR, content);

        Candidate candidate = source(http, null, null, false).check(INSTALLED).compatible();

        assertEquals(
                sha256(content),
                candidate
                        .files()
                        .getFirst()
                        .checksum(HashAlgorithm.SHA256)
                        .orElseThrow()
                        .hex());
    }

    @Test
    void wrongChecksumIsAnError() throws IOException {
        FakeHttp http = new FakeHttp();
        http.put(JAR, jar("plugin.yml", "version: 1.3.0\n"));
        UrlSource source = source(http, null, UrlSource.checksumOf("a".repeat(64)), true);

        assertThrows(IOException.class, () -> source.check(INSTALLED));
    }

    @Test
    void sameEtagIsNotDownloadedAgain() throws IOException {
        FakeHttp http = new FakeHttp();
        http.put(JAR, jar("plugin.yml", "version: 1.3.0\n"));
        http.validators.put(JAR, "\"v1\"");
        UrlSource source = source(http, null, null, true);

        source.check(INSTALLED);
        source.check(INSTALLED);
        assertEquals(1, http.requests.size());

        http.validators.put(JAR, "\"v2\"");
        source.check(INSTALLED);
        assertEquals(2, http.requests.size());
    }

    @Test
    void checksumFileWithOnlyTheHash() {
        String hex = "b".repeat(128);
        assertEquals(
                HashAlgorithm.SHA512,
                UrlSource.checksumIn(hex + "\n", "Example.jar").orElseThrow().algorithm());
        assertTrue(UrlSource.checksumIn("nothing here", "Example.jar").isEmpty());
    }
}
