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
package de.datenente.cyberente.listeners.chicken;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SummonMotionTest {

    static final double DELTA = 1e-9;

    @Test
    void neverTheSameStyleTwiceInARowButAllOfThemComeUp() {
        Random random = new Random(42);
        Set<Integer> seen = new HashSet<>();
        int last = -1;
        for (int i = 0; i < 200; i++) {
            int index = SummonMotion.otherIndex(6, last, random);
            assertTrue(index >= 0 && index < 6);
            assertNotEquals(last, index);
            seen.add(index);
            last = index;
        }
        assertEquals(6, seen.size());
        assertEquals(0, SummonMotion.otherIndex(1, 0, random));
    }

    @Test
    void motionsStartAndEndOnTheSpot() {
        for (SummonMotion motion : SummonMotion.values()) {
            assertEquals(0, motion.lift(0), DELTA, motion.name());
            assertEquals(0, motion.lift(1), DELTA, motion.name());
            assertEquals(0, motion.sideways(1)[0], DELTA, motion.name());
            assertEquals(0, motion.sideways(1)[1], DELTA, motion.name());
        }
        assertEquals(SummonMotion.WOBBLE_RADIUS, SummonMotion.WOBBLE.sideways(0)[0], DELTA);
        assertTrue(SummonMotion.BOUNCE.lift(1.0 / 12) > 0);
        assertEquals(0, SummonMotion.RISE.lift(0.5), DELTA);
    }
}
