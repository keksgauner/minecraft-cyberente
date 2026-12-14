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

import java.util.OptionalInt;
import org.jspecify.annotations.Nullable;

/** Rules of the restart countdown: allowed lengths and when it is announced. */
public final class Countdown {

    /** Seconds without an argument. */
    public static final int DEFAULT_SECONDS = 30;

    /** Shortest countdown, so players see at least one message. */
    public static final int MIN_SECONDS = 1;

    /** Longest countdown: one hour. */
    public static final int MAX_SECONDS = 3600;

    /** The last seconds are announced one by one. */
    static final int LAST_SECONDS = 5;

    /** Up to this point every ten seconds are announced. */
    static final int TEN_SECOND_STEPS_FROM = 30;

    static final int TEN_SECONDS = 10;
    static final int MINUTE = 60;

    private Countdown() {}

    /** The seconds from the command; empty if not a number in range. */
    public static OptionalInt parseSeconds(@Nullable String text) {
        if (text == null) return OptionalInt.empty();
        try {
            int seconds = Integer.parseInt(text.trim());
            return seconds >= MIN_SECONDS && seconds <= MAX_SECONDS ? OptionalInt.of(seconds) : OptionalInt.empty();
        } catch (NumberFormatException ex) {
            // Not a number: the command answers with its usage
            return OptionalInt.empty();
        }
    }

    /** True if {@code remaining} seconds are broadcast: every minute, every ten seconds below 30, the last five. */
    public static boolean announces(int remaining) {
        if (remaining <= 0) return false;
        if (remaining <= LAST_SECONDS) return true;
        if (remaining <= TEN_SECOND_STEPS_FROM) return remaining % TEN_SECONDS == 0;
        return remaining % MINUTE == 0;
    }
}
