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
package de.datenente.cyberente.utils;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Times for player messages, German and always in the {@code Europe/Berlin} time zone. */
public final class TimeFormat {

    public static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZONE);
    static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm").withZone(ZONE);

    private TimeFormat() {}

    /** {@code 3 T 4 Std 12 Min}; zero parts are left out, at least {@code 0 Min}. */
    public static String minutes(long minutes) {
        long days = minutes / (24 * 60);
        long hours = minutes / 60 % 24;
        long rest = minutes % 60;
        List<String> parts = new ArrayList<>(3);
        if (days > 0) parts.add(days + " T");
        if (hours > 0) parts.add(hours + " Std");
        if (rest > 0 || parts.isEmpty()) parts.add(rest + " Min");
        return String.join(" ", parts);
    }

    /** A duration rounded down to minutes, see {@link #minutes(long)}. */
    public static String duration(Duration duration) {
        return minutes(Math.max(0, duration.toMinutes()));
    }

    /** {@code vor 2 Tagen}, {@code vor 3 Stunden}, {@code vor 5 Minuten}, {@code gerade eben}. */
    public static String ago(Instant time, Instant now) {
        Duration since = Duration.between(time, now);
        if (since.isNegative() || since.toMinutes() < 1) return "gerade eben";
        long days = since.toDays();
        if (days > 0) return "vor " + days + (days == 1 ? " Tag" : " Tagen");
        long hours = since.toHours();
        if (hours > 0) return "vor " + hours + (hours == 1 ? " Stunde" : " Stunden");
        long minutes = since.toMinutes();
        return "vor " + minutes + (minutes == 1 ? " Minute" : " Minuten");
    }

    /** {@code vor 2 Tagen (29.11.2026, 21:14)} */
    public static String agoWithDate(Instant time, Instant now) {
        return ago(time, now) + " (" + DATE_TIME.format(time) + ")";
    }

    /** {@code 29.11.2026} */
    public static String date(Instant time) {
        return DATE.format(time);
    }

    /** {@code 29.11.2026, 21:14} */
    public static String dateTime(Instant time) {
        return DATE_TIME.format(time);
    }
}
