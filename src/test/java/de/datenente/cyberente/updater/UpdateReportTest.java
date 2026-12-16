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

import de.datenente.cyberente.restart.AutoRestartSettings;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class UpdateReportTest {

    static final Installed CURRENT = Installed.plugin("3.1.0", Version.of(3, 1, 0));
    static final Duration EIGHT_HOURS = Duration.ofMinutes(480);

    static UpdateStatus status(UpdateCandidates offered) {
        UpdateTarget target = new Candidates.Target(new Candidates.Fixed(offered));
        return UpdateStatus.initial(target, CURRENT).checked(CURRENT, offered);
    }

    static UpdateStatus installable() {
        return status(new UpdateCandidates(strict("3.2.0", Candidates.sha256()), null, null));
    }

    static List<String> keys(List<MessageLine> lines) {
        return lines.stream().map(MessageLine::key).toList();
    }

    @Test
    void scheduleNamesBothSwitches() {
        assertEquals(
                MessageLine.of("updater.schedule.start-and-interval", "8 h"), UpdateReport.schedule(true, EIGHT_HOURS));
        assertEquals(MessageLine.of("updater.schedule.start"), UpdateReport.schedule(true, Duration.ZERO));
        assertEquals(MessageLine.of("updater.schedule.interval", "8 h"), UpdateReport.schedule(false, EIGHT_HOURS));
        assertEquals(MessageLine.of("updater.schedule.off"), UpdateReport.schedule(false, Duration.ZERO));
    }

    @Test
    void intervalText() {
        assertEquals("8 h", UpdateReport.intervalText(EIGHT_HOURS));
        assertEquals("90 min", UpdateReport.intervalText(Duration.ofMinutes(90)));
    }

    @Test
    void overviewWithAnUpdateShowsTheInstallHint() {
        List<MessageLine> lines = UpdateReport.overview(
                List.of(installable()),
                List.of("Test"),
                true,
                EIGHT_HOURS,
                List.of("test"),
                UpdateReport.autoRestart(AutoRestartSettings.OFF));
        assertEquals(
                List.of(
                        "updater.header",
                        "updater.row",
                        "updater.auto",
                        "updater.schedule.start-and-interval",
                        "updater.auto-restart.off",
                        "updater.footer"),
                keys(lines));
        assertEquals(MessageLine.of("updater.footer", "test"), lines.getLast());
    }

    @Test
    void overviewWithoutUpdatesSaysSo() {
        List<MessageLine> lines = UpdateReport.overview(
                List.of(status(UpdateCandidates.NONE)),
                List.of(),
                false,
                Duration.ZERO,
                List.of(),
                UpdateReport.autoRestart(AutoRestartSettings.OFF));
        assertEquals(
                List.of(
                        "updater.header",
                        "updater.row.current",
                        "updater.overview.all-current",
                        "updater.auto",
                        "updater.schedule.off",
                        "updater.auto-restart.off"),
                keys(lines));
        assertEquals(MessageLine.of("updater.auto", UpdateReport.NONE), lines.get(3));
    }

    @Test
    void missingPluginsGiveTheirOwnReasons() {
        UpdateTarget manual = new MissingPluginTarget(
                "Test",
                new ManualSource(URI.create("https://example.org")),
                true,
                null,
                Path.of("plugins"),
                new FileInstaller(Logger.getLogger("test"), new FakeHttp(), Path.of("b")),
                true);
        Installed nothing = Installed.missing();
        UpdateStatus byHand = UpdateStatus.initial(manual, nothing).checked(nothing, UpdateCandidates.NONE);
        // by hand is said even for "install all"
        assertEquals(
                List.of(MessageLine.of("updater.install.missing-manual", "Test")),
                UpdateReport.notInstalled(byHand, true));
        UpdateTarget fixed = new MissingPluginTarget(
                "Test",
                new Candidates.Fixed(UpdateCandidates.NONE),
                true,
                null,
                Path.of("plugins"),
                new FileInstaller(Logger.getLogger("test"), new FakeHttp(), Path.of("b")),
                true);
        UpdateStatus none = UpdateStatus.initial(fixed, nothing).checked(nothing, UpdateCandidates.NONE);
        assertTrue(UpdateReport.notInstalled(none, true).isEmpty());
        assertEquals(
                List.of(MessageLine.of("updater.install.missing-none", "Test")),
                UpdateReport.notInstalled(none, false));
        // a missing plugin with source none counts as something to report
        assertFalse(UpdateReport.available(List.of(byHand), List.of()).isEmpty());
    }

    @Test
    void installAllStaysQuietForUpToDateTargets() {
        UpdateStatus current = status(UpdateCandidates.NONE);
        assertTrue(UpdateReport.notInstalled(current, true).isEmpty());
        assertEquals(
                List.of(MessageLine.of("updater.install.up-to-date", "Test", "3.1.0")),
                UpdateReport.notInstalled(current, false));
        assertEquals(
                List.of("updater.install.header", "updater.install.nothing-all"),
                keys(UpdateReport.installResult(List.of(), List.of())));
        assertEquals(
                "updater.restart-pending",
                UpdateReport.installResult(List.of(), List.of("Test")).getLast().key());
    }

    @Test
    void noticesOnlyWhenThereIsSomethingToSay() {
        assertTrue(UpdateReport.onJoin(List.of(status(UpdateCandidates.NONE)), List.of(), List.of())
                .isEmpty());
        List<MessageLine> join = UpdateReport.onJoin(List.of(installable()), List.of("test"), List.of("Test"));
        assertEquals(
                List.of("updater.notice-header", "updater.row", "updater.footer", "updater.restart-pending"),
                keys(join));
        assertFalse(UpdateReport.afterAutomaticRun(
                        List.of(), List.of(MessageLine.of("updater.install.done")), List.of(), List.of())
                .isEmpty());
    }

    @Test
    void autoRestartLine() {
        assertEquals(MessageLine.of("updater.auto-restart.off"), UpdateReport.autoRestart(AutoRestartSettings.OFF));
        assertEquals(
                MessageLine.of("updater.auto-restart.empty", 60),
                UpdateReport.autoRestart(new AutoRestartSettings(true, false, 180)));
        assertEquals(
                MessageLine.of("updater.auto-restart.countdown", 120),
                UpdateReport.autoRestart(new AutoRestartSettings(false, true, 120)));
        assertEquals(
                MessageLine.of("updater.auto-restart.both", 30, 120),
                UpdateReport.autoRestart(new AutoRestartSettings(true, true, 120, 30)));
    }
}
