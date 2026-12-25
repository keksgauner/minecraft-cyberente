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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class StationBlueprintTest {

    static final Map<BlockPos, String> STATION = StationBlueprint.create();

    static final String DOOR = "iron_door";

    /** Blocks a player can walk through. */
    static final Set<String> PASSABLE =
            Set.of("air", "wheat", "carrots", "potatoes", "oak_sapling", "stone_button", "light_blue_carpet");

    static final BlockPos GREENHOUSE = new BlockPos(5, 1, -32);
    static final BlockPos LAB = new BlockPos(31, 1, 0);
    static final BlockPos QUARTERS = new BlockPos(-34, 1, 0);
    static final BlockPos GARAGE = new BlockPos(0, 1, 31);

    static String name(String block) {
        int properties = block.indexOf('[');
        return properties < 0 ? block : block.substring(0, properties);
    }

    @Test
    void theSpawnInTheHubIsFree() {
        BlockPos spawn = StationBlueprint.SPAWN;
        assertEquals("air", STATION.get(spawn));
        assertEquals("air", STATION.get(new BlockPos(spawn.x(), spawn.y() + 1, spawn.z())));
        assertEquals(StationCanvas.LAMP, STATION.get(new BlockPos(spawn.x(), spawn.y() - 1, spawn.z())));
    }

    @Test
    void everythingIsInsideTheLevelledArea() {
        for (BlockPos pos : STATION.keySet()) {
            assertTrue(StationTerrain.isFlat(pos.x(), pos.z()), pos.toString());
            assertTrue(pos.y() >= -1, pos.toString());
        }
    }

    @Test
    void everyFloorHasSolidGroundBelow() {
        for (BlockPos pos : STATION.keySet()) {
            if (pos.y() != 0) continue;
            assertEquals(StationCanvas.FOUNDATION, STATION.get(new BlockPos(pos.x(), -1, pos.z())), pos.toString());
        }
    }

    @Test
    void theLaserStandsOutsideOnItsBaseUnderTheSky() {
        BlockPos laser = StationBlueprint.LASER;
        assertTrue(STATION.get(laser).startsWith("blast_furnace"));
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                assertEquals("iron_block", STATION.get(new BlockPos(laser.x() + dx, laser.y() - 1, laser.z() + dz)));
                for (int y = laser.y() + 1; y < 40; y++) {
                    assertFalse(STATION.containsKey(new BlockPos(laser.x() + dx, y, laser.z() + dz)));
                }
            }
        }
    }

    @Test
    void everyMaterialExists() {
        for (String block : new HashSet<>(STATION.values())) {
            assertNotNull(Material.getMaterial(name(block).toUpperCase(Locale.ROOT)), block);
        }
    }

    @Test
    void allModulesAreReachableFromTheSpawn() {
        Set<BlockPos> reached = reachable(true);
        for (BlockPos module : List.of(GREENHOUSE, LAB, QUARTERS, GARAGE)) {
            assertTrue(reached.contains(module), module.toString());
        }
        assertFalse(STATION.keySet().containsAll(reached), "The garage has an open gate");
    }

    @Test
    void behindTheClosedDoorTheStationIsSealed() {
        Set<BlockPos> reached = reachable(false);
        assertTrue(reached.contains(LAB));
        assertFalse(reached.contains(GARAGE));
        for (BlockPos pos : reached) {
            assertTrue(STATION.containsKey(pos), "Hole at " + pos);
        }
    }

    @Test
    void doorAndBedsHaveBothHalves() {
        assertEquals(1, count("half=lower"));
        assertEquals(1, count("half=upper"));
        STATION.forEach((pos, block) -> {
            if (block.contains("half=lower")) {
                assertTrue(
                        STATION.get(new BlockPos(pos.x(), pos.y() + 1, pos.z())).contains("half=upper"));
            }
            if (block.contains("part=foot")) {
                assertTrue(block.contains("facing=west"), block);
                assertTrue(
                        STATION.get(new BlockPos(pos.x() - 1, pos.y(), pos.z())).contains("part=head"));
            }
        });
        assertEquals(count("part=foot"), count("part=head"));
        assertEquals("chest", name(STATION.get(StationBlueprint.STARTER_CHEST)));
    }

    static long count(String property) {
        return STATION.values().stream()
                .filter(block -> block.contains(property))
                .count();
    }

    /** Breadth-first search from the spawn; blocks outside the blueprint are open, but not searched further. */
    static Set<BlockPos> reachable(boolean throughDoor) {
        Set<BlockPos> reached = new HashSet<>(Set.of(StationBlueprint.SPAWN));
        Deque<BlockPos> open = new ArrayDeque<>(reached);
        while (!open.isEmpty()) {
            BlockPos pos = open.remove();
            if (!STATION.containsKey(pos)) continue;
            for (BlockPos next : neighbours(pos)) {
                if (isPassable(next, throughDoor) && reached.add(next)) open.add(next);
            }
        }
        return reached;
    }

    static boolean isPassable(BlockPos pos, boolean throughDoor) {
        String block = STATION.get(pos);
        if (block == null) return true;
        String name = name(block);
        return PASSABLE.contains(name) || (throughDoor && name.equals(DOOR));
    }

    static List<BlockPos> neighbours(BlockPos pos) {
        return List.of(
                new BlockPos(pos.x() + 1, pos.y(), pos.z()),
                new BlockPos(pos.x() - 1, pos.y(), pos.z()),
                new BlockPos(pos.x(), pos.y() + 1, pos.z()),
                new BlockPos(pos.x(), pos.y() - 1, pos.z()),
                new BlockPos(pos.x(), pos.y(), pos.z() + 1),
                new BlockPos(pos.x(), pos.y(), pos.z() - 1));
    }
}
