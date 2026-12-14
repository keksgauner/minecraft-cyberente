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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CountdownTest {

    @Test
    void parsesSecondsInRange() {
        assertEquals(OptionalInt.of(45), Countdown.parseSeconds("45"));
        assertEquals(OptionalInt.of(1), Countdown.parseSeconds(" 1 "));
        assertEquals(OptionalInt.of(3600), Countdown.parseSeconds("3600"));
        for (String text : List.of("0", "-5", "3601", "abc", "", "1.5", "99999999999")) {
            assertTrue(Countdown.parseSeconds(text).isEmpty(), text);
        }
        assertTrue(Countdown.parseSeconds(null).isEmpty());
    }

    @Test
    void announcesMinutesTensAndTheLastSeconds() {
        List<Integer> announced = IntStream.rangeClosed(0, 130)
                .filter(Countdown::announces)
                .boxed()
                .toList();
        assertEquals(List.of(1, 2, 3, 4, 5, 10, 20, 30, 60, 120), announced);
        assertFalse(Countdown.announces(-1));
    }
}
