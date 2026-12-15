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

/**
 * {@code autoRestart} in {@code updater.json}: whether the server restarts on its own after automatic installations
 * that need a restart. Two separate switches, both off by default; with both on an empty server restarts after
 * {@code emptyDelaySeconds}, otherwise after the countdown.
 *
 * @param emptyServer restart when no player is online
 * @param countdown restart after an announced countdown while players are online
 * @param countdownSeconds length of the countdown (1-3600)
 * @param emptyDelaySeconds how long the server has to stay empty before it restarts (0-3600)
 */
public record AutoRestartSettings(boolean emptyServer, boolean countdown, int countdownSeconds, int emptyDelaySeconds) {

    /** Default length of the countdown: three minutes (User, 2026-12-15). */
    public static final int DEFAULT_COUNTDOWN_SECONDS = 180;

    /** Default time the server has to stay empty: one minute (User, 2026-12-15). */
    public static final int DEFAULT_EMPTY_DELAY_SECONDS = 60;

    /** Both off (default). */
    public static final AutoRestartSettings OFF =
            new AutoRestartSettings(false, false, DEFAULT_COUNTDOWN_SECONDS, DEFAULT_EMPTY_DELAY_SECONDS);

    public AutoRestartSettings {
        if (countdownSeconds < Countdown.MIN_SECONDS || countdownSeconds > Countdown.MAX_SECONDS) {
            countdownSeconds = DEFAULT_COUNTDOWN_SECONDS;
        }
        if (emptyDelaySeconds < 0 || emptyDelaySeconds > Countdown.MAX_SECONDS) {
            emptyDelaySeconds = DEFAULT_EMPTY_DELAY_SECONDS;
        }
    }

    /** With the default {@code emptyDelaySeconds}. */
    public AutoRestartSettings(boolean emptyServer, boolean countdown, int countdownSeconds) {
        this(emptyServer, countdown, countdownSeconds, DEFAULT_EMPTY_DELAY_SECONDS);
    }

    /** True if one of the switches is on. */
    public boolean enabled() {
        return this.emptyServer || this.countdown;
    }
}
