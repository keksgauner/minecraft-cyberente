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
import org.junit.jupiter.api.Test;

class VersionTest {

    static Version strict(String text) {
        return Version.parse(text).orElseThrow();
    }

    static Version loose(String text) {
        return Version.parseLoose(text).orElseThrow();
    }

    @Test
    void parsesTagsAndPluginVersions() {
        assertEquals(Version.of(3, 1, 0), strict("v3.1.0"));
        assertEquals(Version.of(3, 1, 0), strict("3.1"));
        assertEquals(new Version(List.of(3, 2, 0), "SNAPSHOT"), strict("3.2.0-SNAPSHOT"));
        assertEquals(Version.of(3, 1, 0), strict("3.1.0+build.7"));
        assertEquals("3.2.0-rc.1", strict("v3.2.0-rc.1").toString());
    }

    @Test
    void strictRejectsOtherTexts() {
        for (String text : List.of("", "3", "x3.1.0", "3.1.0 build 5", "3.1.0-", "99999999999.1.0")) {
            assertTrue(Version.parse(text).isEmpty(), text);
        }
        assertTrue(Version.parse(null).isEmpty());
    }

    @Test
    void suffixIsPreReleaseAndOlder() {
        assertTrue(strict("3.2.0-SNAPSHOT").isPreRelease());
        assertTrue(strict("3.2.0").isNewerThan(strict("3.2.0-SNAPSHOT")));
        assertTrue(strict("3.2.0-rc.2").isNewerThan(strict("3.2.0-rc.1")));
        assertTrue(strict("3.2.0-rc.10").isNewerThan(strict("3.2.0-rc.9")));
        assertTrue(strict("3.2.0-beta").isNewerThan(strict("3.2.0-alpha")));
        assertTrue(strict("3.1.10").isNewerThan(strict("3.1.9")));
    }

    @Test
    void looseReadsVersionsOfOtherPlugins() {
        assertEquals(Version.of(2026, 1, 5, 0), loose("2026.1.5.0"));
        assertEquals(Version.of(5, 31), loose("5.31-paper"));
        assertEquals(Version.of(5, 9, 3904), loose("5.9 build 3904"));
        assertEquals(Version.of(5, 9, 3904), loose("5.9+build.3904"));
        assertEquals(Version.of(2, 2, 5), loose("2.2.5-SNAPSHOT (b141-81b65cc)"));
        assertEquals(Version.of(5, 13, 1), loose("v5.13.1"));
        assertFalse(loose("5.31-paper").isPreRelease());
    }

    @Test
    void looseNeedsMajorAndMinor() {
        for (String text : List.of("", "git-abc", "1234", "b1333", "dev")) {
            assertTrue(Version.parseLoose(text).isEmpty(), text);
        }
        assertTrue(Version.parseLoose(null).isEmpty());
    }

    @Test
    void missingNumbersCountAsZero() {
        assertTrue(loose("2026.1.5").sameAs(loose("2026.1.5.0")));
        assertTrue(loose("5.31-paper").sameAs(loose("5.31")));
        assertTrue(loose("2026.1.5.1").isNewerThan(loose("2026.1.5")));
        assertTrue(loose("5.9+build.3945").isNewerThan(loose("5.9 build 3904")));
        assertTrue(loose("5.10 build 1").isNewerThan(loose("5.9 build 3904")));
        assertEquals(2026, loose("2026.1.5").major());
    }
}
