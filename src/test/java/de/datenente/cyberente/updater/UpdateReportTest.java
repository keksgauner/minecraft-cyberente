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
import java.util.stream.IntStream;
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

    static final MessageLine.Joined PLAN =
            UpdateReport.plan(List.of("Test"), true, EIGHT_HOURS, UpdateReport.autoRestart(AutoRestartSettings.OFF));

    @Test
    void planNamesAutomaticTargetsScheduleAndRestart() {
        assertEquals(
                List.of(
                        MessageLine.of("updater.auto", "Test"),
                        MessageLine.of("updater.schedule.start-and-interval", "8 h"),
                        MessageLine.of("updater.auto-restart.off")),
                PLAN.lines());
        assertEquals(
                MessageLine.of("updater.auto", UpdateReport.NONE),
                UpdateReport.plan(List.of(), false, Duration.ZERO, MessageLine.of("updater.auto-restart.off"))
                        .lines()
                        .getFirst());
    }

    @Test
    void statusWithUpdatesNamesOnlyThem() {
        List<MessageLine> lines =
                UpdateReport.status(List.of(status(UpdateCandidates.NONE), installable(), installable()), PLAN);
        assertEquals(List.of("updater.status.header", "updater.status.row", "updater.status.row"), keys(lines));
        MessageLine header = lines.getFirst();
        assertEquals(2, header.values().get(0));
        assertEquals(PLAN, header.values().get(1));
        assertEquals(
                new CommandLink("/cyberente update install all", "updater.link.install-all"),
                header.values().get(2));
        assertEquals(
                new CommandLink("/cyberente update list 1", "updater.link.list"),
                header.values().get(3));
    }

    @Test
    void statusWithOnlyManualUpdatesOffersNoInstallAll() {
        UpdateStatus major = status(new UpdateCandidates(null, strict("4.0.0"), strict("4.0.0")));
        List<MessageLine> lines = UpdateReport.status(List.of(major), PLAN);
        assertEquals(List.of("updater.status.header-by-hand", "updater.status.row"), keys(lines));
    }

    @Test
    void statusWithoutUpdatesIsOneLineWithTheCount() {
        List<MessageLine> lines =
                UpdateReport.status(List.of(status(UpdateCandidates.NONE), status(UpdateCandidates.NONE)), PLAN);
        assertEquals(List.of(MessageLine.of("updater.status.all-current", 2, PLAN, UpdateReport.listLink())), lines);
    }

    @Test
    void listIsPagedWithLinksToTurn() {
        List<UpdateStatus> statuses = IntStream.range(0, 10)
                .mapToObj(index -> status(UpdateCandidates.NONE))
                .toList();
        assertEquals(1, UpdateReport.pages(0));
        assertEquals(1, UpdateReport.pages(8));
        assertEquals(2, UpdateReport.pages(9));

        List<MessageLine> first = UpdateReport.page(statuses, 1, PLAN);
        assertEquals(MessageLine.of("updater.list.header", 1, 2, PLAN), first.getFirst());
        assertEquals(1 + UpdateReport.PAGE_SIZE + 1, first.size());
        assertEquals(
                MessageLine.of("updater.list.nav", "", 1, 2, CommandLink.list(2, "updater.link.next")),
                first.getLast());

        // beyond the last page: the last one
        List<MessageLine> last = UpdateReport.page(statuses, 7, PLAN);
        assertEquals(MessageLine.of("updater.list.header", 2, 2, PLAN), last.getFirst());
        assertEquals(1 + 2 + 1, last.size());
        assertEquals(
                MessageLine.of("updater.list.nav", CommandLink.list(1, "updater.link.previous"), 2, 2, ""),
                last.getLast());

        // one page: no line to turn; nothing checked yet: a click on check
        assertEquals(
                List.of("updater.list.header", "updater.row.current"),
                keys(UpdateReport.page(statuses.subList(0, 1), 1, PLAN)));
        assertEquals(List.of(UpdateReport.notChecked()), UpdateReport.page(List.of(), 1, PLAN));
    }

    @Test
    void automaticInstallationsAreOneLinePlusProblems() {
        MessageLine done = MessageLine.of("updater.install.done-restart", "Geyser", "2.4.2");
        MessageLine note = MessageLine.of("updater.install.renamed", "Geyser", "Geyser-2.4.2.jar");
        MessageLine failed = MessageLine.of("updater.install.failed", "Plan", "6.0");
        List<MessageLine> lines = UpdateReport.autoInstalled(List.of(
                new UpdateReport.Installation("Geyser 2.4.2", List.of(done, note)),
                new UpdateReport.Installation("Floodgate 2.2.4", List.of()),
                new UpdateReport.Installation(null, List.of(failed))));
        assertEquals(
                List.of(
                        MessageLine.of(
                                "updater.auto.summary",
                                "Geyser 2.4.2, Floodgate 2.2.4",
                                new MessageLine.Joined(List.of(done, note))),
                        failed),
                lines);
        assertTrue(UpdateReport.autoInstalled(List.of()).isEmpty());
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
        assertFalse(UpdateReport.pending(List.of(byHand), PLAN).isEmpty());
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
        assertTrue(UpdateReport.onJoin(List.of(status(UpdateCandidates.NONE)), List.of(), PLAN)
                .isEmpty());
        List<MessageLine> join = UpdateReport.onJoin(List.of(installable()), List.of("Test"), PLAN);
        assertEquals(List.of("updater.status.header", "updater.status.row", "updater.restart-pending"), keys(join));
        // after an automatic run: the restart notice only together with an installation
        assertTrue(
                UpdateReport.afterAutomaticRun(List.of(status(UpdateCandidates.NONE)), List.of(), List.of("Test"), PLAN)
                        .isEmpty());
        assertEquals(
                List.of("updater.auto.summary", "updater.restart-pending"),
                keys(UpdateReport.afterAutomaticRun(
                        List.of(),
                        List.of(new UpdateReport.Installation("Test 3.2.0", List.of())),
                        List.of("Test"),
                        PLAN)));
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
