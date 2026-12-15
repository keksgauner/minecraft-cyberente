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

import static de.datenente.cyberente.updater.Candidates.loose;
import static de.datenente.cyberente.updater.Candidates.strict;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class UpdateCandidatesTest {

    static final Installed CURRENT = Installed.plugin("3.1.0", Version.of(3, 1, 0));

    static String text(Candidate candidate) {
        return candidate == null ? null : candidate.versionText();
    }

    @Test
    void newestOfTheSameMajorIsCompatible() {
        UpdateCandidates selected = UpdateCandidates.select(
                CURRENT, List.of(strict("3.0.0"), strict("3.2.0"), strict("3.1.1"), strict("4.0.0")));
        assertEquals("3.2.0", text(selected.compatible()));
        assertEquals("4.0.0", text(selected.major()));
        assertEquals("4.0.0", text(selected.newest()));
    }

    @Test
    void nothingNewer() {
        assertEquals(UpdateCandidates.NONE, UpdateCandidates.select(CURRENT, List.of()));
        UpdateCandidates selected = UpdateCandidates.select(CURRENT, List.of(strict("3.1.0"), strict("3.0.9")));
        assertNull(selected.compatible());
        assertNull(selected.major());
        assertEquals("3.1.0", text(selected.newest()));
    }

    @Test
    void snapshotGetsItsRelease() {
        Installed snapshot = Installed.plugin(
                "3.2.0-SNAPSHOT", Version.parse("3.2.0-SNAPSHOT").orElseThrow());
        assertEquals(
                "3.2.0",
                text(UpdateCandidates.select(snapshot, List.of(strict("3.2.0"))).compatible()));
    }

    @Test
    void unreadableInstalledVersionIsOnlyReported() {
        Installed unknown = Installed.plugin("git-abc", null);
        UpdateCandidates selected = UpdateCandidates.select(unknown, List.of(strict("3.2.0")));
        assertNull(selected.compatible());
        assertEquals("3.2.0", text(selected.newest()));
    }

    @Test
    void nothingInstalledButCompatibleMajor() {
        // The resource pack: nothing active yet, the major of the plugin decides
        Installed pack = new Installed(Installed.NOTHING, null, 3);
        UpdateCandidates selected =
                UpdateCandidates.select(pack, List.of(strict("3.0.1"), strict("3.0.2"), strict("4.0.0")));
        assertEquals("3.0.2", text(selected.compatible()));
        assertEquals("4.0.0", text(selected.major()));
    }

    @Test
    void looseVersionsOfOtherPlugins() {
        Installed plan = Installed.plugin(
                "5.9 build 3904", Version.parseLoose("5.9 build 3904").orElseThrow());
        UpdateCandidates selected =
                UpdateCandidates.select(plan, List.of(loose("5.9+build.3945"), loose("5.9+build.3904"), loose("x")));
        assertEquals("5.9+build.3945", text(selected.compatible()));
        Installed blueMap = Installed.plugin("5.31", Version.parseLoose("5.31").orElseThrow());
        assertNull(
                UpdateCandidates.select(blueMap, List.of(loose("5.31-paper"))).compatible());
    }

    @Test
    void replaceSwapsTheSameVersion() {
        Candidate plain = strict("3.2.0");
        Candidate verified = strict("3.2.0", Candidates.sha256());
        UpdateCandidates selected = new UpdateCandidates(plain, null, plain).replace(verified);
        assertEquals(verified, selected.compatible());
        assertEquals(verified, selected.newest());
    }

    @Test
    void majorUpdatesMakeTheNewMajorInstallable() {
        List<Candidate> offered = List.of(
                Candidates.strict("3.2.0", Candidates.sha256()),
                Candidates.strict("4.1.0", Candidates.sha256()),
                Candidates.strict("4.0.0", Candidates.sha256()));
        UpdateCandidates onlyReported =
                UpdateCandidates.select(Installed.plugin("3.1.0", Version.of(3, 1, 0), false), offered);
        assertEquals("3.2.0", onlyReported.compatible().versionText());
        assertEquals("4.1.0", onlyReported.major().versionText());

        UpdateCandidates installed =
                UpdateCandidates.select(Installed.plugin("3.1.0", Version.of(3, 1, 0), true), offered);
        assertEquals("4.1.0", installed.compatible().versionText());
        assertEquals(null, installed.major());
        // never an older major
        UpdateCandidates older = UpdateCandidates.select(Installed.plugin("5.0.0", Version.of(5, 0, 0), true), offered);
        assertEquals(null, older.compatible());
    }
}
