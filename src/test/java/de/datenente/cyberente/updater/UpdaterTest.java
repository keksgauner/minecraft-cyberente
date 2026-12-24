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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.restart.AutoRestart;
import de.datenente.cyberente.restart.AutoRestartSettings;
import de.datenente.cyberente.restart.Countdown;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.restart.RestartMode;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

    /** A plugin target that offers 3.2.0 over 3.1.0 and records installations. */
    static final class Recording implements UpdateTarget {

        final String name;
        final boolean autoUpdate;
        final CriticalWork critical;
        final List<String> installed = new java.util.ArrayList<>();
        final AtomicBoolean criticalDuringInstall = new AtomicBoolean();

        Recording(String name, boolean autoUpdate, CriticalWork critical) {
            this.name = name;
            this.autoUpdate = autoUpdate;
            this.critical = critical;
        }

        @Override
        public String name() {
            return this.name;
        }

        @Override
        public Installed installed() {
            return Installed.plugin("3.1.0", Version.of(3, 1, 0));
        }

        @Override
        public UpdateSource source() {
            return new Candidates.Fixed(
                    new UpdateCandidates(strict("3.2.0", Candidates.sha256()), null, strict("3.2.0")));
        }

        @Override
        public boolean verifiable(Candidate candidate) {
            return candidate.hasStrongChecksums();
        }

        @Override
        public InstallOutcome install(Candidate candidate) {
            this.criticalDuringInstall.set(this.critical.isBusy());
            this.installed.add(candidate.versionText());
            return new InstallOutcome(FileInstaller.Result.INSTALLED, true, List.of());
        }

        @Override
        public boolean autoUpdate() {
            return this.autoUpdate;
        }
    }

    static Updater updater(
            Path folder,
            TaskScheduler scheduler,
            AutoRestartSettings restart,
            CriticalWork critical,
            UpdateTarget... targets) {
        Logger logger = Logger.getLogger(UpdaterTest.class.getName());
        Messages messages = mock(Messages.class);
        ServerRestart serverRestart =
                new ServerRestart(logger, scheduler, messages, RestartMode.STOP, Countdown.DEFAULT_SECONDS, critical);
        AutoRestart autoRestart = new AutoRestart(logger, scheduler, serverRestart, restart, List::of, () -> 0);
        FakeHttp http = new FakeHttp();
        LastCheckStore store = new LastCheckStore() {
            @Override
            public Optional<Instant> lastCheck() {
                return Optional.empty();
            }

            @Override
            public void checked(Instant time) {
                // not kept
            }
        };
        return new Updater(
                logger,
                scheduler,
                messages,
                http,
                new FileInstaller(logger, http, folder),
                new PendingRestart(),
                store,
                List.of(targets),
                new UpdaterSettings(true, false, true, Duration.ZERO, Duration.ofDays(7)),
                autoRestart,
                critical,
                player -> false);
    }

    @Test
    void automaticRunInstallsOnlyTargetsWithAutoUpdate(@TempDir Path folder) {
        CriticalWork critical = new CriticalWork();
        Recording automatic = new Recording("Auto", true, critical);
        Recording manual = new Recording("Manual", false, critical);
        TaskScheduler scheduler = mock(TaskScheduler.class);
        Updater updater = updater(folder, scheduler, AutoRestartSettings.OFF, critical, automatic, manual);

        updater.runAutomatically(true);

        assertEquals(List.of("3.2.0"), automatic.installed);
        assertTrue(manual.installed.isEmpty());
        // the installation counts as critical work, and is done afterwards
        assertTrue(automatic.criticalDuringInstall.get());
        assertFalse(critical.isBusy());
        assertEquals(List.of("Auto"), updater.pendingRestart.names());
        assertEquals(List.of("manual"), updater.runs.installable());
        // autoRestart off: nothing is planned
        verify(scheduler, never()).runGlobal(any());
    }

    @Test
    void missingPluginIsInstalledLikeAnUpdate(@TempDir Path folder) throws IOException {
        byte[] content = "neue Jar".getBytes(StandardCharsets.UTF_8);
        URI download = URI.create("https://example.org/Plan-6.0.jar");
        FakeHttp http = new FakeHttp();
        http.put(download, content);
        String hex = HexFormat.of().formatHex(HashAlgorithm.SHA256.digest().digest(content));
        Candidate release = new Candidate(
                "6.0",
                Version.parseLoose("6.0").orElseThrow(),
                download,
                List.of(new Candidate.Artifact(
                        "Plan-6.0.jar", download, List.of(new Checksum(HashAlgorithm.SHA256, hex)))));
        Path plugins = Files.createDirectories(folder.resolve("plugins"));
        FileInstaller installer = new FileInstaller(Logger.getLogger("test"), http, folder.resolve("backup"));
        // a source that selects like the real ones
        UpdateSource source = new UpdateSource() {
            @Override
            public UpdateCandidates check(Installed installed) {
                return UpdateCandidates.select(installed, List.of(release));
            }

            @Override
            public String describe() {
                return "Test";
            }
        };
        MissingPluginTarget automatic = new MissingPluginTarget("Plan", source, true, null, plugins, installer, true);
        MissingPluginTarget byCommand =
                new MissingPluginTarget("BlueMap", source, false, "BlueMap.jar", plugins, installer, true);
        CriticalWork critical = new CriticalWork();
        Updater updater =
                updater(folder, mock(TaskScheduler.class), AutoRestartSettings.OFF, critical, automatic, byCommand);

        updater.runAutomatically(true);

        // autoUpdate: installed into the plugins folder, restart pending; without: only installable
        assertTrue(Files.exists(plugins.resolve("Plan-6.0.jar")));
        assertFalse(Files.exists(plugins.resolve("BlueMap.jar")));
        assertEquals(List.of("Plan"), updater.pendingRestart.names());
        assertEquals(List.of("bluemap"), updater.runs.installable());
        assertEquals(UpdateStatus.State.READY, updater.runs.statuses.get("plan").state());
        // the command installs it
        updater.runs.checkAndInstall(byCommand, false);
        assertTrue(Files.exists(plugins.resolve("BlueMap.jar")));
        assertEquals(List.of("BlueMap", "Plan"), updater.pendingRestart.names());
    }

    @Test
    void pendingRestartAsksTheAutoRestart(@TempDir Path folder) {
        CriticalWork critical = new CriticalWork();
        TaskScheduler scheduler = mock(TaskScheduler.class);
        Updater updater = updater(
                folder,
                scheduler,
                new AutoRestartSettings(true, false, 300),
                critical,
                new Recording("Auto", true, critical));

        updater.runAutomatically(true);

        // the decision runs on the global region
        verify(scheduler, times(1)).runGlobal(any());
    }

    @Test
    void checkByCommandInstallsLikeAnAutomaticCheck(@TempDir Path folder) {
        CriticalWork critical = new CriticalWork();
        Recording automatic = new Recording("Auto", true, critical);
        Recording manual = new Recording("Manual", false, critical);
        TaskScheduler scheduler = mock(TaskScheduler.class);
        Updater updater =
                updater(folder, scheduler, new AutoRestartSettings(true, false, 300), critical, automatic, manual);

        List<MessageLine> lines = updater.checkAndInstallAutomatically();

        // autoUpdate: installed; without: only reported
        assertEquals(List.of("3.2.0"), automatic.installed);
        assertTrue(manual.installed.isEmpty());
        // compact: the manual one as a suggestion, the automatic one in one line, then the restart notice
        List<String> keys = lines.stream().map(MessageLine::key).toList();
        assertEquals(
                List.of(
                        "updater.status.header",
                        "updater.status.row",
                        "updater.auto.summary",
                        "updater.restart-pending"),
                keys);
        assertEquals("Manual", lines.get(1).values().getFirst());
        assertEquals("Auto 3.2.0", lines.get(2).values().getFirst());
        // the overview shows the installed target as ready
        assertEquals(UpdateStatus.State.READY, updater.runs.statuses.get("auto").state());
        // and the auto restart is asked, like after a timer run
        verify(scheduler, times(1)).runGlobal(any());
    }

    @Test
    void statusUsesTheLastCheckWithoutANewRequest(@TempDir Path folder) {
        CriticalWork critical = new CriticalWork();
        Recording manual = new Recording("Manual", false, critical);
        Updater updater = updater(folder, mock(TaskScheduler.class), AutoRestartSettings.OFF, critical, manual);
        // before the first check: one line with a click on check
        assertEquals(List.of(UpdateReport.notChecked()), updater.statusLines());
        updater.runs.checkAll();
        assertEquals(
                List.of("updater.status.header", "updater.status.row"),
                updater.statusLines().stream().map(MessageLine::key).toList());
        // nothing to check at all
        Updater empty = updater(folder, mock(TaskScheduler.class), AutoRestartSettings.OFF, critical);
        assertEquals(List.of(MessageLine.of("updater.status.no-targets")), empty.statusLines());
    }

    @Test
    void checkWithoutAutoUpdateOnlyReports(@TempDir Path folder) {
        CriticalWork critical = new CriticalWork();
        Recording manual = new Recording("Manual", false, critical);
        Updater updater = updater(folder, mock(TaskScheduler.class), AutoRestartSettings.OFF, critical, manual);

        List<MessageLine> lines = updater.checkAndInstallAutomatically();

        assertTrue(manual.installed.isEmpty());
        assertTrue(lines.stream().noneMatch(line -> line.key().equals("updater.auto.summary")));
        assertTrue(updater.pendingRestart.names().isEmpty());
    }

    @Test
    void aRebuiltUpdaterKeepsTheStatuses(@TempDir Path folder) {
        CriticalWork critical = new CriticalWork();
        TaskScheduler scheduler = mock(TaskScheduler.class);
        Updater before =
                updater(folder, scheduler, AutoRestartSettings.OFF, critical, new Recording("Auto", false, critical));
        before.runs.checkAll();
        Recording rebuilt = new Recording("Auto", true, critical);
        Updater after = updater(folder, scheduler, AutoRestartSettings.OFF, critical, rebuilt);

        after.keepStatuses(before);

        UpdateStatus status = after.status("AUTO").orElseThrow();
        assertEquals(rebuilt, status.target());
        assertEquals("3.2.0", status.available());
        assertEquals(UpdateStatus.State.INSTALLABLE, status.state());
        assertTrue(after.status("other").isEmpty());
    }

    @Test
    void aCheckCleansUpOldBackups(@TempDir Path folder) throws IOException {
        Instant now = Instant.now();
        Path oldest = Files.writeString(folder.resolve("Auto-3.0.0.jar"), "a");
        Path newest = Files.writeString(folder.resolve("Auto-3.1.0.jar"), "b");
        Files.setLastModifiedTime(oldest, java.nio.file.attribute.FileTime.from(now.minus(Duration.ofDays(30))));
        Files.setLastModifiedTime(newest, java.nio.file.attribute.FileTime.from(now.minus(Duration.ofDays(20))));
        CriticalWork critical = new CriticalWork();
        Updater updater = updater(
                folder,
                mock(TaskScheduler.class),
                AutoRestartSettings.OFF,
                critical,
                new Recording("Auto", false, critical));

        updater.runs.checkAll();

        // older than 7 days: deleted, except the newest copy
        assertFalse(Files.exists(oldest));
        assertTrue(Files.exists(newest));
    }
}
