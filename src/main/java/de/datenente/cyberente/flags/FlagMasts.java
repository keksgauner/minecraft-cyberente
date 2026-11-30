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

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/** Blocks a flag can hang on: fences, walls, bars, chains, end rods and lightning rods. */
public final class FlagMasts {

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
}
