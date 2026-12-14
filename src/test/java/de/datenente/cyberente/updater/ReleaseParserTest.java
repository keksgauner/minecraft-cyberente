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

import com.google.gson.JsonParseException;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReleaseParserTest {

    /** Shortened answer of the GitHub API, with one broken entry and an asset without URL. */
    static final String JSON = """
            [
              {
                "tag_name": "v3.1.0",
                "html_url": "https://github.com/keksgauner/minecraft-cyberente/releases/tag/v3.1.0",
                "draft": false,
                "prerelease": false,
                "body": "### Pruefsummen",
                "assets": [
                  {
                    "name": "CyberEnte-paper.jar",
                    "size": 365322,
                    "browser_download_url": "https://github.com/keksgauner/minecraft-cyberente/releases/download/v3.1.0/CyberEnte-paper.jar"
                  },
                  {
                    "name": "SHA256SUMS.txt",
                    "size": 87,
                    "browser_download_url": "https://github.com/keksgauner/minecraft-cyberente/releases/download/v3.1.0/SHA256SUMS.txt"
                  },
                  { "name": "kaputt.jar" }
                ]
              },
              {
                "tag_name": "v3.2.0-SNAPSHOT",
                "html_url": "https://github.com/keksgauner/minecraft-cyberente/releases/tag/v3.2.0-SNAPSHOT",
                "draft": false,
                "prerelease": true,
                "assets": []
              },
              { "html_url": "https://github.com/keksgauner/minecraft-cyberente/releases/tag/ohne-tag" },
              "kein Objekt",
              {
                "tag_name": "v4.0.0",
                "html_url": "https://github.com/keksgauner/minecraft-cyberente/releases/tag/v4.0.0",
                "draft": true
              }
            ]
            """;

    @Test
    void readsReleasesAndAssets() {
        List<Release> releases = ReleaseParser.parse(JSON);
        assertEquals(
                List.of("v3.1.0", "v3.2.0-SNAPSHOT", "v4.0.0"),
                releases.stream().map(Release::tag).toList());

        Release first = releases.getFirst();
        assertFalse(first.draft());
        assertFalse(first.prerelease());
        assertEquals(
                List.of("CyberEnte-paper.jar", "SHA256SUMS.txt"),
                first.assets().stream().map(Release.Asset::name).toList());
        Release.Asset jar = first.asset("CyberEnte-paper.jar").orElseThrow();
        assertEquals(365322L, jar.size());
        assertEquals(
                URI.create("https://github.com/keksgauner/minecraft-cyberente/releases/download/v3.1.0/"
                        + "CyberEnte-paper.jar"),
                jar.downloadUrl());
        assertTrue(first.isStable());

        assertTrue(releases.get(1).prerelease());
        assertFalse(releases.get(1).isStable());
        assertTrue(releases.get(2).draft());
        assertFalse(releases.get(2).isStable());
    }

    @Test
    void suffixTagIsNotStableEvenWithoutFlag() {
        // Older releases (before the workflow set the flag) are not marked as pre-release
        assertFalse(release("v2.0.0-SNAPSHOT").isStable());
        assertFalse(release("latest").isStable());
        assertTrue(release("v2.0.0").isStable());
    }

    static Release release(String tag) {
        return new Release(tag, false, false, URI.create("https://example.org/" + tag), "", List.of());
    }

    @Test
    void errorAnswerIsRejected() {
        String rateLimit = "{\"message\": \"API rate limit exceeded\"}";
        assertThrows(JsonParseException.class, () -> ReleaseParser.parse(rateLimit));
        assertTrue(ReleaseParser.parse("[]").isEmpty());
    }
}
