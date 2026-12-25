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

import de.datenente.cyberente.moon.terrain.MoonGround;
import de.datenente.cyberente.moon.terrain.MoonTerrain;
import de.datenente.cyberente.moon.terrain.MoonTerrain.Column;
import java.util.Random;
import org.bukkit.Material;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;

/** Boulders everywhere, needles with amethyst in the crystal biome and needles of ice in the cold one. */
public class MoonRockPopulator extends BlockPopulator {

    /** No rocks around the origin, the station stands there. */
    static final int CLEAR_RADIUS = 64;

    static final double BOULDER_CHANCE = 0.15;
    static final double CRYSTAL_CHANCE = 0.45;
    static final double ICE_CHANCE = 0.12;

    @Override
    public void populate(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int chunkX,
            int chunkZ,
            @NotNull LimitedRegion region) {
        int x = (chunkX << 4) + random.nextInt(16);
        int z = (chunkZ << 4) + random.nextInt(16);
        if (Math.hypot(x, z) < CLEAR_RADIUS) return;
        Column column = new MoonTerrain(worldInfo.getSeed()).column(x, z);
        double roll = random.nextDouble();
        switch (column.biome()) {
            case CRYSTAL -> {
                if (roll < CRYSTAL_CHANCE) needle(region, random, x, z, Material.CALCITE, Material.AMETHYST_CLUSTER);
            }
            case ICE -> {
                if (roll < ICE_CHANCE) needle(region, random, x, z, Material.PACKED_ICE, Material.AIR);
            }
            case HIGHLANDS, MARE -> {
                if (roll < BOULDER_CHANCE)
                    boulder(region, random, x, z, column.biome().surface());
            }
        }
    }

    /** The first free block above natural ground, or the bottom of the world if there is something else. */
    private static int above(LimitedRegion region, int x, int z) {
        int y = region.getHighestBlockYAt(x, z);
        return MoonGround.isSurface(region.getType(x, y, z)) ? y + 1 : Integer.MIN_VALUE;
    }

    private static void boulder(LimitedRegion region, Random random, int x, int z, Material material) {
        int y = above(region, x, z);
        if (y == Integer.MIN_VALUE) return;
        double radius = random.nextDouble(1.2, 2.6);
        int reach = (int) Math.ceil(radius);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                    set(region, x + dx, y + dy, z + dz, material);
                }
            }
        }
    }

    /** Three blocks wide at the bottom, one at the top. */
    private static void needle(LimitedRegion region, Random random, int x, int z, Material material, Material tip) {
        int y = above(region, x, z);
        if (y == Integer.MIN_VALUE) return;
        int height = random.nextInt(4, 11);
        for (int dy = -2; dy < height; dy++) {
            set(region, x, y + dy, z, dy == height - 1 && tip != Material.AIR ? Material.AMETHYST_BLOCK : material);
            if (dy > height / 2) continue;
            set(region, x + 1, y + dy, z, material);
            set(region, x - 1, y + dy, z, material);
            set(region, x, y + dy, z + 1, material);
            set(region, x, y + dy, z - 1, material);
        }
        // Clusters point up without block data
        if (tip != Material.AIR) set(region, x, y + height, z, tip);
    }

    private static void set(LimitedRegion region, int x, int y, int z, Material material) {
        if (region.isInRegion(x, y, z) && region.getType(x, y, z).isAir()) region.setType(x, y, z, material);
    }
}
