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

import de.datenente.cyberente.moon.station.BlockPos;
import de.datenente.cyberente.moon.station.StationCanvas;
import de.datenente.cyberente.moon.terrain.MoonTerrain;
import de.datenente.cyberente.moon.terrain.MoonTerrain.Column;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Places the structures of the moon ({@link MoonStructure}) while chunks are generated. */
public class MoonStructurePopulator extends BlockPopulator {

    /** The ground below a structure may differ by at most this much; steeper places stay empty. */
    static final int MAX_SLOPE = 7;

    /** Pillars below the edge go down at most this far. */
    static final int MAX_FILL = 10;

    @Override
    public void populate(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int chunkX,
            int chunkZ,
            @NotNull LimitedRegion region) {
        if (!StructureGrid.hasStructure(worldInfo.getSeed(), chunkX, chunkZ)) return;
        int x = (chunkX << 4) + 8;
        int z = (chunkZ << 4) + 8;
        MoonTerrain terrain = new MoonTerrain(worldInfo.getSeed());
        Column center = terrain.column(x, z);
        int lowest = center.height();
        int highest = center.height();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int height = terrain.column(x + dx * StructureBlueprints.RADIUS, z + dz * StructureBlueprints.RADIUS)
                        .height();
                lowest = Math.min(lowest, height);
                highest = Math.max(highest, height);
            }
        }
        if (highest - lowest > MAX_SLOPE) return;
        place(region, random, MoonStructure.pick(center.biome(), random), x, center.height() - 1, z, center);
    }

    private static void place(
            LimitedRegion region, Random random, MoonStructure structure, int x, int y, int z, Column ground) {
        structure.blocks().forEach((pos, data) -> {
            region.setBlockData(x + pos.x(), y + pos.y(), z + pos.z(), Bukkit.createBlockData(data));
            if (pos.y() == 0 && !data.equals(StationCanvas.AIR))
                fill(region, x + pos.x(), y - 1, z + pos.z(), ground.biome().surface());
        });
        for (BlockPos pos : structure.blocks().keySet()) {
            BlockState state = region.getBlockState(x + pos.x(), y + pos.y(), z + pos.z());
            if (!(state instanceof Chest chest)) continue;
            fillChest(chest.getSnapshotInventory(), random, structure);
            region.setBlockState(x + pos.x(), y + pos.y(), z + pos.z(), chest);
        }
    }

    /** Closes the gap between the floor of the structure and the ground. */
    private static void fill(LimitedRegion region, int x, int fromY, int z, Material material) {
        for (int y = fromY; y > fromY - MAX_FILL && region.getType(x, y, z).isAir(); y--) {
            region.setType(x, y, z, material);
        }
    }

    private static void fillChest(Inventory chest, Random random, MoonStructure structure) {
        for (MoonStructure.Loot loot : structure.loot()) {
            if (random.nextDouble() >= loot.chance()) continue;
            int amount = random.nextInt(loot.min(), loot.max() + 1);
            chest.setItem(random.nextInt(chest.getSize()), ItemStack.of(loot.material(), amount));
        }
    }
}
