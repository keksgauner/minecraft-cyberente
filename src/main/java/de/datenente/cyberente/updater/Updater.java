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
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Auto updater for the plugin and CyberEnte-Extended over GitHub releases (ADR-025). Checks shortly after the
 * start and then periodically on the async scheduler, downloads compatible updates (same major version) into
 * Paper's update folder and tells OPs about pending updates. Never restarts the server.
 *
 * <p>Threads: HTTP and file I/O only in async tasks; one run at a time ({@link #lock}). Messages to players go
 * through {@link TaskScheduler#runOn}, to the console through the global scheduler.
 */
public final class Updater {

    /** Permission for {@code /cyberente update} and the update notices. */
    public static final String PERMISSION = "cyberente.update";

    /** First check after the start, once the server is up. */
    static final Duration START_DELAY = Duration.ofMinutes(1);

    /** Notices on join come after the join messages. */
    static final long JOIN_NOTICE_DELAY_TICKS = 60L;

    final Logger logger;
    final TaskScheduler scheduler;
    final Messages messages;
    final UpdateHttp http;
    final UpdateClient client;
    final List<UpdateTarget> targets;
    final UpdaterSettings settings;

    /** Last status per plugin name. */
    final Map<String, UpdateStatus> statuses = new ConcurrentHashMap<>();
    /** Notices already sent after a periodic check, so OPs get each one once (on join they get all again). */
    final Set<UpdateStatus.Line> announced = ConcurrentHashMap.newKeySet();
    /** Periodic and manual runs never overlap. */
    final Object lock = new Object();

    volatile boolean stopped;
    volatile TaskHandle timer = TaskHandle.NONE;

    public Updater(
            Logger logger,
            TaskScheduler scheduler,
            Messages messages,
            UpdateHttp http,
            Path updateFolder,
            Path backupFolder,
            List<UpdateTarget> targets,
            UpdaterSettings settings) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.messages = messages;
        this.http = http;
        this.client = new UpdateClient(logger, http, updateFolder, backupFolder, () -> this.stopped);
        this.targets = List.copyOf(targets);
        this.settings = settings;
        for (UpdateTarget target : this.targets) {
            this.statuses.put(target.name(), UpdateStatus.initial(target));
        }
    }

    // region Lifecycle
    /** Starts the periodic check (first run after {@link #START_DELAY}). */
    public void start() {
        if (this.targets.isEmpty()) {
            this.logger.warning("Updater: no plugin with a readable version, nothing to check");
            return;
        }
        this.timer = this.scheduler.runAsyncTimer(
                handle -> {
                    if (this.stopped) {
                        handle.cancel();
                        return;
                    }
                    run(null, this.settings.autoDownload());
                },
                START_DELAY,
                this.settings.interval());
    }

    /** Stops the timer and running downloads; afterwards nothing is checked, moved or sent (ADR-007). */
    public void stop() {
        this.stopped = true;
        this.timer.cancel();
        this.http.close();
    }
    // endregion

    // region Commands
    /** {@code /cyberente update [check]}: checks now and answers with the status, downloads nothing. */
    public void check(CommandSender sender) {
        runFor(sender, "updater.checking", false);
    }

    /** {@code /cyberente update install}: checks now and downloads compatible updates, even without autoDownload. */
    public void install(CommandSender sender) {
        runFor(sender, "updater.downloading", true);
    }

    void runFor(CommandSender sender, String key, boolean download) {
        if (this.targets.isEmpty()) {
            this.messages.send(sender, "updater.no-targets");
            return;
        }
        this.messages.send(sender, key);
        this.scheduler.runAsync(() -> run(sender, download));
    }
    // endregion

    // region Check and download
    /** One run over all plugins; answers the sender or, for the periodic run, notifies the OPs. Async only. */
    void run(@Nullable CommandSender sender, boolean download) {
        List<UpdateStatus> results = new ArrayList<>();
        synchronized (this.lock) {
            for (UpdateTarget target : this.targets) {
                if (this.stopped) return;
                UpdateStatus status = refresh(this.statuses.get(target.name()), download);
                this.statuses.put(target.name(), status);
                results.add(status);
            }
        }
        if (this.stopped) return;
        if (sender != null) {
            report(sender, results);
        } else {
            announce(results);
        }
    }

    UpdateStatus refresh(UpdateStatus previous, boolean download) {
        UpdateTarget target = previous.target();
        UpdateCandidates candidates;
        try {
            candidates = this.client.check(target);
        } catch (IOException ex) {
            // After stop() the HTTP client is shut down on purpose
            if (!this.stopped) this.logger.log(Level.WARNING, "Update check for " + target.name() + " failed", ex);
            return new UpdateStatus(
                    target, previous.candidates(), previous.downloaded(), UpdateStatus.Problem.CHECK_FAILED);
        }
        UpdateStatus checked = new UpdateStatus(target, candidates, previous.downloaded(), null);
        Release release = candidates.compatible();
        if (!download || release == null || checked.isDownloaded()) return checked;
        InstallOutcome outcome = download(target, release);
        Version downloaded = outcome.downloaded() != null ? outcome.downloaded() : previous.downloaded();
        return new UpdateStatus(target, candidates, downloaded, outcome.problem());
    }

    /** Downloads the release: the version now in the update folder, or the problem. */
    InstallOutcome download(UpdateTarget target, Release release) {
        UpdateClient.InstallResult result;
        try {
            result = this.client.install(target, release);
        } catch (IOException ex) {
            if (!this.stopped) {
                this.logger.log(Level.WARNING, "Download of " + target.name() + " " + release.tag() + " failed", ex);
            }
            return new InstallOutcome(null, UpdateStatus.Problem.DOWNLOAD_FAILED);
        }
        return switch (result) {
            case INSTALLED, ALREADY_PRESENT -> {
                this.logger.info(target.name() + " " + release.tag()
                        + " is in the update folder and becomes active after the next restart");
                yield new InstallOutcome(release.version().orElse(null), null);
            }
            case NO_CHECKSUM -> {
                this.logger.warning(target.name() + " " + release.tag() + ": no SHA-256 checksum, not installed");
                yield new InstallOutcome(null, UpdateStatus.Problem.NO_CHECKSUM);
            }
            case CHECKSUM_MISMATCH -> new InstallOutcome(null, UpdateStatus.Problem.CHECKSUM_MISMATCH);
            case STOPPED -> new InstallOutcome(null, null);
        };
    }

    /** Result of a download: the version now in the update folder, or the problem. */
    record InstallOutcome(@Nullable Version downloaded, UpdateStatus.@Nullable Problem problem) {}
    // endregion

    // region Messages
    void report(CommandSender sender, List<UpdateStatus> results) {
        List<UpdateStatus.Line> lines = new ArrayList<>();
        for (UpdateStatus status : results) lines.addAll(status.report());
        reply(sender, () -> {
            this.messages.send(sender, "updater.header");
            send(sender, lines);
        });
    }

    /** After a periodic check: new notices to the log and, if enabled, to the online OPs. */
    void announce(List<UpdateStatus> results) {
        List<UpdateStatus.Line> fresh = new ArrayList<>();
        for (UpdateStatus status : results) {
            for (UpdateStatus.Line line : status.notices()) {
                if (this.announced.add(line)) fresh.add(line);
            }
        }
        if (fresh.isEmpty()) return;
        for (UpdateStatus.Line line : fresh) {
            this.logger.info("Updater: " + line.key() + " " + line.values());
        }
        if (!this.settings.notifyOps()) return;
        this.scheduler.runGlobal(() -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                this.scheduler.runOn(player, () -> sendIfAllowed(player, fresh), null);
            }
        });
    }

    /** On join: all pending notices for OPs, a moment after the join messages. */
    public void notifyJoin(Player player) {
        if (!this.settings.notifyOps() || this.stopped) return;
        List<UpdateStatus.Line> lines = new ArrayList<>();
        for (UpdateTarget target : this.targets)
            lines.addAll(this.statuses.get(target.name()).notices());
        if (lines.isEmpty()) return;
        this.scheduler.runOnLater(player, () -> sendIfAllowed(player, lines), null, JOIN_NOTICE_DELAY_TICKS);
    }

    void sendIfAllowed(Player player, List<UpdateStatus.Line> lines) {
        if (this.stopped || !player.hasPermission(PERMISSION)) return;
        send(player, lines);
    }

    void send(CommandSender receiver, List<UpdateStatus.Line> lines) {
        for (UpdateStatus.Line line : lines) {
            this.messages.send(receiver, line.key(), line.values().toArray());
        }
    }

    /** Runs {@code task} where the sender may be messaged: a player's own thread, else the global region. */
    void reply(CommandSender sender, Runnable task) {
        if (this.stopped) return;
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, task, null);
        } else {
            this.scheduler.runGlobal(task);
        }
    }
    // endregion
}
