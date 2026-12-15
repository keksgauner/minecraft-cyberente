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
 * {@code updater.json}, both switches off by default). {@link AutoRestartSettings#emptyServer()}: restart once no
 * player is online (checked every 30 seconds); {@link AutoRestartSettings#countdown()}: announce a countdown while
 * players are online. With both on an empty server restarts right away. The restart itself is a
 * {@link ServerRestart} countdown, which waits for {@link CriticalWork}. {@code /cyberente restart cancel} stops a
 * waiting or running automatic restart until the next automatic check asks again.
 *
 * <p>Threads: {@link #restartNeeded()} may be called from any thread; deciding and starting runs on the global
 * region ({@code runGlobal}, {@code runGlobalTimer}), so the online players are read there.
 */
public final class AutoRestart {

    /** While waiting for an empty server: check every 30 seconds. */
    static final long WAIT_CHECK_TICKS = 30L * ServerRestart.SECOND_TICKS;

    /** Short countdown when nobody is online, so a player who joins right then still sees it. */
    static final int EMPTY_SERVER_SECONDS = 10;

    /** What to do now. */
    enum Action {
        /** Nothing: switched off, nothing pending or a restart is already counting down. */
        NONE,
        /** Players are online and only {@code emptyServer} is on: check again later. */
        WAIT,
        /** Nobody online and {@code emptyServer} on: restart after a short countdown. */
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

    /** The check while waiting for an empty server. */
    @Nullable TaskHandle waiting;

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

    /** The decision, without server access. */
    static Action decide(AutoRestartSettings settings, boolean pending, int playersOnline, boolean restartRunning) {
        if (!settings.enabled() || !pending || restartRunning) return Action.NONE;
        if (playersOnline <= 0 && settings.emptyServer()) return Action.RESTART_EMPTY;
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

    /** Global region. */
    void evaluate() {
        if (this.stopped) return;
        List<String> names = this.pending.get();
        AutoRestartSettings current = this.settings;
        Action action = decide(current, !names.isEmpty(), this.onlinePlayers.getAsInt(), this.restart.isRunning());
        switch (action) {
            case NONE -> stopWaiting();
            case WAIT -> waitForEmptyServer();
            case RESTART_EMPTY -> {
                stopWaiting();
                this.logger.info("Auto restart: nobody online, restarting for " + String.join(", ", names));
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

    void waitForEmptyServer() {
        synchronized (this.lock) {
            if (this.waiting != null && !this.waiting.isCancelled()) return;
            this.logger.info("Auto restart: waiting until no player is online");
            this.waiting = this.scheduler.runGlobalTimer(handle -> evaluate(), WAIT_CHECK_TICKS, WAIT_CHECK_TICKS);
        }
    }

    void stopWaiting() {
        synchronized (this.lock) {
            if (this.waiting != null) this.waiting.cancel();
            this.waiting = null;
        }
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
