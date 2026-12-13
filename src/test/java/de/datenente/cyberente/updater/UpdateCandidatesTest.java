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
import static de.datenente.cyberente.updater.Releases.release;
import static de.datenente.cyberente.updater.Releases.stable;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class UpdateCandidatesTest {

    static final Version CURRENT = Version.parse("3.1.0").orElseThrow();

    static String tag(Release release) {
        return release == null ? null : release.tag();
    }

    @Test
    void newestStableOfTheSameMajor() {
        List<Release> releases =
                List.of(stable("v3.0.0"), stable("v3.1.1"), stable("v3.2.0"), stable("v3.1.5"), stable("v2.9.0"));
        UpdateCandidates candidates = UpdateCandidates.select(CURRENT, releases, JAR);
        assertEquals("v3.2.0", tag(candidates.compatible()));
        assertNull(candidates.major());
        assertEquals("3.2.0", candidates.compatibleVersion().orElseThrow().toString());
    }

    @Test
    void skipsDraftsPreReleasesAndOddTags() {
        List<Release> releases = List.of(
                stable("v3.1.1"),
                release("v3.5.0", true, false, JAR),
                release("v3.4.0", false, true, JAR),
                release("v3.3.0-SNAPSHOT", false, false, JAR),
                release("nightly", false, false, JAR));
        assertEquals(
                "v3.1.1", tag(UpdateCandidates.select(CURRENT, releases, JAR).compatible()));
    }

    @Test
    void higherMajorIsOnlyReported() {
        List<Release> releases =
                List.of(stable("v3.1.2"), stable("v4.0.0"), stable("v5.1.0"), release("v6.0.0-rc1", false, true, JAR));
        UpdateCandidates candidates = UpdateCandidates.select(CURRENT, releases, JAR);
        assertEquals("v3.1.2", tag(candidates.compatible()));
        assertEquals("v5.1.0", tag(candidates.major()));
    }

    @Test
    void onlyMajorUpdate() {
        UpdateCandidates candidates = UpdateCandidates.select(CURRENT, List.of(stable("v4.0.0")), JAR);
        assertNull(candidates.compatible());
        assertEquals("4.0.0", candidates.majorVersion().orElseThrow().toString());
    }

    @Test
    void compatibleNeedsTheJar() {
        List<Release> releases = List.of(stable("v3.1.1"), release("v3.2.0", false, false, "Anderes.jar"));
        assertEquals(
                "v3.1.1", tag(UpdateCandidates.select(CURRENT, releases, JAR).compatible()));
    }

    @Test
    void nothingNewer() {
        List<Release> releases = List.of(stable("v3.1.0"), stable("v3.0.9"), stable("v2.0.0"));
        assertEquals(UpdateCandidates.NONE, UpdateCandidates.select(CURRENT, releases, JAR));
        assertEquals(UpdateCandidates.NONE, UpdateCandidates.select(CURRENT, List.of(), JAR));
    }

    @Test
    void snapshotGetsItsRelease() {
        Version snapshot = Version.parse("3.1.0-SNAPSHOT").orElseThrow();
        UpdateCandidates candidates = UpdateCandidates.select(snapshot, List.of(stable("v3.1.0")), JAR);
        assertEquals("v3.1.0", tag(candidates.compatible()));
    }
}
