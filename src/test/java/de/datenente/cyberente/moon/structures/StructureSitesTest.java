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
package de.datenente.cyberente.moon.structures;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.moon.terrain.MoonTerrain;
import org.junit.jupiter.api.Test;

class StructureSitesTest {

    static final long SEED = 42;

    @Test
    void theStationStaysFree() {
        MoonTerrain terrain = new MoonTerrain(SEED);
        for (int x = -StructureSites.CLEAR_CHUNKS; x <= StructureSites.CLEAR_CHUNKS; x++) {
            for (int z = -StructureSites.CLEAR_CHUNKS; z <= StructureSites.CLEAR_CHUNKS; z++) {
                assertFalse(StructureSites.allows(terrain, x, z), x + " " + z);
            }
        }
    }

    @Test
    void steepGroundStaysEmptyAndFlatGroundIsCommon() {
        MoonTerrain terrain = new MoonTerrain(SEED);
        int allowed = 0;
        int chunks = 0;
        for (int x = 20; x < 80; x++) {
            for (int z = 20; z < 80; z++) {
                chunks++;
                boolean flat = StructureSites.slope(terrain, x << 4, z << 4) <= StructureSites.MAX_SLOPE;
                assertTrue(StructureSites.allows(terrain, x, z) == flat, x + " " + z);
                if (flat) allowed++;
            }
        }
        assertTrue(allowed > chunks / 4 && allowed < chunks, "allowed " + allowed + " of " + chunks);
    }
}
