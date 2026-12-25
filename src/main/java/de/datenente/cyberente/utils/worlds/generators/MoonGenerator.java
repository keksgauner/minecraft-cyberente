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

import de.datenente.cyberente.moon.structures.StructureSites;
import de.datenente.cyberente.moon.terrain.MoonBiomeProvider;
import de.datenente.cyberente.moon.terrain.MoonTerrain;
import de.datenente.cyberente.moon.terrain.MoonTerrain.Column;
import de.datenente.cyberente.utils.worlds.populator.MoonOrePopulator;
import de.datenente.cyberente.utils.worlds.populator.MoonRockPopulator;
import java.util.List;
import java.util.Random;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;
import org.jetbrains.annotations.NotNull;

/**
 * The moon: hills, plains and craters ({@link MoonTerrain}) above deepslate with ores ({@link MoonOrePopulator}),
 * tunnels and rocks. The structures come from the datapack ({@code src/main/resources/moon-datapack}), so
 * {@code /locate structure} finds them.
 *
 * <p>Another surface height leaves cliffs at the border of explored chunks: existing moon worlds must be created again.
 */
public class MoonGenerator extends ChunkGenerator {

    /** Ground of the biome above the deepslate, in blocks. */
    static final int CRUST_DEPTH = 12;

    /** Layer with the look of the biome on top of the crust, in blocks. */
    static final int SURFACE_DEPTH = 3;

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
        Column[] columns = new MoonTerrain(worldInfo.getSeed()).chunk(chunkX, chunkZ);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                Column column = columns[x * 16 + z];
                int height = Math.min(column.height(), chunkData.getMaxHeight());
                int crust = Math.max(minHeight, height - CRUST_DEPTH);
                int surface = Math.max(crust, height - SURFACE_DEPTH);
                chunkData.setRegion(x, minHeight, z, x + 1, crust, z + 1, Material.DEEPSLATE);
                chunkData.setRegion(
                        x, crust, z, x + 1, surface, z + 1, column.biome().crust());
                chunkData.setRegion(x, surface, z, x + 1, height, z + 1, surface(column));
            }
        }
    }

    /** The upper blocks; ice gives water when it is mined. */
    static Material surface(Column column) {
        return column.iceLake() ? Material.ICE : column.biome().surface();
    }

    @Override
    public @NotNull BiomeProvider getDefaultBiomeProvider(@NotNull WorldInfo worldInfo) {
        return new MoonBiomeProvider(worldInfo.getSeed());
    }

    /** The calm highland around the origin, where the station is built. */
    @Override
    public @NotNull Location getFixedSpawnLocation(@NotNull World world, @NotNull Random random) {
        return new Location(
                world, 0.5, new MoonTerrain(world.getSeed()).column(0, 0).height(), 0.5);
    }

    // region Structures of the datapack
    /** The game places the structures of the datapack; only the biomes of the moon have some. */
    @Override
    public boolean shouldGenerateStructures(
            @NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
        return StructureSites.allows(new MoonTerrain(worldInfo.getSeed()), chunkX, chunkZ);
    }

    /**
     * The game builds the structures in its decoration step and skips them without it. The biomes of the moon have no
     * features, so nothing else is decorated.
     */
    @Override
    public boolean shouldGenerateDecorations(
            @NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ) {
        return true;
    }

    /** The game asks for the ground before the chunk exists, to put a structure on it. */
    @Override
    public int getBaseHeight(
            @NotNull WorldInfo worldInfo, @NotNull Random random, int x, int z, @NotNull HeightMap heightMap) {
        return new MoonTerrain(worldInfo.getSeed()).column(x, z).height();
    }
    // endregion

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
        Column[] columns = new MoonTerrain(worldInfo.getSeed()).chunk(chunkX, chunkZ);
        SimplexOctaveGenerator first = tunnelNoise(worldInfo.getSeed() + TUNNEL_SEED_OFFSET);
        SimplexOctaveGenerator second = tunnelNoise(worldInfo.getSeed() - TUNNEL_SEED_OFFSET);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = chunkX * 16 + x;
                int worldZ = chunkZ * 16 + z;
                int top = Math.min(columns[x * 16 + z].height(), chunkData.getMaxHeight());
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
        return List.of(new MoonOrePopulator(), new MoonRockPopulator());
    }
}
