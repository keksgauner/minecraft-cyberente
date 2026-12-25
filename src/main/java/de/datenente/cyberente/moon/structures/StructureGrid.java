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

import java.util.SplittableRandom;

/** Decides which chunks get a structure: one place per cell of a coarse grid, only from the seed. */
final class StructureGrid {

    /** Edge of a cell in chunks. */
    static final int CELL = 14;

    static final double CHANCE = 0.8;

    /** Chunks around the origin without structures, the station stands there. */
    static final int CLEAR_CHUNKS = 10;

    private static final long X_PRIME = 0x9E3779B97F4A7C15L;
    private static final long Z_PRIME = 0xC2B2AE3D27D4EB4FL;

    private StructureGrid() {}

    static boolean hasStructure(long seed, int chunkX, int chunkZ) {
        if (Math.abs(chunkX) <= CLEAR_CHUNKS && Math.abs(chunkZ) <= CLEAR_CHUNKS) return false;
        int cellX = Math.floorDiv(chunkX, CELL);
        int cellZ = Math.floorDiv(chunkZ, CELL);
        SplittableRandom random = new SplittableRandom(~seed ^ cellX * X_PRIME ^ cellZ * Z_PRIME);
        // One chunk of space to the next cell, so two structures never touch
        int x = cellX * CELL + random.nextInt(CELL - 1);
        int z = cellZ * CELL + random.nextInt(CELL - 1);
        return x == chunkX && z == chunkZ && random.nextDouble() < CHANCE;
    }
}
