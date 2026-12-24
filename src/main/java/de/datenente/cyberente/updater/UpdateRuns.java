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

import de.datenente.cyberente.restart.CriticalWork;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * The work of the {@link Updater}: checks targets, installs their updates and remembers the last status of each. Runs
 * never overlap. Async only, except the queries.
 */
final class UpdateRuns {

    final Logger logger;
    final UpdateHttp http;
    final PendingRestart pendingRestart;
    final FileInstaller installer;
    final LastCheckStore lastCheck;

    /** Installations are critical work: no restart while one runs. */
    final CriticalWork critical;

    /** How long copies in the backup folder are kept; zero = never deleted ({@link #cleanUpBackups}). */
    final Duration backupRetention;

    /** Targets by key, in the order of the overview. */
    final Map<String, UpdateTarget> targets = new LinkedHashMap<>();

    /** Last status per target key; set by the async runs. */
    final Map<String, UpdateStatus> statuses = new ConcurrentHashMap<>();

    /** Automatic and manual runs never overlap. */
    final Object lock = new Object();

    volatile boolean stopped;

    UpdateRuns(
            Logger logger,
            UpdateHttp http,
            FileInstaller installer,
            PendingRestart pendingRestart,
            LastCheckStore lastCheck,
            List<UpdateTarget> targets,
            Duration backupRetention,
            CriticalWork critical) {
        this.logger = logger;
        this.http = http;
        this.installer = installer;
        this.pendingRestart = pendingRestart;
        this.lastCheck = lastCheck;
        this.backupRetention = backupRetention;
        this.critical = critical;
        for (UpdateTarget target : targets) this.targets.putIfAbsent(target.key(), target);
    }

    // region Lifecycle
    boolean isStopped() {
        return this.stopped;
    }

    /** Stops running checks and downloads; afterwards nothing is checked or moved (ADR-007). */
    void stop() {
        this.stopped = true;
        this.installer.stop();
        this.http.close();
    }

    /** Takes over the last statuses of {@code previous} for the targets with the same key. May read files. */
    void keepStatuses(UpdateRuns previous) {
        for (UpdateStatus status : previous.statuses.values()) {
            UpdateTarget target = this.targets.get(status.target().key());
            if (target != null) this.statuses.put(target.key(), status.forTarget(target));
        }
    }
    // endregion

    // region Runs
    /** Checks the chosen targets and installs compatible updates; empty if stopped meanwhile. */
    Optional<List<MessageLine>> checkAndInstall(List<UpdateTarget> chosen, boolean quiet) {
        List<MessageLine> results = new ArrayList<>();
        synchronized (this.lock) {
            for (UpdateTarget target : chosen) {
                if (this.stopped) return Optional.empty();
                results.addAll(checkAndInstall(target, quiet));
            }
        }
        return Optional.of(results);
    }

    /**
     * Deletes old copies in the backup folder ({@code backupRetentionDays}); the newest copy of every file stays. On
     * the plugin start and after every check, never during an installation. Async only.
     */
    void cleanUpBackups() {
        synchronized (this.lock) {
            if (this.stopped) return;
            try {
                this.installer.backups().cleanUp(this.backupRetention, Instant.now());
            } catch (RuntimeException ex) {
                this.logger.log(Level.WARNING, "Updater: cleaning up the backup folder failed", ex);
            }
        }
    }

    Optional<UpdateTarget> target(String key) {
        return Optional.ofNullable(this.targets.get(key.toLowerCase(Locale.ROOT)));
    }

    /**
     * Checks one target and installs its compatible update. With {@code quiet} ({@code install all}), targets
     * without anything to install give no line.
     */
    List<MessageLine> checkAndInstall(UpdateTarget target, boolean quiet) {
        UpdateStatus status = check(target);
        if (status.state() != UpdateStatus.State.INSTALLABLE) return UpdateReport.notInstalled(status, quiet);
        return install(target, status, status.candidates().compatible(), false).lines();
    }

    /** Installs the installable targets with {@code autoUpdate}; what happened, one per target. */
    List<UpdateReport.Installation> installAutomatically() {
        List<UpdateReport.Installation> lines = new ArrayList<>();
        synchronized (this.lock) {
            for (UpdateTarget target : this.targets.values()) {
                if (this.stopped) return List.of();
                UpdateStatus status = this.statuses.get(target.key());
                boolean installable = status != null && status.state() == UpdateStatus.State.INSTALLABLE;
                if (!installable || !target.autoUpdate()) continue;
                Candidate compatible = status.candidates().compatible();
                if (compatible != null) lines.add(install(target, status, compatible, true));
            }
        }
        return lines;
    }

