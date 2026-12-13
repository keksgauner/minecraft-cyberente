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

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class VersionTest {

    static Version version(String text) {
        return Version.parse(text).orElseThrow();
    }

    @Test
    void parsesTagsAndPluginVersions() {
        assertEquals(new Version(3, 1, 0, null), version("v3.1.0"));
        assertEquals(new Version(3, 1, 0, null), version("3.1.0"));
        assertEquals(new Version(3, 1, 0, null), version("V3.1"));
        assertEquals(new Version(3, 1, 0, "SNAPSHOT"), version("3.1.0-SNAPSHOT"));
        assertEquals(new Version(1, 0, 0, "rc.1"), version("v1.0.0-rc.1+build.7"));
        assertEquals(new Version(2, 0, 5, null), version(" 2.0.5 "));
    }

    @Test
    void rejectsOtherTexts() {
        for (String text : new String[] {"", "3", "latest", "v3.x.0", "3.1.0-", "3.1.0.1", "99999999999.0.0"}) {
            assertTrue(Version.parse(text).isEmpty(), text);
        }
        assertTrue(Version.parse(null).isEmpty());
    }

    @Test
    void suffixIsPreRelease() {
        assertTrue(version("v2.0.0-SNAPSHOT").isPreRelease());
        assertTrue(version("v1.0.0-rc1").isPreRelease());
        assertFalse(version("v3.0.0").isPreRelease());
    }

    @Test
    void ordersLikeSemVer() {
        List<String> ordered = List.of(
                "1.0.0-alpha",
                "1.0.0-alpha.1",
                "1.0.0-alpha.beta",
                "1.0.0-beta",
                "1.0.0-beta.2",
                "1.0.0-beta.11",
                "1.0.0-rc.1",
                "1.0.0",
                "1.0.1",
                "1.2.0",
                "1.10.0",
                "2.0.0-SNAPSHOT",
                "2.0.0");
        List<Version> versions = ordered.stream().map(VersionTest::version).toList();
        for (int i = 1; i < versions.size(); i++) {
            assertTrue(versions.get(i).isNewerThan(versions.get(i - 1)), ordered.get(i) + " > " + ordered.get(i - 1));
        }
        List<Version> shuffled = Stream.of("2.0.0", "1.0.0-alpha", "1.10.0", "1.0.0", "1.2.0")
                .map(VersionTest::version)
                .sorted()
                .toList();
        assertEquals(
                List.of("1.0.0-alpha", "1.0.0", "1.2.0", "1.10.0", "2.0.0"),
                shuffled.stream().map(Version::toString).toList());
    }

    @Test
    void equalVersions() {
        assertEquals(0, version("v3.1").compareTo(version("3.1.0")));
        assertFalse(version("3.1.0").isNewerThan(version("3.1.0")));
        assertTrue(version("3.9.9").sameMajor(version("3.0.0")));
        assertFalse(version("4.0.0").sameMajor(version("3.0.0")));
    }

    @Test
    void printsWithoutTagPrefix() {
        assertEquals("3.1.0", version("v3.1").toString());
        assertEquals("3.1.0-SNAPSHOT", version("v3.1.0-SNAPSHOT").toString());
    }
}
