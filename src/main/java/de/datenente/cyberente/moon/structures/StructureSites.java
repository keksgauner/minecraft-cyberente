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

import de.datenente.cyberente.moon.terrain.MoonTerrain;

/**
 * Where the structures of the datapack ({@code src/main/resources/moon-datapack}) may stand. The datapack decides which
 * structure it is and how far they are apart; it cannot keep the station free or leave out steep ground.
 */
public final class StructureSites {

    /** Chunks around the origin without structures, the station stands there. */
    static final int CLEAR_CHUNKS = 10;

    /** The ground below a structure may differ by at most this much; steeper places stay empty. */
    static final int MAX_SLOPE = 7;

    /**
     * A template starts at the corner of its chunk and is turned at random around it: with at most 17 blocks edge it
     * reaches this far to every side.
     */
    static final int REACH = 16;

    private StructureSites() {}

    /** Whether a structure may start in this chunk. */
    public static boolean allows(MoonTerrain terrain, int chunkX, int chunkZ) {
        if (Math.abs(chunkX) <= CLEAR_CHUNKS && Math.abs(chunkZ) <= CLEAR_CHUNKS) return false;
        return slope(terrain, chunkX << 4, chunkZ << 4) <= MAX_SLOPE;
    }

    /** The difference in height around a place, as far as a structure can reach. */
    static int slope(MoonTerrain terrain, int x, int z) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int dx = -REACH; dx <= REACH; dx += REACH) {
            for (int dz = -REACH; dz <= REACH; dz += REACH) {
                int height = terrain.column(x + dx, z + dz).height();
                lowest = Math.min(lowest, height);
                highest = Math.max(highest, height);
            }
        }
        return highest - lowest;
    }
}
