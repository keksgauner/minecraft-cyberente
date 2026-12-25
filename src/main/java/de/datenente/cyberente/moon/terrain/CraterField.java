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

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleBiFunction;

/** Where the craters are: every size has its own grid, each cell holds at most one crater. Same seed, same craters. */
final class CraterField {

    /** Sizes of craters. A crater reaches at most into the cells next to its own. */
    enum Size {
        SMALL(40, 4, 9, 0.7),
        MEDIUM(128, 14, 30, 0.65),
        LARGE(420, 50, 85, 0.6);

        final int cell;
        final double minRadius;
        final double maxRadius;
        final double chance;

        Size(int cell, double minRadius, double maxRadius, double chance) {
            this.cell = cell;
            this.minRadius = minRadius;
            this.maxRadius = maxRadius;
            this.chance = chance;
        }
    }

    /** No crater touches this area around the origin: the station stands there. */
    static final int CALM_RADIUS = 64;

    private static final long X_PRIME = 0x9E3779B97F4A7C15L;
    private static final long Z_PRIME = 0xC2B2AE3D27D4EB4FL;
    private static final long SIZE_PRIME = 0x165667B19E3779F9L;

    private final long seed;
    private final ToDoubleBiFunction<Integer, Integer> density;

    /** @param density how common craters are at a block (1 = normal) */
    CraterField(long seed, ToDoubleBiFunction<Integer, Integer> density) {
        this.seed = seed;
        this.density = density;
    }

    /** All craters that change the ground in this area (block coordinates, inclusive). */
    List<Crater> in(int minX, int minZ, int maxX, int maxZ) {
        List<Crater> craters = new ArrayList<>();
        for (Size size : Size.values()) {
            for (int cx = Math.floorDiv(minX, size.cell) - 1; cx <= Math.floorDiv(maxX, size.cell) + 1; cx++) {
                for (int cz = Math.floorDiv(minZ, size.cell) - 1; cz <= Math.floorDiv(maxZ, size.cell) + 1; cz++) {
                    Crater crater = crater(size, cx, cz);
                    if (crater != null && touches(crater, minX, minZ, maxX, maxZ)) craters.add(crater);
                }
            }
        }
        return craters;
    }

    private Crater crater(Size size, int cellX, int cellZ) {
        SplittableRandom random =
                new SplittableRandom(this.seed ^ cellX * X_PRIME ^ cellZ * Z_PRIME ^ (size.ordinal() + 1) * SIZE_PRIME);
        double roll = random.nextDouble();
        double x = (cellX + random.nextDouble()) * size.cell;
        double z = (cellZ + random.nextDouble()) * size.cell;
        double radius = random.nextDouble(size.minRadius, size.maxRadius);
        Crater crater = new Crater(x, z, radius);
        if (Math.hypot(x, z) < crater.reach() + CALM_RADIUS) return null;
        if (roll >= size.chance * this.density.applyAsDouble((int) x, (int) z)) return null;
        return crater;
    }

    private static boolean touches(Crater crater, int minX, int minZ, int maxX, int maxZ) {
        double dx = crater.x() - Math.clamp(crater.x(), minX, maxX);
        double dz = crater.z() - Math.clamp(crater.z(), minZ, maxZ);
        // A little more than the reach: the edge wobbles
        double reach = crater.reach() * (1 + MoonTerrain.WOBBLE);
        return dx * dx + dz * dz < reach * reach;
    }
}
