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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TimeFormatTest {

    static final Instant NOW = Instant.parse("2026-11-30T20:00:00Z");

    @Test
    void minutes() {
        assertEquals("0 Min", TimeFormat.minutes(0));
        assertEquals("59 Min", TimeFormat.minutes(59));
        assertEquals("1 Std", TimeFormat.minutes(60));
        assertEquals("3 T 4 Std 12 Min", TimeFormat.minutes(3 * 1440 + 4 * 60 + 12));
        assertEquals("1 T 5 Min", TimeFormat.minutes(1440 + 5));
        assertEquals("1 Std 20 Min", TimeFormat.duration(Duration.ofSeconds(80 * 60 + 59)));
    }

    @Test
    void ago() {
        assertEquals("gerade eben", TimeFormat.ago(NOW.minusSeconds(30), NOW));
        assertEquals("gerade eben", TimeFormat.ago(NOW.plusSeconds(30), NOW));
        assertEquals("vor 1 Minute", TimeFormat.ago(NOW.minusSeconds(60), NOW));
        assertEquals("vor 5 Minuten", TimeFormat.ago(NOW.minusSeconds(300), NOW));
        assertEquals("vor 1 Stunde", TimeFormat.ago(NOW.minus(Duration.ofMinutes(61)), NOW));
        assertEquals("vor 1 Tag", TimeFormat.ago(NOW.minus(Duration.ofHours(30)), NOW));
        assertEquals("vor 2 Tagen", TimeFormat.ago(NOW.minus(Duration.ofDays(2)), NOW));
    }

    @Test
    void datesInBerlinTime() {
        // 20:14 UTC in winter = 21:14 in Berlin
        Instant time = Instant.parse("2026-11-29T20:14:00Z");
        assertEquals("29.11.2026, 21:14", TimeFormat.dateTime(time));
        assertEquals("vor 23 Stunden (29.11.2026, 21:14)", TimeFormat.agoWithDate(time, NOW));
        assertEquals("29.11.2026", TimeFormat.date(time));
    }
}
