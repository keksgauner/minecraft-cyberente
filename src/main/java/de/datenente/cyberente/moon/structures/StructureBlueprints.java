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
import java.util.Map;

/**
 * The structures of the moon as block data strings, relative to their center (y = 0 is the ground). Pure data without
 * the Bukkit API, so the layouts can be tested.
 */
final class StructureBlueprints {

    /** Everything fits into this distance from the center: populators may only reach into the next chunk. */
    static final int RADIUS = 8;

    private static final String AIR = StationCanvas.AIR;
    private static final String CHEST = "chest[facing=south,type=single,waterlogged=false]";
    private static final String METAL = "light_gray_concrete";

    private StructureBlueprints() {}

    // region Lander
    /** The lower half of a lander on four legs, a flag next to it. */
    static Map<BlockPos, String> lander() {
        StationCanvas canvas = new StationCanvas();
        for (int x : new int[] {-2, 2}) {
            for (int z : new int[] {-2, 2}) {
                canvas.set(x, 0, z, "smooth_stone");
                canvas.fill(new BlockPos(x, 1, z), new BlockPos(x, 2, z), "polished_andesite");
            }
        }
        canvas.fill(new BlockPos(-2, 3, -2), new BlockPos(2, 4, 2), "yellow_terracotta");
        canvas.fill(new BlockPos(-1, 5, -1), new BlockPos(1, 7, 1), METAL);
        canvas.fill(new BlockPos(0, 5, 0), new BlockPos(0, 6, 1), AIR);
        canvas.set(-1, 6, 0, StationCanvas.GLASS);
        canvas.set(1, 6, 0, StationCanvas.GLASS);
        canvas.set(0, 8, 0, "lightning_rod[facing=up,powered=false,waterlogged=false]");
        // The way up
        canvas.fill(new BlockPos(0, 1, 3), new BlockPos(0, 4, 3), "ladder[facing=south,waterlogged=false]");
        canvas.fill(new BlockPos(0, 1, 2), new BlockPos(0, 2, 2), METAL);
        canvas.set(0, 1, 0, CHEST);

        canvas.fill(new BlockPos(6, 1, 3), new BlockPos(6, 4, 3), "oak_fence");
        canvas.fill(new BlockPos(6, 5, 3), new BlockPos(6, 6, 3), "oak_fence");
        canvas.fill(new BlockPos(7, 5, 3), new BlockPos(8, 5, 3), "orange_wool");
        canvas.fill(new BlockPos(7, 6, 3), new BlockPos(8, 6, 3), "yellow_wool");
        return canvas.blocks();
    }
    // endregion

