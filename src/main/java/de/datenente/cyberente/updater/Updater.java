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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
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
 * async tasks; one run at a time ({@link UpdateRuns}).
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
    final UpdateRuns runs;
    final PendingRestart pendingRestart;
    final LastCheckStore lastCheck;
    /** Restarts on its own after automatic installations, if switched on. */
    final AutoRestart autoRestart;
    /** The whole updater; off = commands only answer that it is off. */
    final boolean enabled;

    /** OPs get notices in the game; false = only the console. */
    final boolean notifyOps;

    /** Check on the plugin start. */
    final boolean checkOnStart;

    /** Time between automatic checks; zero = no periodic check. */
    final Duration checkInterval;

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
        this.output = new UpdateOutput(scheduler, messages, this::isStopped, bedrock);
        this.pendingRestart = pendingRestart;
        this.autoRestart = autoRestart;
        this.enabled = settings.enabled();
        this.notifyOps = settings.notifyOps();
        this.checkOnStart = settings.checkOnStart();
        this.checkInterval = settings.checkInterval();
        this.lastCheck = lastCheck;
        this.runs = new UpdateRuns(
                logger, http, installer, pendingRestart, lastCheck, targets, settings.backupRetention(), critical);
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
        if (this.runs.targets.isEmpty()) {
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
                        if (isStopped()) {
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
        this.runs.stop();
        TaskHandle running = this.timer;
        if (running != null) running.cancel();
    }

    /**
     * Stops after the run in progress (command changes): waits for it, so no installation is cut off. Async only.
     */
    public void retire() {
        synchronized (this.runs.lock) {
            stop();
        }
    }

    boolean isStopped() {
        return this.runs.isStopped();
    }

    /** Deletes old copies in the backup folder ({@code backupRetentionDays}). Async only. */
    public void cleanUpBackups() {
        this.runs.cleanUpBackups();
    }

    /**
     * Takes over the last statuses of {@code previous} for the targets with the same key, so a change by command keeps
     * what the last check found ({@code /cyberente update info}, notices on join). Async only (may read files).
     */
    public void keepStatuses(Updater previous) {
        this.runs.keepStatuses(previous.runs);
    }

    /** The status of the last check of one target, if it was checked since the start. */
    public Optional<UpdateStatus> status(String key) {
        return this.runs.status(key);
    }

    Optional<UpdateTarget> target(String key) {
        return this.runs.target(key);
    }

    /** The keys for {@code /cyberente update install <key>}. */
    public List<String> targetKeys() {
        return List.copyOf(this.runs.targets.keySet());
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
        List<UpdateStatus> current = this.runs.currentStatuses();
        if (this.runs.targets.isEmpty()) {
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
        this.scheduler.runAsync(
                () -> this.output.reply(sender, UpdateReport.page(this.runs.currentStatuses(), page, plan())));
    }

    /** The hover with the plan: what is installed on its own, when the updater checks, the automatic restart. */
    MessageLine.Joined plan() {
        List<String> automatic = this.runs.targets.values().stream()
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
        this.runs.checkAll();
        List<UpdateReport.Installation> installed = this.runs.installAutomatically();
        // Like after an automatic check: autoRestart, if switched on
        if (this.pendingRestart.isPending()) this.autoRestart.restartNeeded();
        List<MessageLine> lines = new ArrayList<>(UpdateReport.status(this.runs.currentStatuses(), plan()));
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
        List<UpdateTarget> chosen = all
                ? List.copyOf(this.runs.targets.values())
                : target(key).stream().toList();
        if (chosen.isEmpty()) {
            this.output.now(sender, "updater.unknown-target", key, String.join(", ", targetKeys()));
            return;
        }
        this.output.now(
                sender,
                all ? "updater.installing-all" : "updater.installing",
                chosen.getFirst().name());
        this.scheduler.runAsync(() -> {
            Optional<List<MessageLine>> results = this.runs.checkAndInstall(chosen, all);
            // Empty: plugin disabled meanwhile, nobody to tell
            if (results.isEmpty()) return;
            this.output.reply(sender, UpdateReport.installResult(results.get(), this.pendingRestart.names()));
        });
    }
    // endregion

    // region Automatic runs
    /**
     * One automatic run (start or interval): check all targets, install the ones with
     * {@link UpdateTarget#autoUpdate()}, then tell the console and OPs. After the start every notice is reported,
     * later only versions that changed since the run before. Async only.
     */
    void runAutomatically(boolean startup) {
        if (isStopped()) return;
        Map<String, String> before = this.runs.availableVersions();
        this.runs.checkAll();
        List<UpdateReport.Installation> installed = this.runs.installAutomatically();
        List<UpdateStatus> results =
                startup ? this.runs.currentStatuses() : changedSince(this.runs.currentStatuses(), before);
        log(results);
        // Also asks again after a cancelled automatic restart
        if (this.pendingRestart.isPending()) this.autoRestart.restartNeeded();
        if (!this.notifyOps) return;
        this.output.toOps(UpdateReport.afterAutomaticRun(results, installed, this.pendingRestart.names(), plan()));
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
        if (isStopped() || !this.enabled || !this.notifyOps) return;
        List<MessageLine> lines = UpdateReport.onJoin(this.runs.currentStatuses(), this.pendingRestart.names(), plan());
        this.output.toPlayerLater(player, lines, JOIN_NOTICE_DELAY_TICKS);
    }
    // endregion

    // region Statuses
    /** The statuses whose available version differs from {@code before}. */
    static List<UpdateStatus> changedSince(List<UpdateStatus> results, Map<String, String> before) {
        return results.stream()
                .filter(status -> !Objects.equals(before.get(status.target().key()), status.available()))
                .toList();
    }
    // endregion
}
