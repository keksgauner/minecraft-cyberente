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
package de.datenente.cyberente.flags;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

class FlagDataTest {

    static FlagData flag(FlagMount mount, float yaw) {
        return new FlagData(
                UUID.randomUUID(),
                "world",
                10,
                64,
                -5,
                yaw,
                "de",
                0.2,
                0.3,
                mount,
                UUID.randomUUID(),
                "Ente",
                LocalDateTime.now());
    }

    @Test
    void mastAndPillarHangFromTheTopCenter() {
        for (FlagMount mount : new FlagMount[] {FlagMount.POST, FlagMount.PILLAR}) {
            Location anchor = flag(mount, 90).anchor(null);
            assertEquals(10.5, anchor.getX(), 1e-9);
            assertEquals(65.0, anchor.getY(), 1e-9);
            assertEquals(-4.5, anchor.getZ(), 1e-9);
        }
    }

    @Test
    void wallFlagStartsOnTheClickedFace() {
        // yaw 270 = east: the anchor is on the east face, top edge of the block
        Location east = flag(FlagMount.WALL, 270).anchor(null);
        assertEquals(11.0, east.getX(), 1e-9);
        assertEquals(65.0, east.getY(), 1e-9);
        assertEquals(-4.5, east.getZ(), 1e-9);
        // yaw 180 = north
        Location north = flag(FlagMount.WALL, 180).anchor(null);
        assertEquals(10.5, north.getX(), 1e-9);
        assertEquals(-5.0, north.getZ(), 1e-9);
    }

    @Test
    void wallYawPointsOutOfTheFace() {
        for (BlockFace face : new BlockFace[] {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            FlagData data = flag(FlagMount.WALL, FlagData.yawFor(face));
            assertEquals(face, data.direction());
            assertEquals(face.getModX(), data.directionX());
            assertEquals(face.getModZ(), data.directionZ());
        }
    }

    @Test
    void offsetDependsOnTheMount() {
        assertEquals(WaveAnimation.MAST_OFFSET, flag(FlagMount.POST, 0).offset(), 1e-9);
        assertEquals(0.52, flag(FlagMount.PILLAR, 0).offset(), 1e-9);
        assertEquals(0.02, flag(FlagMount.WALL, 0).offset(), 1e-9);
    }

    @Test
    void unknownMountsArePosts() {
        assertEquals(FlagMount.POST, FlagMount.parse(null));
        assertEquals(FlagMount.POST, FlagMount.parse("rakete"));
        assertEquals(FlagMount.WALL, FlagMount.parse("wall"));
        assertEquals(FlagMount.PILLAR, FlagMount.parse("PILLAR"));
    }

    static Set<FlagData.BlockKey> blocks(int[][] coordinates) {
        Set<FlagData.BlockKey> keys = new HashSet<>();
        for (int[] c : coordinates) keys.add(new FlagData.BlockKey("world", c[0], c[1], c[2]));
        return keys;
    }

    /** 15 × 9 pixels at 0.2 × 0.3 blocks: 3 blocks long, 2.7 blocks high, pointing east (yaw 270). */
    @Test
    void wallClothCoversTheBlocksInFrontOfTheFace() {
        Set<FlagData.BlockKey> cloth = flag(FlagMount.WALL, 270).clothBlocks(15, 9);
        Set<FlagData.BlockKey> expected = new HashSet<>();
        for (int x = 11; x <= 13; x++) {
            for (int y = 62; y <= 64; y++) expected.addAll(blocks(new int[][] {{x, y, -5}}));
        }
        assertEquals(expected, cloth);
    }

    @Test
    void mastClothStartsInsideTheMastColumnButNotInTheTopBlock() {
        Set<FlagData.BlockKey> cloth = flag(FlagMount.POST, 270).clothBlocks(15, 9);
        assertFalse(cloth.contains(new FlagData.BlockKey("world", 10, 64, -5)), "the mast top itself");
        assertTrue(cloth.contains(new FlagData.BlockKey("world", 10, 63, -5)), "next to the mast below the top");
        assertTrue(cloth.contains(new FlagData.BlockKey("world", 13, 62, -5)), "the far bottom corner");
        assertFalse(cloth.contains(new FlagData.BlockKey("world", 14, 64, -5)), "ends before x = 14");
        assertFalse(cloth.contains(new FlagData.BlockKey("world", 11, 61, -5)), "ends above y = 62");
        assertEquals(4 * 3 - 1, cloth.size());
    }

    @Test
    void pillarClothStartsOutsideThePillar() {
        Set<FlagData.BlockKey> cloth = flag(FlagMount.PILLAR, 270).clothBlocks(15, 9);
        assertFalse(cloth.contains(new FlagData.BlockKey("world", 10, 63, -5)), "not inside the pillar");
        assertTrue(cloth.contains(new FlagData.BlockKey("world", 11, 64, -5)));
    }
}