    // region Probe
    /** A probe that hit the ground: a small crater with the wreck and its lost solar panels. */
    static Map<BlockPos, String> probe() {
        StationCanvas canvas = new StationCanvas();
        int radius = 5;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                int flat = x * x + z * z;
                if (flat > radius * radius) continue;
                int depth = (int) Math.round(3.0 * (1 - (double) flat / (radius * radius)));
                canvas.set(x, -depth, z, flat <= 6 ? "blackstone" : "tuff");
                canvas.fill(new BlockPos(x, 1 - depth, z), new BlockPos(x, 6, z), AIR);
            }
        }
        canvas.fill(new BlockPos(-1, -2, -1), new BlockPos(1, 0, 0), METAL);
        canvas.set(0, -1, 0, "redstone_block");
        canvas.set(0, 1, -1, "lightning_rod[facing=up,powered=false,waterlogged=false]");
        canvas.set(1, 0, 0, "magma_block");
        canvas.set(0, -2, 1, CHEST);
        canvas.set(-3, 0, -2, "daylight_detector[inverted=false,power=0]");
        canvas.set(3, 0, 2, "daylight_detector[inverted=false,power=0]");
        canvas.set(-2, 0, 3, METAL);
        return canvas.blocks();
    }
    // endregion

    // region Outpost
    /** A small dome that nobody has used for a long time: broken panes, cobwebs, no light. */
    static Map<BlockPos, String> outpost() {
        int radius = 7;
        StationCanvas canvas = new StationCanvas();
        canvas.dome(0, 0, radius, METAL);
        for (Map.Entry<BlockPos, String> block : Map.copyOf(canvas.blocks()).entrySet()) {
            BlockPos pos = block.getKey();
            boolean broken = Math.floorMod(pos.x() * 7 + pos.y() * 13 + pos.z() * 5, 6) == 0;
            if (block.getValue().equals(StationCanvas.LAMP)) canvas.set(pos.x(), pos.y(), pos.z(), "gray_concrete");
            if (block.getValue().equals(StationCanvas.GLASS) && broken) canvas.set(pos.x(), pos.y(), pos.z(), AIR);
        }
        // The door, open to the moon
        canvas.fill(new BlockPos(-1, 1, radius - 2), new BlockPos(1, 2, radius), AIR);

        canvas.set(-4, 1, -2, "light_gray_bed[facing=west,occupied=false,part=head]");
        canvas.set(-3, 1, -2, "light_gray_bed[facing=west,occupied=false,part=foot]");
        canvas.set(0, 1, -5, CHEST);
        canvas.set(2, 1, -4, "crafting_table");
        canvas.set(3, 1, -3, "furnace[facing=south,lit=false]");
        canvas.fill(new BlockPos(4, 1, 0), new BlockPos(4, 2, 1), "bookshelf");
        canvas.set(4, 3, 0, "cobweb");
        canvas.set(-4, 1, 1, "cobweb");
        canvas.set(-2, 3, -4, "cobweb");
        return canvas.blocks();
    }
    // endregion

    // region Monolith and grotto
    /** A black slab, 1 : 4 : 9. */
    static Map<BlockPos, String> monolith() {
        StationCanvas canvas = new StationCanvas();
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                int flat = x * x + z * z;
                if (flat > 27) continue;
                canvas.set(x, 0, z, flat > 18 ? "polished_blackstone" : "smooth_basalt");
                canvas.fill(new BlockPos(x, 1, z), new BlockPos(x, 10, z), AIR);
            }
        }
        canvas.fill(new BlockPos(-2, 1, 0), new BlockPos(1, 9, 0), "black_concrete");
        return canvas.blocks();
    }

    /** A hollow ball of amethyst below the ground; a shaft with a ladder leads down. */
    static Map<BlockPos, String> grotto() {
        StationCanvas canvas = new StationCanvas();
        int radius = 7;
        int center = -10;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    int distance = x * x + y * y + z * z;
                    if (distance > radius * radius) continue;
                    boolean shell = distance > (radius - 1) * (radius - 1);
                    boolean lining = !shell && distance > (radius - 2) * (radius - 2);
                    canvas.set(x, center + y, z, shell ? "calcite" : lining ? lining(x, y, z) : AIR);
                }
            }
        }
        int floor = center - radius + 3;
        for (int[] place : new int[][] {{2, 1}, {-2, 2}, {1, 3}, {-3, -1}, {3, -1}}) {
            canvas.set(place[0], floor - 1, place[1], "amethyst_block");
            canvas.set(place[0], floor, place[1], "amethyst_cluster[facing=up,waterlogged=false]");
        }
        canvas.set(0, floor - 1, 2, StationCanvas.LAMP);
        canvas.fill(new BlockPos(-1, floor + 1, -1), new BlockPos(1, 3, 1), AIR);
        canvas.fill(new BlockPos(0, floor - 1, -2), new BlockPos(0, 0, -2), "calcite");
        canvas.fill(new BlockPos(0, floor, -1), new BlockPos(0, 0, -1), "ladder[facing=south,waterlogged=false]");
        canvas.fill(new BlockPos(-1, floor - 1, -1), new BlockPos(1, floor - 1, 1), "amethyst_block");
        canvas.set(2, floor - 1, -2, "amethyst_block");
        canvas.set(2, floor, -2, CHEST);
        return canvas.blocks();
    }

    private static String lining(int x, int y, int z) {
        return Math.floorMod(x * 31 + y * 17 + z * 11, 23) == 0 ? "budding_amethyst" : "amethyst_block";
    }
    // endregion
}
