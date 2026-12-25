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

import java.util.Map;

/**
 * The moon station as block data strings, relative to the hub center (y = 0 is the floor). North is -Z.
 *
 * <pre>
 *            greenhouse
 *                |
 *   quarters -- hub -- lab
 *                |  (iron door)
 *             garage
 *                |  (open gate for the rover)
 * </pre>
 *
 * Pure data without the Bukkit API, so the layout can be tested.
 */
final class StationBlueprint {

    /** Everything fits into this distance from the hub center. */
    static final int RADIUS = 43;

    static final int HUB_RADIUS = 14;
    static final int GREENHOUSE_RADIUS = 10;
    static final int GREENHOUSE_DISTANCE = 32;
    static final int ROOM_DISTANCE = 31;
    static final int ROOM_HALF = 8;
    static final int ROOM_ROOF = 6;

    /** The corridors start inside the hub shell and end in the near wall of the module. */
    static final int CORRIDOR_START = HUB_RADIUS - 1;

    static final int CORRIDOR_END = ROOM_DISTANCE - ROOM_HALF;

    /** Where players appear: standing on the hub floor. */
    static final BlockPos SPAWN = new BlockPos(0, 1, 0);

    static final BlockPos STARTER_CHEST = new BlockPos(-31, 1, -7);

    /** The defense laser between hub, lab and garage, on its base of metal. */
    static final BlockPos LASER = new BlockPos(14, 2, 14);

    private static final String HUB_FLOOR = "smooth_quartz";
    private static final String PILLAR = "quartz_pillar[axis=y]";
    private static final String DARK_FLOOR = "gray_concrete";
    private static final int OUTPOST_DISTANCE = 24;

    private final StationCanvas canvas = new StationCanvas();

    private StationBlueprint() {}

    /** All blocks of the station. */
    static Map<BlockPos, String> create() {
        StationBlueprint station = new StationBlueprint();
        station.shell();
        station.hub();
        station.greenhouse();
        station.lab();
        station.quarters();
        station.garage();
        station.solarPanels(OUTPOST_DISTANCE, -OUTPOST_DISTANCE);
        station.solarPanels(-OUTPOST_DISTANCE, -OUTPOST_DISTANCE);
        station.solarPanels(-OUTPOST_DISTANCE, OUTPOST_DISTANCE);
        station.antenna(OUTPOST_DISTANCE, OUTPOST_DISTANCE);
        station.laser();
        station.canvas.foundation();
        return station.canvas.blocks();
    }

    private void shell() {
        this.canvas.dome(0, 0, HUB_RADIUS, HUB_FLOOR);
        this.canvas.dome(0, -GREENHOUSE_DISTANCE, GREENHOUSE_RADIUS, "grass_block[snowy=false]");
        this.canvas.room(ROOM_DISTANCE, 0, ROOM_HALF, ROOM_ROOF, "light_gray_concrete");
        this.canvas.room(-ROOM_DISTANCE, 0, ROOM_HALF, ROOM_ROOF, "birch_planks");
        this.canvas.room(0, ROOM_DISTANCE, ROOM_HALF, ROOM_ROOF, DARK_FLOOR);
        // The corridors open the walls, so they come last
        this.canvas.corridor(0, -1, CORRIDOR_START, CORRIDOR_END, HUB_FLOOR);
        this.canvas.corridor(1, 0, CORRIDOR_START, CORRIDOR_END, HUB_FLOOR);
        this.canvas.corridor(-1, 0, CORRIDOR_START, CORRIDOR_END, HUB_FLOOR);
        this.canvas.corridor(0, 1, CORRIDOR_START, CORRIDOR_END, HUB_FLOOR);
    }

