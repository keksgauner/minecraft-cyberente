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
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.Nullable;

/**
 * {@code /cyberente restart [seconds|cancel]}: a countdown on the global region scheduler with broadcasts, then a
 * restart or stop depending on {@link RestartMode}. One countdown at a time; it ends with the plugin (the
 * scheduler cancels it on disable).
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

    final Object lock = new Object();

    @Nullable TaskHandle countdown;

    int remaining;
    /** Whether spigot.yml names an existing restart script; read async when the countdown starts. */
    volatile boolean scriptFound;

    public ServerRestart(Logger logger, TaskScheduler scheduler, Messages messages, RestartMode mode) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.messages = messages;
        this.mode = mode;
    }

    /** Starts the countdown; refused while one is running. */
    public void start(CommandSender sender, int seconds) {
        synchronized (this.lock) {
            if (isRunning()) {
                this.messages.send(sender, "restart.already-running", this.remaining);
                return;
            }
            this.remaining = seconds;
            this.countdown = this.scheduler.runGlobalTimer(this::tick, SECOND_TICKS, SECOND_TICKS);
        }
        this.scheduler.runAsync(() -> this.scriptFound = RestartMode.scriptExists(
                RestartMode.restartScript(SERVER_FOLDER.resolve(SPIGOT_CONFIG)), SERVER_FOLDER));
        this.logger.info(sender.getName() + " started a server restart in " + seconds + " s (mode " + this.mode + ")");
        this.messages.send(sender, "restart.started", seconds);
        this.scheduler.runGlobal(() -> this.messages.broadcast("restart.countdown", seconds));
    }

    public void cancel(CommandSender sender) {
        synchronized (this.lock) {
            if (!isRunning()) {
                this.messages.send(sender, "restart.not-running");
                return;
            }
            this.countdown.cancel();
            this.countdown = null;
        }
        this.logger.info(sender.getName() + " cancelled the server restart");
        this.messages.send(sender, "restart.cancelled-by-you");
        this.scheduler.runGlobal(() -> this.messages.broadcast("restart.cancelled"));
    }

    boolean isRunning() {
        return this.countdown != null && !this.countdown.isCancelled();
    }

    /** Every second on the global region. */
    void tick(TaskHandle handle) {
        int left;
        synchronized (this.lock) {
            if (!isRunning()) {
                // Cancelled while this run was already queued
                handle.cancel();
                return;
            }
            this.remaining--;
            left = this.remaining;
            if (left <= 0) {
                handle.cancel();
                this.countdown = null;
            }
        }
        if (left <= 0) {
            finish();
        } else if (Countdown.announces(left)) {
            this.messages.broadcast("restart.countdown", left);
        }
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
