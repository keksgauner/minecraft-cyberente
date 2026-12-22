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
package de.datenente.cyberente.utils.worlds.populator;

import java.util.Random;
import org.bukkit.Material;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;

/** Ore veins in the deepslate of the moon. Only replaces deepslate, so nothing built is touched. */
public class MoonOrePopulator extends BlockPopulator {

    /** The ores of the moon. */
    enum Ore {
        COAL(Material.DEEPSLATE_COAL_ORE, 14, 12, 0, 110),
        COPPER(Material.DEEPSLATE_COPPER_ORE, 10, 9, -16, 96),
        IRON(Material.DEEPSLATE_IRON_ORE, 14, 8, -56, 100),
        GOLD(Material.DEEPSLATE_GOLD_ORE, 5, 7, -56, 32),
        REDSTONE(Material.DEEPSLATE_REDSTONE_ORE, 6, 7, -56, 16),
        LAPIS(Material.DEEPSLATE_LAPIS_ORE, 3, 6, -56, 48),
        DIAMOND(Material.DEEPSLATE_DIAMOND_ORE, 3, 5, -56, 8),
        EMERALD(Material.DEEPSLATE_EMERALD_ORE, 1, 3, 0, 90);

        final Material material;
        final int veinsPerChunk;
        final int veinSize;
        final int minY;
        final int maxY;

        Ore(Material material, int veinsPerChunk, int veinSize, int minY, int maxY) {
            this.material = material;
            this.veinsPerChunk = veinsPerChunk;
            this.veinSize = veinSize;
            this.minY = minY;
            this.maxY = maxY;
        }
    }

    @Override
    public void populate(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int chunkX,
            int chunkZ,
            @NotNull LimitedRegion region) {
        for (Ore ore : Ore.values()) {
            for (int vein = 0; vein < ore.veinsPerChunk; vein++) {
                int x = chunkX * 16 + random.nextInt(16);
                int y = random.nextInt(ore.minY, ore.maxY);
                int z = chunkZ * 16 + random.nextInt(16);
                vein(region, random, ore, x, y, z);
            }
        }
    }

    /** A random walk from the start block. */
    static void vein(LimitedRegion region, Random random, Ore ore, int startX, int startY, int startZ) {
        int x = startX;
        int y = startY;
        int z = startZ;
        for (int step = 0; step < ore.veinSize; step++) {
            if (region.isInRegion(x, y, z) && region.getType(x, y, z) == Material.DEEPSLATE) {
                region.setType(x, y, z, ore.material);
            }
            int direction = random.nextBoolean() ? 1 : -1;
            switch (random.nextInt(3)) {
                case 0 -> x += direction;
                case 1 -> y += direction;
                default -> z += direction;
            }
        }
    }
}