    // region Rooms
    private void hub() {
        int pillar = 8;
        for (int x : new int[] {-pillar, pillar}) {
            for (int z : new int[] {-pillar, pillar}) {
                this.canvas.fill(new BlockPos(x, 1, z), new BlockPos(x, 4, z), PILLAR);
                this.canvas.set(x, 5, z, StationCanvas.LAMP);
            }
        }
        // A blue ring in the floor around the spawn
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                int flat = x * x + z * z;
                if (flat > 25 && flat <= 36) {
                    this.canvas.set(x, 0, z, StationCanvas.withLamps(x, z, "light_blue_concrete"));
                }
            }
        }
    }

    private void greenhouse() {
        for (int z = -GREENHOUSE_DISTANCE - 4; z <= -GREENHOUSE_DISTANCE + 4; z++) {
            this.canvas.set(0, 0, z, "water[level=0]");
            for (int side = 1; side <= 3; side++) {
                this.canvas.set(-side, 0, z, "farmland[moisture=7]");
                this.canvas.set(side, 0, z, "farmland[moisture=7]");
                this.canvas.set(-side, 1, z, "wheat[age=3]");
                this.canvas.set(side, 1, z, z < -GREENHOUSE_DISTANCE ? "carrots[age=3]" : "potatoes[age=3]");
            }
        }
        for (int x : new int[] {-6, 6}) {
            this.canvas.set(x, 1, -GREENHOUSE_DISTANCE - 2, "oak_sapling[stage=0]");
            this.canvas.set(x, 1, -GREENHOUSE_DISTANCE + 3, "oak_sapling[stage=0]");
        }
        this.canvas.set(3, 1, -GREENHOUSE_DISTANCE + 7, "composter[level=0]");
    }

    private void lab() {
        int wall = ROOM_DISTANCE + ROOM_HALF - 1;
        this.canvas.set(wall, 1, -5, "crafting_table");
        this.canvas.set(wall, 1, -3, "furnace[facing=west,lit=false]");
        this.canvas.set(wall, 1, -2, "blast_furnace[facing=west,lit=false]");
        this.canvas.set(wall, 1, 0, "stonecutter[facing=west]");
        this.canvas.set(wall, 1, 2, "smithing_table");
        this.canvas.set(wall, 1, 4, "brewing_stand");
        this.canvas.set(wall, 1, 5, "water_cauldron[level=3]");
        int shelves = -ROOM_HALF + 1;
        this.canvas.fill(new BlockPos(27, 1, shelves), new BlockPos(35, 2, shelves), "bookshelf");
    }

    private void quarters() {
        // A bed's head lies in the direction it faces: against the west wall
        int head = -ROOM_DISTANCE - ROOM_HALF + 1;
        for (int z : new int[] {-6, -3, 3, 6}) {
            this.canvas.set(head, 1, z, "light_blue_bed[facing=west,occupied=false,part=head]");
            this.canvas.set(head + 1, 1, z, "light_blue_bed[facing=west,occupied=false,part=foot]");
        }
        this.canvas.set(
                STARTER_CHEST.x(),
                STARTER_CHEST.y(),
                STARTER_CHEST.z(),
                "chest[facing=south,type=single,waterlogged=false]");
        this.canvas.set(-29, 1, -7, "crafting_table");
        this.canvas.set(-28, 1, -7, "smoker[facing=south,lit=false]");
        this.canvas.fill(new BlockPos(-32, 1, -1), new BlockPos(-30, 1, 1), "light_blue_carpet");
    }

    private void garage() {
        airlock();
        int gate = ROOM_DISTANCE + ROOM_HALF;
        this.canvas.fill(new BlockPos(-3, 1, gate), new BlockPos(3, 4, gate), StationCanvas.AIR);
        // Drive in front of the gate
        this.canvas.fill(new BlockPos(-3, 0, gate + 1), new BlockPos(3, 0, gate + 3), DARK_FLOOR);
        for (int x : new int[] {-3, 3}) {
            this.canvas.fill(new BlockPos(x, 0, CORRIDOR_END + 2), new BlockPos(x, 0, gate + 3), "yellow_concrete");
        }
        this.canvas.fill(new BlockPos(-7, 1, 25), new BlockPos(-6, 2, 26), "iron_block");
        this.canvas.fill(new BlockPos(6, 1, 25), new BlockPos(7, 1, 26), "iron_block");
    }

    /** The iron door between corridor and garage: the garage is open, so monsters could walk in. */
    private void airlock() {
        int z = CORRIDOR_END;
        this.canvas.fill(new BlockPos(-1, 1, z), new BlockPos(1, 3, z), StationCanvas.WALL);
        this.canvas.set(0, 1, z, "iron_door[facing=south,half=lower,hinge=left,open=false,powered=false]");
        this.canvas.set(0, 2, z, "iron_door[facing=south,half=upper,hinge=left,open=false,powered=false]");
        // Both buttons sit on the wall block beside the door
        this.canvas.set(1, 2, z - 1, "stone_button[face=wall,facing=north,powered=false]");
        this.canvas.set(1, 2, z + 1, "stone_button[face=wall,facing=south,powered=false]");
    }
    // endregion

    // region Outside
    private void solarPanels(int x, int z) {
        this.canvas.fill(new BlockPos(x, 1, z), new BlockPos(x, 3, z), PILLAR);
        this.canvas.fill(
                new BlockPos(x - 3, 4, z - 2), new BlockPos(x + 3, 4, z + 2), "daylight_detector[inverted=false]");
    }

    /** The block only; {@link MoonStation} makes it a working laser. */
    private void laser() {
        BlockPos base = new BlockPos(LASER.x() - 1, LASER.y() - 1, LASER.z() - 1);
        this.canvas.fill(base, new BlockPos(LASER.x() + 1, LASER.y() - 1, LASER.z() + 1), "iron_block");
        this.canvas.set(LASER.x(), LASER.y(), LASER.z(), "blast_furnace[facing=south,lit=false]");
    }

    private void antenna(int x, int z) {
        this.canvas.fill(new BlockPos(x - 1, 1, z - 1), new BlockPos(x + 1, 1, z + 1), "iron_block");
        this.canvas.fill(new BlockPos(x, 2, z), new BlockPos(x, 15, z), "iron_block");
        // The dish: a plate with a raised rim
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int flat = dx * dx + dz * dz;
                if (flat == 0 || flat > 10) continue;
                this.canvas.set(x + dx, flat > 5 ? 13 : 12, z + dz, StationCanvas.WALL);
            }
        }
        this.canvas.set(x, 16, z, StationCanvas.LAMP);
        this.canvas.set(x, 17, z, "end_rod[facing=up]");
    }
    // endregion
}
