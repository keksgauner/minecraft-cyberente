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
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Updater for CyberEnte, CyberEnte-Extended, other plugins from {@code updater.json} and the resource pack
 * (ADR-025, ADR-026, ADR-027). With {@code checkOnStart} it checks on the plugin start, with
 * {@code checkIntervalMinutes} above 0 also every
 * {@code checkIntervalMinutes} on the async scheduler and tells the console and OPs about new versions. Installs on
 * {@code /cyberente update install <target|all>} and, after a check, the targets with
 * {@link UpdateTarget#autoUpdate()} (default: only the resource pack). Never restarts the server; after an
 * installation OPs get a restart notice on every join ({@link PendingRestart}).
 *
 * <p>Threads: HTTP and file I/O only in async tasks; one run at a time ({@link #lock}). Messages to players go
 * through {@link TaskScheduler#runOn}, to the console through the global scheduler.
 */
public final class Updater {

    /** Permission for {@code /cyberente update} and the update notices. */
    public static final String PERMISSION = "cyberente.update";

    /** {@code /cyberente update install all}. */
    public static final String ALL = "all";

    /** Shown when no target is installed automatically. */
    static final String NONE = "-";

    static final long MINUTES_PER_HOUR = 60L;

    /** Notices on join come after the join messages. */
    static final long JOIN_NOTICE_DELAY_TICKS = 60L;

    final Logger logger;
    final TaskScheduler scheduler;
    final Messages messages;
    final UpdateHttp http;
    final FileInstaller installer;
    final PendingRestart pendingRestart;
    final LastCheckStore lastCheck;
    /** The whole updater; off = commands only answer that it is off. */
    final boolean enabled;

    final boolean notifyOps;
    /** Automatic checks (start and periodic); false = only {@code /cyberente update}. */
    final boolean checkOnStart;
    /** Time between checks after the start; zero = no periodic check. */
    final Duration checkInterval;
    /** Targets by key, in the order of the overview. */
    final Map<String, UpdateTarget> targets = new LinkedHashMap<>();

    /** Last status per target key; set by the async runs. */
    final Map<String, UpdateStatus> statuses = new ConcurrentHashMap<>();
    /** The startup check and manual runs never overlap. */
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
            UpdaterSettings settings) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.messages = messages;
        this.http = http;
        this.installer = installer;
        this.pendingRestart = pendingRestart;
        this.lastCheck = lastCheck;
        this.enabled = settings.enabled();
        this.notifyOps = settings.notifyOps();
        this.checkOnStart = settings.checkOnStart();
        this.checkInterval = settings.checkInterval();
        for (UpdateTarget target : targets) this.targets.putIfAbsent(target.key(), target);
    }

    // region Lifecycle
    /**
     * With {@link #checkOnStart}: checks in the background on the plugin start (unless the last check is less than
     * {@link #checkInterval} ago, see {@link #firstCheckDelay}). With a positive {@link #checkInterval} also every
     * {@link #checkInterval} (without {@code checkOnStart} first after a full interval). Installs the targets with
     * {@link UpdateTarget#autoUpdate()} on its own after each of these checks.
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
        Duration delay = this.checkInterval;
        if (this.checkOnStart) {
            Optional<Instant> last = this.lastCheck.lastCheck();
            Duration wait = firstCheckDelay(last, Instant.now(), this.checkInterval);
            if (wait.isZero()) {
                this.scheduler.runAsync(() -> run(true));
            } else {
                this.logger.info("Updater: last check at " + last.orElseThrow() + ", next check in " + wait.toMinutes()
                        + " min");
                delay = wait;
            }
        }
        if (periodic) {
            this.timer = this.scheduler.runAsyncTimer(
                    handle -> {
                        if (this.stopped) {
                            handle.cancel();
                            return;
                        }
                        run(false);
                    },
                    delay,
                    this.checkInterval);
        }
    }

    /** Stops running checks and downloads; afterwards nothing is checked, moved or sent (ADR-007). */
    public void stop() {
        this.stopped = true;
        TaskHandle running = this.timer;
        if (running != null) running.cancel();
        this.installer.stop();
        this.http.close();
    }

    /** The keys for {@code /cyberente update install <key>}. */
    public List<String> targetKeys() {
        return List.copyOf(this.targets.keySet());
    }
    // endregion

    // region Commands
    /** {@code /cyberente update [check]}: checks now and answers with the overview, installs nothing. */
    public void check(CommandSender sender) {
        if (!this.enabled) {
            this.messages.send(sender, "updater.disabled");
            return;
        }
        this.messages.send(sender, "updater.checking");
        this.scheduler.runAsync(() -> {
            List<UpdateStatus> results = checkAll();
            if (this.stopped) return;
            List<MessageLine> lines = new ArrayList<>();
            for (UpdateStatus status : results) {
                lines.add(status.row());
                lines.addAll(status.target().details(status.candidates()));
            }
            lines.add(autoLine());
            lines.add(MessageLine.of("updater.footer"));
            reply(sender, MessageLine.of("updater.header"), lines);
        });
    }

    /** What the updater installs on its own and how often it checks. */
    MessageLine autoLine() {
        List<String> automatic = this.targets.values().stream()
                .filter(UpdateTarget::autoUpdate)
                .map(UpdateTarget::autoUpdateText)
                .toList();
        String targets = automatic.isEmpty() ? NONE : String.join(", ", automatic);
        return MessageLine.of("updater.auto", targets, schedule(this.checkOnStart, this.checkInterval));
    }

    /** When the updater checks on its own. */
    static MessageLine schedule(boolean checkOnStart, Duration checkInterval) {
        boolean periodic = checkInterval.isPositive();
        if (checkOnStart && periodic) {
            return MessageLine.of("updater.schedule.start-and-interval", intervalText(checkInterval));
        }
        if (checkOnStart) return MessageLine.of("updater.schedule.start");
        if (periodic) return MessageLine.of("updater.schedule.interval", intervalText(checkInterval));
        return MessageLine.of("updater.schedule.off");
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

    /** {@code 8 h}, {@code 90 min}. */
    static String intervalText(Duration interval) {
        long minutes = interval.toMinutes();
        return minutes % MINUTES_PER_HOUR == 0 ? minutes / MINUTES_PER_HOUR + " h" : minutes + " min";
    }

    /** {@code /cyberente update install <key|all>}: checks the target(s) and installs compatible updates. */
    public void install(CommandSender sender, String key) {
        if (!this.enabled) {
            this.messages.send(sender, "updater.disabled");
            return;
        }
        String wanted = key.toLowerCase(Locale.ROOT);
        List<UpdateTarget> chosen = ALL.equals(wanted)
                ? List.copyOf(this.targets.values())
                : Optional.ofNullable(this.targets.get(wanted)).stream().toList();
        if (chosen.isEmpty()) {
            this.messages.send(sender, "updater.unknown-target", key, String.join(", ", targetKeys()));
            return;
        }
        this.messages.send(sender, "updater.installing");
        boolean all = ALL.equals(wanted);
        this.scheduler.runAsync(() -> {
            List<MessageLine> lines = new ArrayList<>();
            synchronized (this.lock) {
                for (UpdateTarget target : chosen) {
                    if (this.stopped) return;
                    lines.addAll(installOne(target, all));
                }
            }
            if (lines.isEmpty()) lines.add(MessageLine.of("updater.install.nothing-all"));
            if (this.pendingRestart.isPending()) lines.add(restartNotice());
            reply(sender, MessageLine.of("updater.header"), lines);
        });
    }
    // endregion

    // region Check and install
    /**
     * One automatic run: check all targets, install the ones with {@link UpdateTarget#autoUpdate()}, then tell the
     * console and OPs. On later runs only versions that changed since the last run are reported again. Async only.
     */
    void run(boolean startup) {
        if (this.stopped) return;
        Map<String, String> before = availableVersions();
        checkAll();
        List<MessageLine> installed = autoUpdate();
        List<UpdateStatus> results = currentStatuses();
        announce(startup ? results : changedSince(results, before), installed);
    }

    /** Installs the installable targets with {@code autoUpdate}; the lines of what happened. */
    List<MessageLine> autoUpdate() {
        List<MessageLine> lines = new ArrayList<>();
        synchronized (this.lock) {
            for (UpdateTarget target : this.targets.values()) {
                if (this.stopped) return List.of();
                UpdateStatus status = this.statuses.get(target.key());
                if (status == null || status.state() != UpdateStatus.State.INSTALLABLE || !target.autoUpdate()) {
                    continue;
                }
                lines.addAll(install(target, status, status.candidates().compatible(), true));
            }
        }
        return lines;
    }

    /** The last status of every target, in the order of the overview. */
    List<UpdateStatus> currentStatuses() {
        List<UpdateStatus> results = new ArrayList<>();
        for (String key : this.targets.keySet()) {
            UpdateStatus status = this.statuses.get(key);
            if (status != null) results.add(status);
        }
        return results;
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
        return results;
    }

    /** Writes the time of the check; a failure only costs an extra check after the next restart. */
    void rememberCheck() {
        try {
            this.lastCheck.checked(Instant.now());
        } catch (RuntimeException ex) {
            this.logger.log(Level.WARNING, "Updater: could not save the time of the check", ex);
        }
    }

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

    /**
     * Checks one target and installs its compatible update. With {@code quiet} (install all), targets without
     * anything to install give no line.
     */
    List<MessageLine> installOne(UpdateTarget target, boolean quiet) {
        UpdateStatus status = check(target);
        String name = target.name();
        Candidate compatible = status.candidates().compatible();
        UpdateStatus.State state = status.state();
        return switch (state) {
            case CHECK_FAILED -> List.of(MessageLine.of("updater.install.check-failed", name));
            case INSTALLABLE -> install(target, status, compatible, false);
            case READY -> List.of(MessageLine.of("updater.install.already", name, status.available()));
            case NO_CHECKSUM -> List.of(MessageLine.of("updater.install.no-checksum", name, status.available()));
            case MAJOR_ONLY, NOT_COMPARABLE ->
                List.of(MessageLine.of("updater.install.manual", name, status.available()));
            case MANUAL -> quiet ? List.of() : List.of(MessageLine.of("updater.install.manual", name, "-"));
            case UP_TO_DATE, NOT_CHECKED ->
                quiet
                        ? List.of()
                        : List.of(MessageLine.of(
                                "updater.install.up-to-date",
                                name,
                                status.installed().text()));
        };
    }

    /** Installs {@code candidate}; {@code automatic} installs only the parts {@code autoUpdate} covers. */
    List<MessageLine> install(
            UpdateTarget target, UpdateStatus status, @Nullable Candidate candidate, boolean automatic) {
        if (candidate == null) return List.of();
        String name = target.name();
        String version = candidate.versionText();
        InstallOutcome outcome;
        try {
            outcome = automatic ? target.installAutomatically(candidate) : target.install(candidate);
        } catch (IOException | RuntimeException ex) {
            if (!this.stopped) this.logger.log(Level.WARNING, "Installing " + name + " " + version + " failed", ex);
            return List.of(MessageLine.of("updater.install.failed", name, version));
        }
        List<MessageLine> lines = new ArrayList<>();
        switch (outcome.result()) {
            case INSTALLED, ALREADY_PRESENT -> {
                this.logger.info(name + " " + version + " installed"
                        + (outcome.restartNeeded() ? ", active after the next restart" : ""));
                this.statuses.put(target.key(), status.installed(version));
                if (outcome.restartNeeded()) this.pendingRestart.add(name);
                lines.add(MessageLine.of("updater.install.done", name, version));
            }
            case NO_CHECKSUM -> lines.add(MessageLine.of("updater.install.no-checksum", name, version));
            case CHECKSUM_MISMATCH -> lines.add(MessageLine.of("updater.install.checksum-mismatch", name, version));
            case STOPPED -> {
                // Plugin disabled meanwhile: nothing was moved, nobody to tell
            }
        }
        lines.addAll(outcome.notes());
        return lines;
    }
    // endregion

    // region Messages
    /**
     * After an automatic run: notices and automatic installations to the log and, if enabled, to the OPs already
     * online.
     */
    void announce(List<UpdateStatus> results, List<MessageLine> installed) {
        List<MessageLine> rows = new ArrayList<>();
        for (UpdateStatus status : results) {
            status.notice().ifPresent(rows::add);
            if (status.state() != UpdateStatus.State.UP_TO_DATE) {
                this.logger.info("Updater: " + status.target().name() + " "
                        + status.installed().text() + " -> " + status.available() + " ("
                        + status.target().source().describe() + "): " + status.state());
            }
        }
        List<MessageLine> notices = new ArrayList<>(rows.isEmpty() ? List.of() : withHeader(rows));
        if (!installed.isEmpty()) {
            notices.add(MessageLine.of("updater.auto.installed-header"));
            notices.addAll(installed);
            if (this.pendingRestart.isPending()) notices.add(restartNotice());
        }
        if (notices.isEmpty() || !this.notifyOps || this.stopped) return;
        this.scheduler.runGlobal(() -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.scheduler.runOn(player, () -> sendIfAllowed(player, notices), null);
            }
        });
    }

    /** On join, for OPs: the restart notice and (with {@code notify}) pending updates. */
    public void notifyJoin(Player player) {
        // notify false: everything only in the console
        if (this.stopped || !this.enabled || !this.notifyOps) return;
        List<MessageLine> rows = new ArrayList<>();
        for (String key : this.targets.keySet()) {
            UpdateStatus status = this.statuses.get(key);
            if (status != null) status.notice().ifPresent(rows::add);
        }
        List<MessageLine> lines = new ArrayList<>(rows.isEmpty() ? List.of() : withHeader(rows));
        if (this.pendingRestart.isPending()) lines.add(restartNotice());
        if (lines.isEmpty()) return;
        this.scheduler.runOnLater(player, () -> sendIfAllowed(player, lines), null, JOIN_NOTICE_DELAY_TICKS);
    }

    /** Notice rows between their header and the install hint. */
    static List<MessageLine> withHeader(List<MessageLine> rows) {
        List<MessageLine> lines = new ArrayList<>();
        lines.add(MessageLine.of("updater.notice-header"));
        lines.addAll(rows);
        lines.add(MessageLine.of("updater.footer"));
        return lines;
    }

    MessageLine restartNotice() {
        return MessageLine.of("updater.restart-pending", String.join(", ", this.pendingRestart.names()));
    }

    void sendIfAllowed(Player player, List<MessageLine> lines) {
        if (this.stopped || !player.hasPermission(PERMISSION)) return;
        send(player, lines);
    }

    void send(CommandSender receiver, List<MessageLine> lines) {
        for (MessageLine line : lines) receiver.sendMessage(this.messages.text(line.key(), values(line)));
    }

    /** Values of a line; nested lines become components. */
    Object[] values(MessageLine line) {
        return line.values().stream()
                .map(value ->
                        value instanceof MessageLine nested ? this.messages.text(nested.key(), values(nested)) : value)
                .toArray();
    }

    /** Sends the lines where the sender may be messaged: a player's own thread, else the global region. */
    void reply(CommandSender sender, MessageLine header, List<MessageLine> lines) {
        if (this.stopped) return;
        List<MessageLine> all = new ArrayList<>();
        all.add(header);
        all.addAll(lines);
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, () -> send(player, all), null);
        } else {
            this.scheduler.runGlobal(() -> send(sender, all));
        }
    }
    // endregion
}
