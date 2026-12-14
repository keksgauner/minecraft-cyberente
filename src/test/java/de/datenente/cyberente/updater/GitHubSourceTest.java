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
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;

class GitHubSourceTest {

    static final String BASE = "https://github.com/keksgauner/minecraft-cyberente/releases";
    static final String SHA256 = "c".repeat(64);
    static final String SHA1 = "d".repeat(40);

    static String release(String tag, boolean prerelease, boolean sums) {
        String assets = "{\"name\": \"CyberEnte-paper.jar\", \"browser_download_url\": \"" + BASE + "/download/" + tag
                + "/CyberEnte-paper.jar\"}";
        if (sums) {
            assets += ", {\"name\": \"SHA256SUMS.txt\", \"browser_download_url\": \"" + BASE + "/download/" + tag
                    + "/SHA256SUMS.txt\"}";
        }
        return "{\"tag_name\": \"" + tag + "\", \"html_url\": \"" + BASE + "/tag/" + tag + "\", \"prerelease\": "
                + prerelease + ", \"body\": \"| `CyberEnte-paper.jar` | `" + SHA1 + "` |\", \"assets\": [" + assets
                + "]}";
    }

    static GitHubSource source(FakeHttp http) {
        return new GitHubSource(http, UpdateTargets.PLUGIN_REPOSITORY, List.of(UpdateTargets.PLUGIN_ASSET));
    }

    @Test
    void compatibleGetsSha256FromTheChecksumFile() throws IOException {
        FakeHttp http = new FakeHttp();
        GitHubSource source = source(http);
        http.put(
                source.releasesUri(),
                "[" + release("v4.0.0", false, true) + ", " + release("v3.3.0-SNAPSHOT", true, true) + ", "
                        + release("v3.2.0", false, true) + ", " + release("v3.1.0", false, false) + "]");
        http.put(URI.create(BASE + "/download/v3.2.0/SHA256SUMS.txt"), SHA256 + "  CyberEnte-paper.jar\n");
        UpdateCandidates candidates = source.check(Installed.plugin("3.1.0", Version.of(3, 1, 0)));

        Candidate compatible = candidates.compatible();
        assertEquals("3.2.0", compatible.versionText());
        Candidate.Artifact jar = compatible.files().getFirst();
        assertEquals(SHA256, jar.checksum(HashAlgorithm.SHA256).orElseThrow().hex());
        assertEquals(SHA1, jar.checksum(HashAlgorithm.SHA1).orElseThrow().hex());
        assertEquals("4.0.0", candidates.major().versionText());
        // The checksum file of the major version is not needed
        assertFalse(http.requests.contains(URI.create(BASE + "/download/v4.0.0/SHA256SUMS.txt")));
    }

    @Test
    void withoutChecksumFileOnlySha1() throws IOException {
        FakeHttp http = new FakeHttp();
        GitHubSource source = source(http);
        http.put(source.releasesUri(), "[" + release("v3.2.0", false, false) + "]");
        Candidate compatible =
                source.check(Installed.plugin("3.1.0", Version.of(3, 1, 0))).compatible();
        assertFalse(compatible.hasStrongChecksums());
        assertTrue(compatible.files().getFirst().checksum(HashAlgorithm.SHA1).isPresent());
    }

    @Test
    void errorAnswerIsAnIoProblem() {
        FakeHttp http = new FakeHttp();
        GitHubSource source = source(http);
        http.put(source.releasesUri(), "{\"message\": \"API rate limit exceeded\"}");
        org.junit.jupiter.api.Assertions.assertThrows(
                IOException.class, () -> source.check(Installed.plugin("3.1.0", Version.of(3, 1, 0))));
    }
}
