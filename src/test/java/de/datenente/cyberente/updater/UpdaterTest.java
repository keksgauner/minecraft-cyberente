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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UpdaterTest {

    static final UpdateTarget TARGET = new Candidates.Target(new Candidates.Fixed(UpdateCandidates.NONE));

    @Test
    void firstCheckWaitsForTheRestOfTheInterval() {
        Instant now = Instant.parse("2026-12-14T12:00:00Z");
        Duration eightHours = Duration.ofMinutes(480);
        assertEquals(Duration.ZERO, Updater.firstCheckDelay(Optional.empty(), now, eightHours));
        assertEquals(
                Duration.ofHours(6),
                Updater.firstCheckDelay(Optional.of(now.minus(Duration.ofHours(2))), now, eightHours));
        assertEquals(Duration.ZERO, Updater.firstCheckDelay(Optional.of(now.minus(eightHours)), now, eightHours));
        // Clock set back: check now
        assertEquals(
                Duration.ZERO, Updater.firstCheckDelay(Optional.of(now.plus(Duration.ofHours(1))), now, eightHours));
        // Without a periodic check every start checks
        assertEquals(
                Duration.ZERO,
                Updater.firstCheckDelay(Optional.of(now.minus(Duration.ofMinutes(1))), now, Duration.ZERO));
    }

    @Test
    void scheduleNamesBothSwitches() {
        Duration eightHours = Duration.ofMinutes(480);
        assertEquals(MessageLine.of("updater.schedule.start-and-interval", "8 h"), Updater.schedule(true, eightHours));
        assertEquals(MessageLine.of("updater.schedule.start"), Updater.schedule(true, Duration.ZERO));
        assertEquals(MessageLine.of("updater.schedule.interval", "8 h"), Updater.schedule(false, eightHours));
        assertEquals(MessageLine.of("updater.schedule.off"), Updater.schedule(false, Duration.ZERO));
    }

    @Test
    void intervalText() {
        assertEquals("8 h", Updater.intervalText(Duration.ofMinutes(480)));
        assertEquals("90 min", Updater.intervalText(Duration.ofMinutes(90)));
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

    @Test
    void targetsAreNotInstalledAutomaticallyByDefault() {
        assertEquals(false, TARGET.autoUpdate());
        assertEquals("Test", TARGET.autoUpdateText());
    }
}