    /** One check over all targets; remembers its time ({@link LastCheckStore}). Async only. */
    List<UpdateStatus> checkAll() {
        List<UpdateStatus> results = new ArrayList<>();
        synchronized (this.lock) {
            for (UpdateTarget target : this.targets.values()) {
                if (this.stopped) return results;
                results.add(check(target));
            }
        }
        rememberCheck();
        cleanUpBackups();
        return results;
    }

    /** Asks the source of one target; a failure keeps what was known before. */
    UpdateStatus check(UpdateTarget target) {
        Installed installed = target.installed();
        UpdateStatus previous = this.statuses.getOrDefault(target.key(), UpdateStatus.initial(target, installed));
        UpdateStatus status;
        try {
            status = previous.checked(installed, target.source().check(installed));
        } catch (IOException | RuntimeException ex) {
            // After stop() the HTTP client is shut down on purpose
            if (!this.stopped) this.logger.log(Level.WARNING, "Update check for " + target.name() + " failed", ex);
            status = previous.failed();
        }
        this.statuses.put(target.key(), status);
        return status;
    }

    /** Writes the time of the check; a failure only costs an extra check after the next restart. */
    void rememberCheck() {
        try {
            this.lastCheck.checked(Instant.now());
        } catch (RuntimeException ex) {
            this.logger.log(Level.WARNING, "Updater: could not save the time of the check", ex);
        }
    }

    /** Installs {@code candidate}; {@code automatic} installs only the parts {@code autoUpdate} covers. */
    UpdateReport.Installation install(
            UpdateTarget target, UpdateStatus status, @Nullable Candidate candidate, boolean automatic) {
        if (candidate == null) return new UpdateReport.Installation(null, List.of());
        String name = target.name();
        String version = candidate.versionText();
        InstallOutcome outcome;
        try (CriticalWork.Ticket ignored = this.critical.begin("updater installation")) {
            outcome = automatic ? target.installAutomatically(candidate) : target.install(candidate);
        } catch (IOException | RuntimeException ex) {
            if (!this.stopped) this.logger.log(Level.WARNING, "Installing " + name + " " + version + " failed", ex);
            return new UpdateReport.Installation(
                    null, List.of(MessageLine.of("updater.install.failed", name, version)));
        }
        List<MessageLine> lines = new ArrayList<>();
        String installed = null;
        switch (outcome.result()) {
            case INSTALLED, ALREADY_PRESENT -> {
                this.logger.info(name + " " + version + " installed"
                        + (outcome.restartNeeded() ? ", active after the next restart" : ""));
                this.statuses.put(target.key(), status.installed(version));
                if (outcome.restartNeeded()) this.pendingRestart.add(name);
                installed = name + " " + version;
                lines.add(MessageLine.of(
                        outcome.restartNeeded() ? "updater.install.done-restart" : "updater.install.done",
                        name,
                        version));
            }
            case NO_CHECKSUM -> lines.add(MessageLine.of("updater.install.no-checksum", name, version));
            case CHECKSUM_MISMATCH -> lines.add(MessageLine.of("updater.install.checksum-mismatch", name, version));
            case STOPPED -> {
                // Plugin disabled meanwhile: nothing was moved, nobody to tell
            }
            case SKIPPED -> {
                // The notes below say why
            }
        }
        lines.addAll(outcome.notes());
        return new UpdateReport.Installation(installed, lines);
    }

    /** The last status of every checked target, in the order of the overview. */
    List<UpdateStatus> currentStatuses() {
        List<UpdateStatus> results = new ArrayList<>();
        for (String key : this.targets.keySet()) {
            UpdateStatus status = this.statuses.get(key);
            if (status != null) results.add(status);
        }
        return results;
    }

    /** The keys of the targets {@code install} would update now. */
    List<String> installable() {
        return currentStatuses().stream()
                .filter(status -> status.state() == UpdateStatus.State.INSTALLABLE)
                .map(status -> status.target().key())
                .toList();
    }

    Map<String, String> availableVersions() {
        Map<String, String> versions = new LinkedHashMap<>();
        for (UpdateStatus status : currentStatuses())
            versions.put(status.target().key(), status.available());
        return versions;
    }

    /** The status of the last check of one target, if it was checked since the start. */
    Optional<UpdateStatus> status(String key) {
        return Optional.ofNullable(this.statuses.get(key.toLowerCase(Locale.ROOT)));
    }
    // endregion
}
