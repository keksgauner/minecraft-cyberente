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
package de.datenente.cyberente.moon.station;

import java.util.ArrayList;
import java.util.List;

/**
 * A place for the station.
 *
 * @param x block x of the hub center
 * @param z block z of the hub center
 * @param atSpawn whether this is the world spawn (which then moves into the hub)
 */
record StationSite(int x, int z, boolean atSpawn) {

    /** Distances of the alternative sites from the spawn; more than twice {@link StationTerrain#REACH}. */
    private static final int[] RINGS = {128, 256};

    /** The spawn first, then eight directions per ring. */
    static List<StationSite> candidates(int spawnX, int spawnZ) {
        List<StationSite> sites = new ArrayList<>();
        sites.add(new StationSite(spawnX, spawnZ, true));
        for (int ring : RINGS) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    sites.add(new StationSite(spawnX + dx * ring, spawnZ + dz * ring, false));
                }
            }
        }
        return sites;
    }

    /** All chunks with affected blocks. */
    List<ChunkPos> chunks() {
        List<ChunkPos> chunks = new ArrayList<>();
        for (int cx = (this.x - StationTerrain.REACH) >> 4; cx <= (this.x + StationTerrain.REACH) >> 4; cx++) {
            for (int cz = (this.z - StationTerrain.REACH) >> 4; cz <= (this.z + StationTerrain.REACH) >> 4; cz++) {
                chunks.add(new ChunkPos(cx, cz));
            }
        }
        return chunks;
    }

    /** Chunk coordinates. */
    record ChunkPos(int x, int z) {

        static ChunkPos of(BlockPos pos) {
            return new ChunkPos(pos.x() >> 4, pos.z() >> 4);
        }
    }
}
