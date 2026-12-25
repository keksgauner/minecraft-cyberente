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

import de.datenente.cyberente.moon.terrain.MoonBiome;
import de.datenente.cyberente.moon.terrain.MoonGround;
import de.datenente.cyberente.moon.terrain.MoonTerrain;
import de.datenente.cyberente.moon.terrain.MoonTerrain.Column;
import java.util.OptionalInt;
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

    static final double MIN_BOULDER_RADIUS = 1.2;
    static final double MAX_BOULDER_RADIUS = 2.6;
    static final int MIN_NEEDLE_HEIGHT = 4;
    static final int MAX_NEEDLE_HEIGHT = 10;

    /** Needles start this far below the ground, so they stand on slopes too. */
    static final int NEEDLE_ROOT = 2;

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
        OptionalInt ground = above(region, x, z);
        if (ground.isEmpty()) return;
        Rock rock = Rock.in(column.biome());
        if (random.nextDouble() < rock.chance) rock.place(region, random, x, ground.getAsInt(), z);
    }

    /** The first free block above natural ground; empty if something else is there. */
    private static OptionalInt above(LimitedRegion region, int x, int z) {
        int y = region.getHighestBlockYAt(x, z);
        return MoonGround.isSurface(region.getType(x, y, z)) ? OptionalInt.of(y + 1) : OptionalInt.empty();
    }

    /** The rocks of the biomes. */
    private enum Rock {
        HIGHLAND_BOULDER(BOULDER_CHANCE) {
            @Override
            void place(LimitedRegion region, Random random, int x, int y, int z) {
                boulder(region, random, x, y, z, Material.END_STONE);
            }
        },
        MARE_BOULDER(BOULDER_CHANCE) {
            @Override
            void place(LimitedRegion region, Random random, int x, int y, int z) {
                boulder(region, random, x, y, z, Material.SMOOTH_BASALT);
            }
        },
        ICE_NEEDLE(ICE_CHANCE) {
            @Override
            void place(LimitedRegion region, Random random, int x, int y, int z) {
                needle(region, random, x, y, z, Material.PACKED_ICE);
            }
        },
        CRYSTAL_NEEDLE(CRYSTAL_CHANCE) {
            @Override
            void place(LimitedRegion region, Random random, int x, int y, int z) {
                int top = needle(region, random, x, y, z, Material.CALCITE);
                set(region, x, top, z, Material.AMETHYST_BLOCK);
                // Clusters point up without block data
                set(region, x, top + 1, z, Material.AMETHYST_CLUSTER);
            }
        };

        private final double chance;

        Rock(double chance) {
            this.chance = chance;
        }

        abstract void place(LimitedRegion region, Random random, int x, int y, int z);

        static Rock in(MoonBiome biome) {
            return switch (biome) {
                case HIGHLANDS -> HIGHLAND_BOULDER;
                case MARE -> MARE_BOULDER;
                case ICE -> ICE_NEEDLE;
                case CRYSTAL -> CRYSTAL_NEEDLE;
            };
        }
    }

    private static void boulder(LimitedRegion region, Random random, int x, int y, int z, Material material) {
        double radius = random.nextDouble(MIN_BOULDER_RADIUS, MAX_BOULDER_RADIUS);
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

    /**
     * Three blocks wide in its lower half, one above.
     *
     * @return the first free block above the needle
     */
    private static int needle(LimitedRegion region, Random random, int x, int y, int z, Material material) {
        int height = random.nextInt(MIN_NEEDLE_HEIGHT, MAX_NEEDLE_HEIGHT + 1);
        for (int dy = -NEEDLE_ROOT; dy < height; dy++) {
            set(region, x, y + dy, z, material);
            if (dy > height / 2) continue;
            set(region, x + 1, y + dy, z, material);
            set(region, x - 1, y + dy, z, material);
            set(region, x, y + dy, z + 1, material);
            set(region, x, y + dy, z - 1, material);
        }
        return y + height;
    }

    /** Only into air: nothing that is there is replaced. */
    private static void set(LimitedRegion region, int x, int y, int z, Material material) {
        if (region.isInRegion(x, y, z) && region.getType(x, y, z).isAir()) region.setType(x, y, z, material);
    }
}
