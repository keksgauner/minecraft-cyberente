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
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.moon.terrain.MoonTerrain.Column;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MoonTerrainTest {

    static final long SEED = 42;
    static final MoonTerrain TERRAIN = new MoonTerrain(SEED);

    @Test
    void theSameSeedGivesTheSameMoon() {
        MoonTerrain again = new MoonTerrain(SEED);
        for (int x = -3000; x < 3000; x += 331) {
            for (int z = -3000; z < 3000; z += 293) {
                assertEquals(TERRAIN.column(x, z), again.column(x, z));
            }
        }
    }

    @Test
    void chunksMatchSingleColumns() {
        for (int[] chunk : new int[][] {{0, 0}, {40, -73}, {-120, 55}, {200, 200}}) {
            Column[] columns = TERRAIN.chunk(chunk[0], chunk[1]);
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    assertEquals(TERRAIN.column(chunk[0] * 16 + x, chunk[1] * 16 + z), columns[x * 16 + z]);
                }
            }
        }
    }

    @Test
    void theGroundStaysInsideTheWorld() {
        for (int x = -6000; x < 6000; x += 53) {
            for (int z = -6000; z < 6000; z += 59) {
                int height = TERRAIN.column(x, z).height();
                assertTrue(height >= MoonTerrain.MIN_HEIGHT && height <= MoonTerrain.MAX_HEIGHT, x + " " + z);
            }
        }
    }

    @Test
    void theGroundHasNoCliffs() {
        // Also across the borders of chunks, biomes and craters
        int steepest = 0;
        for (int z = -2500; z < 2500; z += 97) {
            int before = TERRAIN.column(-2500, z).height();
            for (int x = -2499; x < 2500; x++) {
                int height = TERRAIN.column(x, z).height();
                steepest = Math.max(steepest, Math.abs(height - before));
                before = height;
            }
        }
        assertTrue(steepest <= 4, "step of " + steepest + " blocks");
    }

    @Test
    void theStationGetsCalmHighlandWithoutCraters() {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int x = -CraterField.CALM_RADIUS; x <= CraterField.CALM_RADIUS; x += 2) {
            for (int z = -CraterField.CALM_RADIUS; z <= CraterField.CALM_RADIUS; z += 2) {
                Column column = TERRAIN.column(x, z);
                assertEquals(MoonBiome.HIGHLANDS, column.biome());
                lowest = Math.min(lowest, column.height());
                highest = Math.max(highest, column.height());
            }
        }
        assertTrue(highest - lowest <= 16, "difference of " + (highest - lowest) + " blocks");
    }

    @Test
    void everyBiomeExistsAndTheHighlandsAreTheMostCommon() {
        Map<MoonBiome, Integer> seen = new EnumMap<>(MoonBiome.class);
        int total = 0;
        for (int x = -8000; x < 8000; x += 61) {
            for (int z = -8000; z < 8000; z += 67) {
                seen.merge(TERRAIN.biome(x, z), 1, Integer::sum);
                total++;
            }
        }
        for (MoonBiome biome : MoonBiome.values()) {
            double share = (double) seen.getOrDefault(biome, 0) / total;
            assertTrue(share > 0.04, biome + " " + share);
        }
        assertTrue(seen.get(MoonBiome.HIGHLANDS) > seen.get(MoonBiome.MARE), seen.toString());
    }

    @Test
    void theMareIsFlatterThanTheHighlands() {
        assertTrue(roughness(MoonBiome.MARE) < roughness(MoonBiome.HIGHLANDS));
    }

    @Test
    void iceCollectsOnlyInCratersOfTheColdBiome() {
        int lakes = 0;
        for (int x = -6000; x < 6000; x += 23) {
            for (int z = -6000; z < 6000; z += 29) {
                Column column = TERRAIN.column(x, z);
                if (!column.iceLake()) continue;
                assertEquals(MoonBiome.ICE, column.biome());
                lakes++;
            }
        }
        assertTrue(lakes > 0);
    }

    /** Mean height difference of neighbours eight blocks apart. */
    static double roughness(MoonBiome biome) {
        long sum = 0;
        int samples = 0;
        for (int x = -6000; x < 6000; x += 41) {
            for (int z = -6000; z < 6000; z += 43) {
                Column here = TERRAIN.column(x, z);
                Column next = TERRAIN.column(x + 8, z);
                if (here.biome() != biome || next.biome() != biome) continue;
                sum += Math.abs(here.height() - next.height());
                samples++;
            }
        }
        return (double) sum / samples;
    }
}
