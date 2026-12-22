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
package de.datenente.cyberente.utils.worlds.generators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.util.noise.SimplexOctaveGenerator;
import org.junit.jupiter.api.Test;

class MoonGeneratorTest {

    static final long SEED = 42;

    @Test
    void theSurfaceIsTheSameAsInExistingMoonWorlds() {
        // The formula up to 3.9.7: another surface leaves cliffs at the border of explored chunks
        SimplexOctaveGenerator old = new SimplexOctaveGenerator(SEED, 6);
        old.setScale(0.008);
        SimplexOctaveGenerator now = MoonGenerator.surfaceNoise(SEED);
        for (int x = -500; x < 500; x += 37) {
            for (int z = -500; z < 500; z += 41) {
                int expected = (int) Math.round(old.noise(x, z, 1, 1, true) * 40) + 84;
                assertEquals(expected, MoonGenerator.surfaceHeight(now, x, z));
            }
        }
    }

    @Test
    void tunnelsExistButDoNotHollowOutTheMoon() {
        SimplexOctaveGenerator first = MoonGenerator.tunnelNoise(SEED + MoonGenerator.TUNNEL_SEED_OFFSET);
        SimplexOctaveGenerator second = MoonGenerator.tunnelNoise(SEED - MoonGenerator.TUNNEL_SEED_OFFSET);
        int samples = 0;
        int tunnels = 0;
        for (int x = 0; x < 600; x += 7) {
            for (int z = 0; z < 600; z += 7) {
                for (int y = -50; y < 80; y += 9) {
                    samples++;
                    if (MoonGenerator.isTunnel(first, x, y, z) && MoonGenerator.isTunnel(second, x, y, z)) tunnels++;
                }
            }
        }
        double share = (double) tunnels / samples;
        assertTrue(share > 0.005 && share < 0.08, "share " + share);
    }
}
