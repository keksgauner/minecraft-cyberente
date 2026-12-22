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

import de.datenente.cyberente.utils.worlds.populator.CraterPopulator;
import de.datenente.cyberente.utils.worlds.populator.MoonOrePopulator;
import java.util.List;
import java.util.Random;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;
import org.jetbrains.annotations.NotNull;

/**
 * The moon: hills of end stone above deepslate with ores ({@link MoonOrePopulator}), tunnels and craters.
 *
 * <p>The surface height must stay as it is: existing moon worlds keep their explored chunks, another height would leave
 * cliffs at the border to new ones.
 */
public class MoonGenerator extends ChunkGenerator {

    // region Surface (do not change, see the class comment)
    static final int SURFACE_OCTAVES = 6;
    static final double SURFACE_SCALE = 0.008;
    static final double SURFACE_FREQUENCY = 1;
    static final double SURFACE_AMPLITUDE = 1;
    static final double HEIGHT_DIFFERENCE = 40;
    static final int BASE_HEIGHT = 84;
    // endregion

    /** End stone above the deepslate, in blocks. */
    static final int CRUST_DEPTH = 12;

    // region Tunnels: where two noises are both close to zero
    static final int TUNNEL_OCTAVES = 2;
    static final double TUNNEL_SCALE = 0.02;
    static final double TUNNEL_WIDTH = 0.07;
    /** The second noise uses another seed, otherwise both would be the same. */
    static final long TUNNEL_SEED_OFFSET = 7919;
    /** Solid blocks kept above the bottom of the world. */
    static final int TUNNEL_FLOOR = 8;
    // endregion

    @Override
    public void generateSurface(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int chunkX,
            int chunkZ,
            @NotNull ChunkData chunkData) {
        int minHeight = chunkData.getMinHeight();
        SimplexOctaveGenerator noise = surfaceNoise(worldInfo.getSeed());

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int surface =
                        Math.min(surfaceHeight(noise, chunkX * 16 + x, chunkZ * 16 + z), chunkData.getMaxHeight());
                int crust = Math.max(minHeight, surface - CRUST_DEPTH);
                chunkData.setRegion(x, minHeight, z, x + 1, crust, z + 1, Material.DEEPSLATE);
                chunkData.setRegion(x, crust, z, x + 1, surface, z + 1, Material.END_STONE);
            }
        }
    }

    static SimplexOctaveGenerator surfaceNoise(long seed) {
        SimplexOctaveGenerator noise = new SimplexOctaveGenerator(seed, SURFACE_OCTAVES);
        noise.setScale(SURFACE_SCALE);
        return noise;
    }

    /** The first air block above the ground (without craters and tunnels). */
    static int surfaceHeight(SimplexOctaveGenerator noise, int x, int z) {
        double terrain = noise.noise(x, z, SURFACE_FREQUENCY, SURFACE_AMPLITUDE, true);
        return (int) Math.round(terrain * HEIGHT_DIFFERENCE) + BASE_HEIGHT;
    }

    @Override
    public void generateBedrock(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int chunkX,
            int chunkZ,
            @NotNull ChunkData chunkData) {
        if (chunkData.getMinHeight() != worldInfo.getMinHeight()) {
            return;
        }
        int minHeight = chunkData.getMinHeight();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = minHeight; y < minHeight + random.nextInt(4) + 1; y++) {
                    chunkData.setBlock(x, y, z, Material.BEDROCK);
                }
            }
        }
    }

    /** Long tunnels; some reach the surface, these are the ways in. */
    @Override
    public void generateCaves(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int chunkX,
            int chunkZ,
            @NotNull ChunkData chunkData) {
        SimplexOctaveGenerator surface = surfaceNoise(worldInfo.getSeed());
        SimplexOctaveGenerator first = tunnelNoise(worldInfo.getSeed() + TUNNEL_SEED_OFFSET);
        SimplexOctaveGenerator second = tunnelNoise(worldInfo.getSeed() - TUNNEL_SEED_OFFSET);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = chunkX * 16 + x;
                int worldZ = chunkZ * 16 + z;
                int top = Math.min(surfaceHeight(surface, worldX, worldZ), chunkData.getMaxHeight());
                for (int y = chunkData.getMinHeight() + TUNNEL_FLOOR; y < top; y++) {
                    // The second noise is only needed in the few places where the first one fits
                    if (isTunnel(first, worldX, y, worldZ) && isTunnel(second, worldX, y, worldZ)) {
                        chunkData.setBlock(x, y, z, Material.CAVE_AIR);
                    }
                }
            }
        }
    }

    static SimplexOctaveGenerator tunnelNoise(long seed) {
        SimplexOctaveGenerator noise = new SimplexOctaveGenerator(seed, TUNNEL_OCTAVES);
        noise.setScale(TUNNEL_SCALE);
        return noise;
    }

    static boolean isTunnel(SimplexOctaveGenerator noise, int x, int y, int z) {
        return Math.abs(noise.noise(x, y, z, 2, 0.5, true)) < TUNNEL_WIDTH;
    }

    @Override
    public @NotNull List<BlockPopulator> getDefaultPopulators(@NotNull World world) {
        return List.of(new CraterPopulator(), new MoonOrePopulator());
    }
}
