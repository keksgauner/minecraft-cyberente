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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Collects the blocks of the station (block data strings) and knows its basic shapes: domes, rooms and corridors.
 * Later shapes replace earlier ones. y = 0 is the floor; everything indoors is explicit air, so terrain is removed.
 */
public final class StationCanvas {

    public static final String AIR = "air";
    public static final String WALL = "white_concrete";
    public static final String GLASS = "glass";
    public static final String LAMP = "sea_lantern";
    public static final String FOUNDATION = "end_stone";

    /** Every this many blocks (x and z) a floor or roof has a lamp: no dark spots, no monsters indoors. */
    static final int LAMP_SPACING = 4;

    /** Half the outer width of a corridor (walls included) and the height of its roof. */
    static final int CORRIDOR_HALF_WIDTH = 2;

    static final int CORRIDOR_ROOF = 4;

    private final Map<BlockPos, String> blocks = new LinkedHashMap<>();

    public Map<BlockPos, String> blocks() {
        return Collections.unmodifiableMap(this.blocks);
    }

    public void set(int x, int y, int z, String block) {
        this.blocks.put(new BlockPos(x, y, z), block);
    }

    /** Fills a box, both corners included; the first corner has the smaller coordinates. */
    public void fill(BlockPos from, BlockPos to, String block) {
        for (int x = from.x(); x <= to.x(); x++) {
            for (int y = from.y(); y <= to.y(); y++) {
                for (int z = from.z(); z <= to.z(); z++) {
                    set(x, y, z, block);
                }
            }
        }
    }

    /** The floor block at this place: a lamp in the grid, otherwise the material. */
    static String withLamps(int x, int z, String material) {
        boolean lamp = Math.floorMod(x, LAMP_SPACING) == 0 && Math.floorMod(z, LAMP_SPACING) == 0;
        return lamp ? LAMP : material;
    }

    /** A half sphere of glass with a solid base and ribs along both axes. */
    public void dome(int centerX, int centerZ, int radius, String floor) {
        int outer = radius * radius;
        int inner = (radius - 1) * (radius - 1);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int flat = dx * dx + dz * dz;
                if (flat > outer) continue;
                int x = centerX + dx;
                int z = centerZ + dz;
                set(x, 0, z, withLamps(x, z, floor));
                for (int y = 1; flat + y * y <= outer; y++) {
                    boolean shell = flat + y * y > inner;
                    boolean solid = y <= 1 || dx == 0 || dz == 0;
                    set(x, y, z, !shell ? AIR : solid ? WALL : GLASS);
                }
            }
        }
    }

    /** A square room with windows and a lit roof; {@code half} is the distance from the center to the walls. */
    void room(int centerX, int centerZ, int half, int roof, String floor) {
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                set(x, 0, z, withLamps(x, z, floor));
                set(x, roof, z, withLamps(x, z, WALL));
                boolean wallX = Math.abs(dx) == half;
                boolean wallZ = Math.abs(dz) == half;
                for (int y = 1; y < roof; y++) {
                    set(x, y, z, wallX || wallZ ? wall(wallX, wallZ, wallX ? dz : dx, y) : AIR);
                }
            }
        }
    }

    private static String wall(boolean wallX, boolean wallZ, int along, int y) {
        boolean corner = wallX && wallZ;
        boolean window = !corner && (y == 2 || y == 3) && Math.floorMod(along, LAMP_SPACING) != 0;
        return window ? GLASS : WALL;
    }

    /**
     * A straight corridor away from the hub, open at both ends.
     *
     * @param directionX -1, 0 or 1; the other direction must be 0
     * @param from distance from the hub center where it starts
     * @param to distance where it ends (inclusive)
     */
    void corridor(int directionX, int directionZ, int from, int to, String floor) {
        for (int distance = from; distance <= to; distance++) {
            for (int side = -CORRIDOR_HALF_WIDTH; side <= CORRIDOR_HALF_WIDTH; side++) {
                int x = directionX * distance + Math.abs(directionZ) * side;
                int z = directionZ * distance + Math.abs(directionX) * side;
                boolean wall = Math.abs(side) == CORRIDOR_HALF_WIDTH;
                set(x, 0, z, withLamps(x, z, floor));
                for (int y = 1; y < CORRIDOR_ROOF; y++) {
                    set(x, y, z, wall ? WALL : AIR);
                }
                set(x, CORRIDOR_ROOF, z, wall ? WALL : GLASS);
            }
        }
    }

    /** Solid ground below every floor block, also over caves. */
    void foundation() {
        for (BlockPos pos : List.copyOf(this.blocks.keySet())) {
            if (pos.y() == 0) this.blocks.putIfAbsent(new BlockPos(pos.x(), -1, pos.z()), FOUNDATION);
        }
    }
}
