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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.restart.AutoRestart;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Updater for CyberEnte, CyberEnte-Extended, other plugins from {@code updater.json} and the resource pack
 * (ADR-025, ADR-026, ADR-027, ADR-030). After an installation OPs get a restart notice on every join
 * ({@link PendingRestart}); the server only restarts on its own with {@code autoRestart} ({@link AutoRestart}).
 *
 * <p>What happens when:
 *
 * <ul>
 *   <li><b>Plugin start</b> ({@link #start()}): with {@code checkOnStart} a check, with {@code checkIntervalMinutes}
 *       above 0 a check every interval. After each automatic check the targets with
 *       {@link UpdateTarget#autoUpdate()} are installed and the console and OPs are told ({@link #runAutomatically}).
 *   <li><b>{@code /cyberente update}</b> ({@link #status}): the entries with something to do from the last check,
 *       or one line "everything up to date" (no new request).
 *   <li><b>{@code /cyberente update check}</b> ({@link #check}): checks now, installs the targets with
 *       {@link UpdateTarget#autoUpdate()} like an automatic check and answers like {@link #status}.
 *   <li><b>{@code /cyberente update list [page]}</b> ({@link #list}): every entry of the last check, in pages.
 *   <li><b>{@code /cyberente update install <target|all>}</b> ({@link #install}): checks the chosen targets and
 *       installs their compatible updates.
 *   <li><b>Join of an OP</b> ({@link #notifyJoin}): available updates and the restart notice.
 * </ul>
 *
 * <p>The texts come from {@link UpdateReport}, {@link UpdateOutput} sends them. Threads: HTTP and file I/O only in
 * async tasks; one run at a time ({@link #lock}).
 */
public final class Updater {

    /** Permission for {@code /cyberente update} and the update notices. */
    public static final String PERMISSION = "cyberente.update";

    /** {@code /cyberente update install all}. */
    public static final String ALL = "all";

    /** Notices on join come after the join messages. */
    static final long JOIN_NOTICE_DELAY_TICKS = 60L;

    final Logger logger;
    final TaskScheduler scheduler;
    final UpdateOutput output;
    final UpdateHttp http;
    final FileInstaller installer;
    final PendingRestart pendingRestart;
    final LastCheckStore lastCheck;
    /** Restarts on its own after automatic installations, if switched on. */
    final AutoRestart autoRestart;
    /** Installations are critical work: no restart while one runs. */
    final CriticalWork critical;
    /** The whole updater; off = commands only answer that it is off. */
    final boolean enabled;

    /** OPs get notices in the game; false = only the console. */
    final boolean notifyOps;

    /** Check on the plugin start. */
    final boolean checkOnStart;

    /** Time between automatic checks; zero = no periodic check. */
    final Duration checkInterval;

    /** How long copies in the backup folder are kept; zero = never deleted ({@link #cleanUpBackups}). */
    final Duration backupRetention;

    /** Targets by key, in the order of the overview. */
    final Map<String, UpdateTarget> targets = new LinkedHashMap<>();

    /** Last status per target key; set by the async runs. */
    final Map<String, UpdateStatus> statuses = new ConcurrentHashMap<>();

    /** Automatic and manual runs never overlap. */
    final Object lock = new Object();

    volatile boolean stopped;
    /** The periodic check, if {@link #checkInterval} is positive. */
    volatile @Nullable TaskHandle timer;

    public Updater(
            Logger logger,
            TaskScheduler scheduler,
            Messages messages,
            UpdateHttp http,
            FileInstaller installer,
            PendingRestart pendingRestart,
            LastCheckStore lastCheck,
            List<UpdateTarget> targets,
            UpdaterSettings settings,
            AutoRestart autoRestart,
            CriticalWork critical,
            Predicate<Player> bedrock) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.output = new UpdateOutput(scheduler, messages, () -> this.stopped, bedrock);
        this.http = http;
        this.installer = installer;
        this.pendingRestart = pendingRestart;
        this.lastCheck = lastCheck;
        this.autoRestart = autoRestart;
        this.critical = critical;
        this.enabled = settings.enabled();
        this.notifyOps = settings.notifyOps();
        this.checkOnStart = settings.checkOnStart();
        this.checkInterval = settings.checkInterval();
        this.backupRetention = settings.backupRetention();
        for (UpdateTarget target : targets) this.targets.putIfAbsent(target.key(), target);
    }

    // region Lifecycle
    /**
     * Plans the automatic checks: with {@link #checkOnStart} one now (or, if the last check is less than
     * {@link #checkInterval} ago, when the interval is over, see {@link #firstCheckDelay}); with a positive
     * {@link #checkInterval} one every interval.
     */
    public void start() {
        if (!this.enabled) {
            this.logger.info("Updater: disabled (enabled in updater.json)");
            return;
        }
        if (this.targets.isEmpty()) {
            this.logger.warning("Updater: nothing to check");
            return;
        }
        boolean periodic = this.checkInterval.isPositive();
        if (!this.checkOnStart && !periodic) {
            this.logger.info("Updater: no automatic checks (checkOnStart false, checkIntervalMinutes 0)");
            return;
        }
        Duration firstPeriodicCheck = this.checkInterval;
        if (this.checkOnStart) {
            Optional<Instant> last = this.lastCheck.lastCheck();
            Duration wait = firstCheckDelay(last, Instant.now(), this.checkInterval);
            if (wait.isZero()) {
                this.scheduler.runAsync(() -> runAutomatically(true));
            } else {
                this.logger.info("Updater: last check at " + last.orElseThrow() + ", next check in " + wait.toMinutes()
                        + " min");
                firstPeriodicCheck = wait;
            }
        }
        if (periodic) {
            this.timer = this.scheduler.runAsyncTimer(
                    handle -> {
                        if (this.stopped) {
                            handle.cancel();
                            return;
                        }
                        runAutomatically(false);
                    },
                    firstPeriodicCheck,
                    this.checkInterval);
        }
    }

    /**
     * Time until the first automatic check: zero (check on start) without a periodic check, without an earlier
     * check, when the interval has passed since it or when it lies in the future (clock changed); otherwise the
     * rest of the interval since the last check.
     */
    static Duration firstCheckDelay(Optional<Instant> last, Instant now, Duration interval) {
        if (!interval.isPositive() || last.isEmpty() || last.get().isAfter(now)) return Duration.ZERO;
        Duration since = Duration.between(last.get(), now);
        return since.compareTo(interval) >= 0 ? Duration.ZERO : interval.minus(since);
    }

    /** Stops running checks and downloads; afterwards nothing is checked, moved or sent (ADR-007). */
    public void stop() {
        this.stopped = true;
        TaskHandle running = this.timer;
        if (running != null) running.cancel();
        this.installer.stop();
        this.http.close();
    }

    /**
     * Stops after the run in progress (command changes): waits for it, so no installation is cut off. Async only.
     */
    public void retire() {
        synchronized (this.lock) {
            stop();
        }
    }

    /**
     * Deletes old copies in the backup folder ({@code backupRetentionDays}); the newest copy of every file stays. On
     * the plugin start and after every check, never during an installation. Async only.
     */
    public void cleanUpBackups() {
        synchronized (this.lock) {
            if (this.stopped) return;
            try {
                this.installer.backups().cleanUp(this.backupRetention, Instant.now());
            } catch (RuntimeException ex) {
                this.logger.log(Level.WARNING, "Updater: cleaning up the backup folder failed", ex);
            }
        }
    }

    /**
     * Takes over the last statuses of {@code previous} for the targets with the same key, so a change by command keeps
     * what the last check found ({@code /cyberente update info}, notices on join). Async only (may read files).
     */
    public void keepStatuses(Updater previous) {
        for (UpdateStatus status : previous.statuses.values()) {
            UpdateTarget target = this.targets.get(status.target().key());
            if (target != null) this.statuses.put(target.key(), status.forTarget(target));
        }
    }

    /** The status of the last check of one target, if it was checked since the start. */
    public Optional<UpdateStatus> status(String key) {
        return Optional.ofNullable(this.statuses.get(key.toLowerCase(Locale.ROOT)));
    }

    /** The keys for {@code /cyberente update install <key>}. */
    public List<String> targetKeys() {
        return List.copyOf(this.targets.keySet());
    }
    // endregion

    // region Commands
    /**
     * {@code /cyberente update}: the entries with something to do from the last check (no new request), else one
     * line; before the first check a click on {@code check}. With the restart notice. Sender's thread.
     */
    public void status(CommandSender sender) {
        if (!this.enabled) {
            this.output.now(sender, "updater.off");
            return;
        }
        this.output.send(sender, statusLines());
    }

    List<MessageLine> statusLines() {
        List<MessageLine> lines = new ArrayList<>();
        List<UpdateStatus> current = currentStatuses();
        if (this.targets.isEmpty()) {
            lines.add(MessageLine.of("updater.status.no-targets"));
        } else if (current.isEmpty()) {
            lines.add(UpdateReport.notChecked());
        } else {
            lines.addAll(UpdateReport.status(current, plan()));
        }
        lines.addAll(UpdateReport.restartNotices(this.pendingRestart.names()));
        return lines;
    }

    /** {@code /cyberente update list [page]}: every entry of the last check, one page (no new request). */
    public void list(CommandSender sender, int page) {
        if (!this.enabled) {
            this.output.now(sender, "updater.off");
            return;
        }
        // The resource pack reads files for its extra line: async
        this.scheduler.runAsync(() -> this.output.reply(sender, UpdateReport.page(currentStatuses(), page, plan())));
    }

    /** The hover with the plan: what is installed on its own, when the updater checks, the automatic restart. */
    MessageLine.Joined plan() {
        List<String> automatic = this.targets.values().stream()
                .filter(UpdateTarget::autoUpdate)
                .map(UpdateTarget::autoUpdateText)
                .toList();
        return UpdateReport.plan(
                automatic,
                this.checkOnStart,
                this.checkInterval,
                UpdateReport.autoRestart(this.autoRestart.settings()));
    }

    /**
     * {@code /cyberente update check}: checks all targets now, then installs what has {@code autoUpdate} (like an
     * automatic check, missing plugins with {@code installMissing} included) and answers with the entries with
     * something to do (or one line) and what was installed. Targets without {@code autoUpdate} are only reported.
     */
    public void check(CommandSender sender) {
        if (!this.enabled) {
            this.output.now(sender, "updater.off");
            return;
        }
        this.output.now(sender, "updater.checking-auto");
        this.scheduler.runAsync(() -> this.output.reply(sender, checkAndInstallAutomatically()));
    }

    /** The work of {@link #check(CommandSender)}: check, automatic installations, restart request. Async only. */
    List<MessageLine> checkAndInstallAutomatically() {
        checkAll();
        List<UpdateReport.Installation> installed = installAutomatically();
        // Like after an automatic check: autoRestart, if switched on
        if (this.pendingRestart.isPending()) this.autoRestart.restartNeeded();
        List<MessageLine> lines = new ArrayList<>(UpdateReport.status(currentStatuses(), plan()));
        lines.addAll(UpdateReport.autoInstalled(installed));
        lines.addAll(UpdateReport.restartNotices(this.pendingRestart.names()));
        return lines;
    }

    /** {@code /cyberente update install <key|all>}: checks the chosen targets and installs compatible updates. */
    public void install(CommandSender sender, String key) {
        if (!this.enabled) {
            this.output.now(sender, "updater.off");
            return;
        }
        boolean all = ALL.equalsIgnoreCase(key);
        List<UpdateTarget> chosen =
                all ? List.copyOf(this.targets.values()) : target(key).stream().toList();
        if (chosen.isEmpty()) {
            this.output.now(sender, "updater.unknown-target", key, String.join(", ", targetKeys()));
            return;
        }
        this.output.now(
                sender,
                all ? "updater.installing-all" : "updater.installing",
                chosen.getFirst().name());
        this.scheduler.runAsync(() -> {
            List<MessageLine> results = new ArrayList<>();
            synchronized (this.lock) {
                for (UpdateTarget target : chosen) {
                    if (this.stopped) return;
                    results.addAll(checkAndInstall(target, all));
                }
            }
            this.output.reply(sender, UpdateReport.installResult(results, this.pendingRestart.names()));
        });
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
    // endregion

    // region Automatic runs
    /**
     * One automatic run (start or interval): check all targets, install the ones with
     * {@link UpdateTarget#autoUpdate()}, then tell the console and OPs. After the start every notice is reported,
     * later only versions that changed since the run before. Async only.
     */
    void runAutomatically(boolean startup) {
        if (this.stopped) return;
        Map<String, String> before = availableVersions();
        checkAll();
        List<UpdateReport.Installation> installed = installAutomatically();
        List<UpdateStatus> results = startup ? currentStatuses() : changedSince(currentStatuses(), before);
        log(results);
        // Also asks again after a cancelled automatic restart
        if (this.pendingRestart.isPending()) this.autoRestart.restartNeeded();
        if (!this.notifyOps) return;
        this.output.toOps(UpdateReport.afterAutomaticRun(results, installed, this.pendingRestart.names(), plan()));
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

    /** Every target that is not up to date, for the console. */
    void log(List<UpdateStatus> results) {
        for (UpdateStatus status : results) {
            if (status.state() == UpdateStatus.State.UP_TO_DATE) continue;
            this.logger.info("Updater: " + status.target().name() + " "
                    + status.installed().text() + " -> " + status.available() + " ("
                    + status.target().source().describe() + "): " + status.state());
        }
    }

    /** On join, for OPs: available updates and the restart notice. */
    public void notifyJoin(Player player) {
        // notify false: everything only in the console
        if (this.stopped || !this.enabled || !this.notifyOps) return;
        List<MessageLine> lines = UpdateReport.onJoin(currentStatuses(), this.pendingRestart.names(), plan());
        this.output.toPlayerLater(player, lines, JOIN_NOTICE_DELAY_TICKS);
    }
    // endregion

    // region Check and install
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
    // endregion

    // region Statuses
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

    /** The statuses whose available version differs from {@code before}. */
    static List<UpdateStatus> changedSince(List<UpdateStatus> results, Map<String, String> before) {
        return results.stream()
                .filter(status -> !Objects.equals(before.get(status.target().key()), status.available()))
                .toList();
    }
    // endregion
}
