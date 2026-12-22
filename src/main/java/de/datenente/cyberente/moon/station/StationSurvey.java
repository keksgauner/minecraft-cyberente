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
package de.datenente.cyberente.moon.station;

import de.datenente.cyberente.moon.station.StationSite.ChunkPos;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;

/**
 * The present blocks of a site from chunk snapshots. Snapshots are immutable, so everything here may run
 * asynchronously.
 */
final class StationSurvey {

    /** Blocks of the moon itself (and snow): only these may be replaced, everything else was built by players. */
    private static final Set<Material> NATURAL = EnumSet.of(
            Material.AIR,
            Material.CAVE_AIR,
            Material.VOID_AIR,
            Material.SNOW,
            Material.END_STONE,
            Material.DEEPSLATE,
            Material.DEEPSLATE_COAL_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.DEEPSLATE_REDSTONE_ORE,
            Material.DEEPSLATE_LAPIS_ORE,
            Material.DEEPSLATE_DIAMOND_ORE,
            Material.DEEPSLATE_EMERALD_ORE,
            Material.BEDROCK);

    /** Up to this far below the new ground there must be no player blocks (cellars). */
    private static final int CHECK_DEPTH = 6;

    /** A pillar under the station goes down at most this far. */
    private static final int MAX_FILL = 64;

    private final StationSite site;
    private final Map<ChunkPos, ChunkSnapshot> chunks;
    private final int minHeight;
    private final int maxHeight;

    /**
     * @param minHeight lowest block of the world
     * @param maxHeight first height above the world
     */
    StationSurvey(StationSite site, Map<ChunkPos, ChunkSnapshot> chunks, int minHeight, int maxHeight) {
        this.site = site;
        this.chunks = Map.copyOf(chunks);
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
    }

    /** The floor height (average ground) if the station can be built here, empty if players built something. */
    OptionalInt freeFloor() {
        long sum = 0;
        int columns = 0;
        for (int dx = -StationBlueprint.RADIUS; dx <= StationBlueprint.RADIUS; dx++) {
            for (int dz = -StationBlueprint.RADIUS; dz <= StationBlueprint.RADIUS; dz++) {
                if (!StationTerrain.isFlat(dx, dz)) continue;
                sum += ground(dx, dz);
                columns++;
            }
        }
        int floor = Math.toIntExact(Math.round((double) sum / columns));
        return isNatural(floor) ? OptionalInt.of(floor) : OptionalInt.empty();
    }

    private boolean isNatural(int floor) {
        for (int dx = -StationTerrain.REACH; dx <= StationTerrain.REACH; dx++) {
            for (int dz = -StationTerrain.REACH; dz <= StationTerrain.REACH; dz++) {
                if (StationTerrain.isAffected(dx, dz) && !isNaturalColumn(dx, dz, floor)) return false;
            }
        }
        return true;
    }

    private boolean isNaturalColumn(int dx, int dz, int floor) {
        int ground = ground(dx, dz);
        int lowest = Math.min(ground, StationTerrain.height(dx, dz, ground, floor)) - CHECK_DEPTH;
        for (int y = highest(dx, dz); y >= Math.max(lowest, this.minHeight); y--) {
            if (!NATURAL.contains(type(dx, y, dz))) return false;
        }
        return true;
    }

    /** The blocks that level the ground: air above the new height, end stone down to the first solid block. */
    Map<BlockPos, Material> levelling(int floor) {
        Map<BlockPos, Material> changes = new HashMap<>();
        for (int dx = -StationTerrain.REACH; dx <= StationTerrain.REACH; dx++) {
            for (int dz = -StationTerrain.REACH; dz <= StationTerrain.REACH; dz++) {
                if (StationTerrain.isAffected(dx, dz)) level(dx, dz, floor, changes);
            }
        }
        return changes;
    }

    private void level(int dx, int dz, int floor, Map<BlockPos, Material> changes) {
        int height = StationTerrain.height(dx, dz, ground(dx, dz), floor);
        for (int y = highest(dx, dz); y > height; y--) {
            changes.put(world(dx, y, dz), Material.AIR);
        }
        int lowest = Math.max(this.minHeight, height - MAX_FILL);
        for (int y = height; y > lowest && isOpen(type(dx, y, dz)); y--) {
            changes.put(world(dx, y, dz), Material.END_STONE);
        }
    }

    BlockPos world(int dx, int y, int dz) {
        return new BlockPos(this.site.x() + dx, y, this.site.z() + dz);
    }

    // region Columns
    /** The highest block that is no air. */
    private int highest(int dx, int dz) {
        int y = this.maxHeight - 1;
        while (y > this.minHeight && type(dx, y, dz).isAir()) y--;
        return y;
    }

    /** The highest block that is neither air nor a snow layer. */
    private int ground(int dx, int dz) {
        int y = highest(dx, dz);
        while (y > this.minHeight && isOpen(type(dx, y, dz))) y--;
        return y;
    }

    private static boolean isOpen(Material type) {
        return type.isAir() || type == Material.SNOW;
    }

    private Material type(int dx, int y, int dz) {
        int x = this.site.x() + dx;
        int z = this.site.z() + dz;
        return this.chunks.get(new ChunkPos(x >> 4, z >> 4)).getBlockType(x & 15, y, z & 15);
    }
    // endregion
}
