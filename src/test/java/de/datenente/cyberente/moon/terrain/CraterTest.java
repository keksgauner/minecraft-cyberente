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
package de.datenente.cyberente.moon.terrain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CraterTest {

    static final Crater SMALL = new Crater(0, 0, 20);
    static final Crater LARGE = new Crater(0, 0, 80);

    @Test
    void aCraterIsABowlWithARaisedRimThatRunsOut() {
        assertEquals(-SMALL.depth(), SMALL.change(0, 0, 0), 1e-9);
        assertEquals(SMALL.rim(), SMALL.change(20, 0, 0), 1e-9);
        assertTrue(SMALL.change(26, 0, 0) > 0);
        assertTrue(SMALL.change(26, 0, 0) < SMALL.rim());
        assertEquals(0, SMALL.change(32, 0, 0), 1e-9);
        assertEquals(0, SMALL.change(500, 0, 0), 1e-9);
    }

    @Test
    void theSlopeIsContinuous() {
        for (Crater crater : List.of(SMALL, LARGE)) {
            double before = crater.change(0, 0, 0);
            for (int x = 1; x < crater.reach() + 5; x++) {
                double change = crater.change(x, 0, 0);
                assertTrue(Math.abs(change - before) <= 3, crater + " at " + x);
                before = change;
            }
        }
    }

    @Test
    void onlyBigCratersHaveACentralPeak() {
        assertTrue(LARGE.change(0, 0, 0) > LARGE.change(30, 0, 0));
        assertEquals(-LARGE.depth(), LARGE.change(30, 0, 0), 1e-9);
    }

    @Test
    void cratersAreFoundFromEveryChunkTheyTouch() {
        CraterField field = new CraterField(7, (x, z) -> 1.0);
        List<Crater> all = field.in(-2000, -2000, 2000, 2000);
        assertTrue(all.size() > 100, "craters: " + all.size());
        for (Crater crater : all.subList(0, 60)) {
            int edgeX = (int) (crater.x() + crater.reach() * 0.95);
            int z = (int) crater.z();
            assertTrue(field.in(edgeX, z, edgeX, z).contains(crater), crater.toString());
        }
    }

    @Test
    void noCraterTouchesTheStation() {
        CraterField field = new CraterField(7, (x, z) -> 1.0);
        int calm = CraterField.CALM_RADIUS;
        assertEquals(List.of(), field.in(-calm / 2, -calm / 2, calm / 2, calm / 2));
        assertFalse(field.in(-1500, -1500, 1500, 1500).isEmpty());
    }

    @Test
    void whereTheDensityIsZeroThereAreNoCraters() {
        assertEquals(List.of(), new CraterField(7, (x, z) -> 0.0).in(-3000, -3000, 3000, 3000));
    }
}
