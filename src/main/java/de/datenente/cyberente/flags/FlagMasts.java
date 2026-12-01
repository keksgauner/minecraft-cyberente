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

import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/**
 * Blocks a flag can hang on:
 *
 * <ul>
 *   <li>{@link FlagMount#POST}: the top of a thin mast (fences, walls, bars, chains, end rods,
 *       lightning rods),
 *   <li>{@link FlagMount#PILLAR}: the top face of a column of at least {@link #MIN_HEIGHT} full
 *       blocks,
 *   <li>{@link FlagMount#WALL}: a side face of a full block in a wall at least {@link #MIN_HEIGHT}
 *       blocks high.
 * </ul>
 *
 * <p>Full blocks are solid and occluding (stone, planks, wool …; no glass, slabs, stairs, leaves).
 */
public final class FlagMasts {

    /** Pillars and walls need at least this many full blocks on top of each other. */
    public static final int MIN_HEIGHT = 3;

    private FlagMasts() {}

    public static boolean isMast(Material material) {
        return Tag.FENCES.isTagged(material)
                || Tag.WALLS.isTagged(material)
                || Tag.BARS.isTagged(material)
                || Tag.CHAINS.isTagged(material)
                || Tag.LIGHTNING_RODS.isTagged(material)
                || material == Material.END_ROD;
    }

    /** A mast block with no further mast block on top of it. */
    public static boolean isMastTop(Block block) {
        return isMast(block.getType())
                && !isMast(block.getRelative(BlockFace.UP).getType());
    }

    /** A full block (not a thin mast). */
    public static boolean isFull(Material material) {
        return material.isSolid() && material.isOccluding() && !isMast(material);
    }

    /** Top block of a column of at least {@link #MIN_HEIGHT} full blocks. */
    public static boolean isPillarTop(Block block) {
        return isFull(block.getType())
                && !isFull(block.getRelative(BlockFace.UP).getType())
                && 1 + run(block, BlockFace.DOWN, MIN_HEIGHT - 1) >= MIN_HEIGHT;
    }

    /** A full block in a vertical run of at least {@link #MIN_HEIGHT} full blocks (itself included). */
    public static boolean isWall(Block block) {
        if (!isFull(block.getType())) return false;
        int up = run(block, BlockFace.UP, MIN_HEIGHT - 1);
        return 1 + up + run(block, BlockFace.DOWN, MIN_HEIGHT - 1 - up) >= MIN_HEIGHT;
    }

    /**
     * How a flag would hang when the given face of the block is clicked: a thin mast top (any face)
     * wins, then a pillar top (top face), then a wall (side face).
     */
    public static Optional<FlagMount> mountFor(Block block, BlockFace face) {
        if (isMastTop(block)) return Optional.of(FlagMount.POST);
        if (face == BlockFace.UP && isPillarTop(block)) return Optional.of(FlagMount.PILLAR);
        if (isHorizontal(face) && isWall(block)) return Optional.of(FlagMount.WALL);
        return Optional.empty();
    }

    /** Whether the flag still has something to hang on. */
    public static boolean isValid(Block block, FlagMount mount) {
        return switch (mount) {
            case POST -> isMast(block.getType());
            case PILLAR -> isPillarTop(block);
            case WALL -> isFull(block.getType());
        };
    }

    static boolean isHorizontal(BlockFace face) {
        return face == BlockFace.NORTH || face == BlockFace.EAST || face == BlockFace.SOUTH || face == BlockFace.WEST;
    }

    /** Full blocks next to {@code block} in {@code direction}, counting at most {@code max}. */
    static int run(Block block, BlockFace direction, int max) {
        int count = 0;
        Block next = block;
        while (count < max) {
            next = next.getRelative(direction);
            if (!isFull(next.getType())) break;
            count++;
        }
        return count;
    }
}
