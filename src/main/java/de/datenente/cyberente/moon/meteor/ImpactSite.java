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
package de.datenente.cyberente.moon.meteor;

import de.datenente.cyberente.moon.terrain.MoonGround;
import java.util.List;
import java.util.random.RandomGenerator;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/** The ground where a meteoroid comes down. Everything on the region of the site. */
final class ImpactSite {

    /** Nothing built may be this close (blocks to each side), also not just below the ground. */
    static final int CLEARANCE = 12;

    private static final int CHECK_DEPTH = 8;

    /** Blocks of ore around the core of the meteorite. */
    private static final int MIN_ORE = 2;

    private static final int MAX_ORE = 5;

    private static final List<Material> ORES = List.of(
            Material.DEEPSLATE_IRON_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.DEEPSLATE_DIAMOND_ORE);

    /** The blocks next to the core. */
    private static final int[][] AROUND = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}};

    private final World world;
    private final int x;
    private final int z;

    ImpactSite(World world, int x, int z) {
        this.world = world;
        this.x = x;
        this.z = z;
    }

    /** Whether all chunks that are read or changed are loaded and belong to the current region. */
    boolean isLoaded() {
        int chunkX = this.x >> 4;
        int chunkZ = this.z >> 4;
        if (!Bukkit.isOwnedByCurrentRegion(this.world, chunkX, chunkZ, 1)) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!this.world.isChunkLoaded(chunkX + dx, chunkZ + dz)) return false;
            }
        }
        return true;
    }

    /** On top of the ground. */
    Location center() {
        return new Location(
                this.world, this.x + 0.5, this.world.getHighestBlockYAt(this.x, this.z) + 1.0, this.z + 0.5);
    }

    /** Whether there is only moon around, nothing players (or the station) built. */
    boolean isNatural() {
        for (int dx = -CLEARANCE; dx <= CLEARANCE; dx++) {
            for (int dz = -CLEARANCE; dz <= CLEARANCE; dz++) {
                int top = this.world.getHighestBlockYAt(this.x + dx, this.z + dz);
                for (int y = top; y > top - CHECK_DEPTH; y--) {
                    if (!MoonGround.isNatural(this.world.getType(this.x + dx, y, this.z + dz))) return false;
                }
            }
        }
        return true;
    }

    /** Digs the crater and leaves the meteorite with a little ore at its bottom. */
    void impact(RandomGenerator random) {
        int radius = random.nextInt(ImpactCrater.MIN_RADIUS, ImpactCrater.MAX_RADIUS + 1);
        for (ImpactCrater.Column column : ImpactCrater.columns(radius)) {
            Block ground = this.world.getHighestBlockAt(this.x + column.dx(), this.z + column.dz());
            if (column.change() > 0) {
                ground.getRelative(0, 1, 0).setType(ground.getType(), false);
                continue;
            }
            for (int depth = 0; depth < -column.change(); depth++) {
                Block block = ground.getRelative(0, -depth, 0);
                if (block.getType() != Material.BEDROCK) block.setType(Material.AIR);
            }
        }
        meteorite(random);
    }

    private void meteorite(RandomGenerator random) {
        Block core = this.world.getHighestBlockAt(this.x, this.z).getRelative(0, 1, 0);
        core.setType(Material.MAGMA_BLOCK);
        Material ore = ORES.get(random.nextInt(ORES.size()));
        int amount = random.nextInt(MIN_ORE, MAX_ORE + 1);
        for (int index = 0; index < AROUND.length; index++) {
            Block block = core.getRelative(AROUND[index][0], 0, AROUND[index][1]);
            block.setType(index < amount ? ore : Material.BLACKSTONE);
        }
    }
}
