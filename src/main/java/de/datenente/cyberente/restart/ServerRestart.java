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
package de.datenente.cyberente.restart;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.Nullable;

/**
 * {@code /cyberente restart [seconds|cancel]}: a countdown on the global region scheduler with broadcasts, then a
 * restart or stop depending on {@link RestartMode}. One countdown at a time; it ends with the plugin (the
 * scheduler cancels it on disable). At the end it waits while {@link CriticalWork} runs (checked every second).
 * {@link AutoRestart} starts the same countdown with {@link #startAutomatically}.
 */
public final class ServerRestart {

    /** Permission for {@code /cyberente restart}. */
    public static final String PERMISSION = "cyberente.restart";

    static final long SECOND_TICKS = 20L;

    /** Relative script paths start in the server's working folder, like in Spigot; spigot.yml lies there too. */
    static final Path SERVER_FOLDER = Path.of("");

    static final String SPIGOT_CONFIG = "spigot.yml";

    final Logger logger;
    final TaskScheduler scheduler;
    final Messages messages;
    final RestartMode mode;
    final CriticalWork critical;
    /** Countdown of {@code /cyberente restart} without a number (config.json restart.countdownSeconds). */
    final int defaultSeconds;

    final Object lock = new Object();

    /** Told about {@code cancel}; returns true if it stopped a waiting automatic restart. */
    volatile BooleanSupplier cancelListener = () -> false;

    /** The countdown is over and waits for critical work (announced once). */
    boolean waitingForWork;

    @Nullable TaskHandle countdown;

    int remaining;
    /** Whether spigot.yml names an existing restart script; read async when the countdown starts. */
    volatile boolean scriptFound;

    public ServerRestart(
            Logger logger,
            TaskScheduler scheduler,
            Messages messages,
            RestartMode mode,
            int defaultSeconds,
            CriticalWork critical) {
        this.defaultSeconds = defaultSeconds;
        this.logger = logger;
        this.scheduler = scheduler;
        this.messages = messages;
        this.mode = mode;
        this.critical = critical;
    }

    /** Countdown of {@code /cyberente restart} without a number. */
    public int defaultSeconds() {
        return this.defaultSeconds;
    }

    /** Starts the countdown; refused while one is running. */
    public void start(CommandSender sender, int seconds) {
        if (!begin(seconds)) {
            this.messages.send(sender, "restart.already-running", this.remaining);
            return;
        }
        this.logger.info(sender.getName() + " started a server restart in " + seconds + " s (mode " + this.mode + ")");
        this.messages.send(sender, "restart.started", seconds);
        this.scheduler.runGlobal(() -> this.messages.broadcast("restart.countdown", seconds));
    }

    /**
     * The countdown of {@link AutoRestart}, announced with what was installed; false if a countdown runs already.
     */
    public boolean startAutomatically(int seconds, List<String> installed) {
        if (!begin(seconds)) return false;
        this.logger.info("Automatic server restart in " + seconds + " s (mode " + this.mode + ") for "
                + String.join(", ", installed));
        this.scheduler.runGlobal(
                () -> this.messages.broadcast("restart.auto-countdown", seconds, String.join(", ", installed)));
        return true;
    }

    /** Starts the timer; false if one runs. */
    boolean begin(int seconds) {
        synchronized (this.lock) {
            if (isRunning()) return false;
            this.remaining = seconds;
            this.waitingForWork = false;
            this.countdown = this.scheduler.runGlobalTimer(this::tick, SECOND_TICKS, SECOND_TICKS);
        }
        this.scheduler.runAsync(() -> this.scriptFound = RestartMode.scriptExists(
                RestartMode.restartScript(SERVER_FOLDER.resolve(SPIGOT_CONFIG)), SERVER_FOLDER));
        return true;
    }

    /** {@link AutoRestart} is told when a restart is cancelled. */
    void onCancel(BooleanSupplier listener) {
        this.cancelListener = listener;
    }

    public void cancel(CommandSender sender) {
        boolean wasRunning;
        synchronized (this.lock) {
            wasRunning = isRunning();
            if (wasRunning) {
                this.countdown.cancel();
                this.countdown = null;
            }
        }
        boolean wasWaiting = this.cancelListener.getAsBoolean();
        if (!wasRunning) {
            if (wasWaiting) {
                this.logger.info(sender.getName() + " cancelled the waiting automatic restart");
                this.messages.send(sender, "restart.auto-cancelled");
            } else {
                this.messages.send(sender, "restart.not-running");
            }
            return;
        }
        this.logger.info(sender.getName() + " cancelled the server restart");
        this.messages.send(sender, "restart.cancelled-by-you");
        this.scheduler.runGlobal(() -> this.messages.broadcast("restart.cancelled"));
    }

    /** A countdown runs (or waits for critical work). */
    public boolean isRunning() {
        synchronized (this.lock) {
            return this.countdown != null && !this.countdown.isCancelled();
        }
    }

    /** Every second on the global region. */
    void tick(TaskHandle handle) {
        Step step;
        int left;
        synchronized (this.lock) {
            if (!isRunning()) {
                // Cancelled while this run was already queued
                handle.cancel();
                return;
            }
            if (this.remaining > 0) this.remaining--;
            left = this.remaining;
            boolean firstWait = !this.waitingForWork;
            step = step(left, this.critical.isBusy(), firstWait);
            if (step == Step.WAIT_ANNOUNCE || step == Step.WAIT) this.waitingForWork = true;
            if (step == Step.FINISH) {
                handle.cancel();
                this.countdown = null;
            }
        }
        switch (step) {
            case ANNOUNCE -> this.messages.broadcast("restart.countdown", left);
            case WAIT_ANNOUNCE -> {
                this.logger.info("Server restart waits for: " + String.join(", ", this.critical.names()));
                this.messages.broadcast("restart.waiting");
            }
            case FINISH -> finish();
            case SILENT, WAIT -> {
                // nothing to say this second
            }
        }
    }

    /** What one second of the countdown does. */
    enum Step {
        SILENT,
        ANNOUNCE,
        /** Over, but critical work runs: first second, tell the players. */
        WAIT_ANNOUNCE,
        WAIT,
        FINISH
    }

    /** The step for {@code left} seconds; at zero it waits while critical work runs (never restarts during it). */
    static Step step(int left, boolean criticalWork, boolean firstWait) {
        if (left > 0) return Countdown.announces(left) ? Step.ANNOUNCE : Step.SILENT;
        if (criticalWork) return firstWait ? Step.WAIT_ANNOUNCE : Step.WAIT;
        return Step.FINISH;
    }

    /** Restart through the script or stop (global region). */
    void finish() {
        this.messages.broadcast("restart.now");
        boolean script = this.scriptFound;
        if (this.mode.usesRestartScript(script)) {
            this.logger.info("Restarting the server (mode " + this.mode + ", restart script found: " + script + ")");
            Bukkit.restart();
        } else {
            this.logger.info("Stopping the server (mode " + this.mode + ", restart script found: " + script + ")");
            Bukkit.shutdown();
        }
    }
}
