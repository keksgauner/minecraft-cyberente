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

import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * {@code autoRestart} in {@code updater.json}: whether and when the server restarts on its own after automatic
 * installations that need a restart.
 *
 * @param enabled restart on its own at all (default false)
 * @param when {@link When#EMPTY} or {@link When#COUNTDOWN}
 * @param countdownSeconds length of the announced countdown ({@link When#COUNTDOWN})
 */
public record AutoRestartSettings(boolean enabled, When when, int countdownSeconds) {

    /** Default length of the countdown: five minutes. */
    public static final int DEFAULT_COUNTDOWN_SECONDS = 300;

    /** Off (default). */
    public static final AutoRestartSettings OFF = new AutoRestartSettings(false, When.EMPTY, DEFAULT_COUNTDOWN_SECONDS);

    public AutoRestartSettings {
        if (countdownSeconds < Countdown.MIN_SECONDS || countdownSeconds > Countdown.MAX_SECONDS) {
            countdownSeconds = DEFAULT_COUNTDOWN_SECONDS;
        }
    }

    /** When the restart happens. */
    public enum When {
        /** Only when no player is online; nobody is kicked (default). */
        EMPTY,
        /** Right away if nobody is online, otherwise after a countdown with notices to the players. */
        COUNTDOWN;

        /** Empty for unknown values. */
        public static Optional<When> parse(@Nullable String text) {
            if (text == null) return Optional.empty();
            String wanted = text.trim().toUpperCase(Locale.ROOT);
            for (When when : values()) {
                if (when.name().equals(wanted)) return Optional.of(when);
            }
            return Optional.empty();
        }

        /** The value in the file. */
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The same settings switched on or off. */
    public AutoRestartSettings withEnabled(boolean on) {
        return new AutoRestartSettings(on, this.when, this.countdownSeconds);
    }
}
