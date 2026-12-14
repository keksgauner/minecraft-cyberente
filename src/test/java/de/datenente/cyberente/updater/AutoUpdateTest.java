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

import static de.datenente.cyberente.updater.Candidates.strict;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AutoUpdateTest {

    static final UpdateTarget TARGET = new Candidates.Target(new Candidates.Fixed(UpdateCandidates.NONE), true);

    @Test
    void keysAreNormalized() {
        AutoUpdate auto = AutoUpdate.of(Arrays.asList(" ResourcePack ", "", null, "ViaVersion"), Duration.ofHours(8));
        assertEquals(Set.of("resourcepack", "viaversion"), auto.targets());
        assertTrue(auto.includes("resourcepack"));
        assertTrue(auto.includes("ViaVersion"));
        assertFalse(auto.includes("cyberente"));
        assertTrue(auto.periodic());
    }

    @Test
    void allIncludesEveryTarget() {
        AutoUpdate auto = AutoUpdate.of(List.of("ALL"), Duration.ZERO);
        assertTrue(auto.includes(TARGET));
        assertTrue(auto.includes("cyberente"));
        assertFalse(auto.periodic());
        assertTrue(auto.unknown(List.of("cyberente")).isEmpty());
    }

    @Test
    void offInstallsNothingAndChecksOnlyOnStart() {
        assertFalse(AutoUpdate.OFF.includes(TARGET));
        assertFalse(AutoUpdate.OFF.periodic());
        assertFalse(new AutoUpdate(Set.of(), Duration.ofHours(-1)).periodic());
    }

    @Test
    void unknownKeysAreReported() {
        AutoUpdate auto = AutoUpdate.of(List.of("resourcepack", "viaversoin"), Duration.ZERO);
        assertEquals(Set.of("viaversoin"), auto.unknown(List.of("cyberente", "resourcepack")));
    }

    @Test
    void laterRunsReportOnlyChangedVersions() {
        Installed current = Installed.plugin("3.1.0", Version.of(3, 1, 0));
        UpdateCandidates offered = new UpdateCandidates(strict("3.2.0", Candidates.sha256()), null, null);
        UpdateStatus status = UpdateStatus.initial(TARGET, current).checked(current, offered);
        List<UpdateStatus> results = List.of(status);
        assertEquals(results, Updater.changedSince(results, Map.of()));
        assertEquals(results, Updater.changedSince(results, Map.of(TARGET.key(), "3.1.5")));
        assertTrue(Updater.changedSince(results, Map.of(TARGET.key(), status.available()))
                .isEmpty());
    }
}
