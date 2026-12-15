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

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * Restarts the server on its own after automatic installations that need a restart ({@code autoRestart} in
 * {@code updater.json}, both switches off by default). {@link AutoRestartSettings#emptyServer()}: restart once the
 * server has been empty for {@link AutoRestartSettings#emptyDelaySeconds()} (a player who joins meanwhile resets
 * it: then the countdown or waiting again); {@link AutoRestartSettings#countdown()}: announce a countdown while
 * players are online. The restart itself is a {@link ServerRestart} countdown, which waits for
 * {@link CriticalWork}. {@code /cyberente restart cancel} stops a waiting or running automatic restart until the
 * next automatic check asks again.
 *
 * <p>Threads: {@link #restartNeeded()} may be called from any thread; deciding and starting runs on the global
 * region ({@code runGlobal}, {@code runGlobalTimer}), so the online players are read there.
 */
public final class AutoRestart {

    /** While waiting (players online or the empty delay running): check every second. */
    static final long WAIT_CHECK_TICKS = ServerRestart.SECOND_TICKS;

    /** The countdown after the empty delay: nobody is online, so only the shortest one. */
    static final int EMPTY_SERVER_SECONDS = Countdown.MIN_SECONDS;

    /** What to do now. */
    enum Action {
        /** Nothing: switched off, nothing pending or a restart is already counting down. */
        NONE,
        /** Players are online and only {@code emptyServer} is on: check again later. */
        WAIT,
        /** Nobody online and {@code emptyServer} on, but not yet for {@code emptyDelaySeconds}: check again. */
        EMPTY_DELAY,
        /** Nobody online for {@code emptyDelaySeconds} and {@code emptyServer} on: restart. */
        RESTART_EMPTY,
        /** {@code countdown} on (players online, or nobody online without {@code emptyServer}): announce it. */
        COUNTDOWN
    }

    final Logger logger;
    final TaskScheduler scheduler;
    final ServerRestart restart;
    /** What waits for a restart (installed names); empty = nothing pending. */
    final Supplier<List<String>> pending;

    final IntSupplier onlinePlayers;

    final Object lock = new Object();

    volatile AutoRestartSettings settings;

    /** The check while waiting. */
    @Nullable TaskHandle waiting;

    /** Seconds the server has been empty while waiting; counted on the global region, reset with the wait. */
    volatile int emptySeconds;

    /** The last decision while waiting, to log only changes. */
    volatile @Nullable Action last;

    volatile boolean stopped;

    public AutoRestart(
            Logger logger,
            TaskScheduler scheduler,
            ServerRestart restart,
            AutoRestartSettings settings,
            Supplier<List<String>> pending,
            IntSupplier onlinePlayers) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.restart = restart;
        this.settings = settings;
        this.pending = pending;
        this.onlinePlayers = onlinePlayers;
        restart.onCancel(this::abandon);
    }

    /**
     * The decision, without server access.
     *
     * @param emptySeconds how long the server has been empty while waiting
     */
    static Action decide(
            AutoRestartSettings settings,
            boolean pending,
            int playersOnline,
            int emptySeconds,
            boolean restartRunning) {
        if (!settings.enabled() || !pending || restartRunning) return Action.NONE;
        if (playersOnline <= 0 && settings.emptyServer()) {
            return emptySeconds >= settings.emptyDelaySeconds() ? Action.RESTART_EMPTY : Action.EMPTY_DELAY;
        }
        if (settings.countdown()) return Action.COUNTDOWN;
        return Action.WAIT;
    }

    public AutoRestartSettings settings() {
        return this.settings;
    }

    /** New settings (command); switched off, a waiting restart stops, a running countdown stays. */
    public void update(AutoRestartSettings changed) {
        this.settings = changed;
        if (!changed.enabled()) {
            stopWaiting();
            return;
        }
        restartNeeded();
    }

    /** After an automatic installation: restarts now, later or not at all, depending on the settings. */
    public void restartNeeded() {
        if (this.stopped || !this.settings.enabled()) return;
        this.scheduler.runGlobal(this::evaluate);
    }

    /** Every second while waiting (global region): counts the empty seconds, then decides. */
    void tick() {
        if (this.onlinePlayers.getAsInt() > 0) {
            this.emptySeconds = 0;
        } else {
            this.emptySeconds = this.emptySeconds + 1;
        }
        evaluate();
    }

    /** Global region. */
    void evaluate() {
        if (this.stopped) return;
        List<String> names = this.pending.get();
        AutoRestartSettings current = this.settings;
        int players = this.onlinePlayers.getAsInt();
        if (players > 0) this.emptySeconds = 0;
        Action action = decide(current, !names.isEmpty(), players, this.emptySeconds, this.restart.isRunning());
        switch (action) {
            case NONE -> stopWaiting();
            case WAIT -> keepWaiting(action, "Auto restart: waiting until no player is online");
            case EMPTY_DELAY ->
                keepWaiting(
                        action,
                        "Auto restart: nobody online, restarting in " + current.emptyDelaySeconds()
                                + " s unless a player joins");
            case RESTART_EMPTY -> {
                stopWaiting();
                this.logger.info("Auto restart: nobody online for " + current.emptyDelaySeconds()
                        + " s, restarting for " + String.join(", ", names));
                this.restart.startAutomatically(EMPTY_SERVER_SECONDS, names);
            }
            case COUNTDOWN -> {
                stopWaiting();
                this.logger.info("Auto restart: countdown of " + current.countdownSeconds() + " s for "
                        + String.join(", ", names));
                this.restart.startAutomatically(current.countdownSeconds(), names);
            }
        }
    }

    /** Starts the check every second if it is not running; logs when the reason to wait changes. */
    void keepWaiting(Action action, String message) {
        if (this.last != action) {
            this.last = action;
            this.logger.info(message);
        }
        synchronized (this.lock) {
            if (this.waiting != null && !this.waiting.isCancelled()) return;
            this.waiting = this.scheduler.runGlobalTimer(handle -> tick(), WAIT_CHECK_TICKS, WAIT_CHECK_TICKS);
        }
    }

    void stopWaiting() {
        synchronized (this.lock) {
            if (this.waiting != null) this.waiting.cancel();
            this.waiting = null;
        }
        this.last = null;
        this.emptySeconds = 0;
    }

    /** {@code /cyberente restart cancel}: stops waiting; true if it was waiting. */
    boolean abandon() {
        synchronized (this.lock) {
            boolean wasWaiting = this.waiting != null && !this.waiting.isCancelled();
            stopWaiting();
            return wasWaiting;
        }
    }

    /** Plugin disable. */
    public void stop() {
        this.stopped = true;
        stopWaiting();
    }
}
