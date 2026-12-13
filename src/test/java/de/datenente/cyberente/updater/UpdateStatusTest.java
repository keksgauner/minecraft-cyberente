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
import static de.datenente.cyberente.updater.Releases.stable;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class UpdateStatusTest {

    static final Version CURRENT = version("3.1.0");
    static final UpdateTarget TARGET =
            new UpdateTarget("CyberEnte", UpdateTargets.PLUGIN_REPOSITORY, JAR, CURRENT, Path.of("CyberEnte.jar"));
    static final Release COMPATIBLE = stable("v3.2.0");
    static final Release MAJOR = stable("v4.0.0");

    static Version version(String text) {
        return Version.parse(text).orElseThrow();
    }

    static List<String> keys(List<UpdateStatus.Line> lines) {
        return lines.stream().map(UpdateStatus.Line::key).toList();
    }

    @Test
    void upToDate() {
        UpdateStatus status = UpdateStatus.initial(TARGET);
        assertEquals(List.of(UpdateStatus.Line.of("updater.up-to-date", "CyberEnte", CURRENT)), status.report());
        assertTrue(status.notices().isEmpty());
    }

    @Test
    void availableAndMajor() {
        UpdateStatus status = new UpdateStatus(TARGET, new UpdateCandidates(COMPATIBLE, MAJOR), null, null);
        assertFalse(status.isDownloaded());
        List<UpdateStatus.Line> expected = List.of(
                UpdateStatus.Line.of("updater.available", "CyberEnte", version("3.2.0"), CURRENT),
                UpdateStatus.Line.of("updater.major", "CyberEnte", version("4.0.0"), MAJOR.pageUrl()));
        assertEquals(expected, status.report());
        assertEquals(expected, status.notices());
    }

    @Test
    void downloadedIsReady() {
        UpdateStatus status = new UpdateStatus(TARGET, new UpdateCandidates(COMPATIBLE, null), version("3.2.0"), null);
        assertTrue(status.isDownloaded());
        assertEquals(List.of("updater.ready"), keys(status.report()));
        assertEquals(List.of("updater.ready"), keys(status.notices()));
    }

    @Test
    void olderDownloadIsNotReady() {
        UpdateStatus status = new UpdateStatus(TARGET, new UpdateCandidates(COMPATIBLE, null), version("3.1.5"), null);
        assertFalse(status.isDownloaded());
        assertEquals(List.of("updater.available"), keys(status.notices()));
    }

    @Test
    void problemsOnlyInTheReport() {
        UpdateStatus mismatch = new UpdateStatus(
                TARGET, new UpdateCandidates(COMPATIBLE, null), null, UpdateStatus.Problem.CHECKSUM_MISMATCH);
        assertEquals(List.of("updater.available", "updater.checksum-mismatch"), keys(mismatch.report()));
        assertEquals(List.of("updater.available"), keys(mismatch.notices()));

        UpdateStatus failed = new UpdateStatus(TARGET, UpdateCandidates.NONE, null, UpdateStatus.Problem.CHECK_FAILED);
        assertEquals(List.of("updater.check-failed", "updater.up-to-date"), keys(failed.report()));
        assertTrue(failed.notices().isEmpty());
    }
}
