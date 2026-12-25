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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.moon.station.BlockPos;
import de.datenente.cyberente.moon.terrain.MoonBiome;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class MoonStructureTest {

    /** Tools in the loot are always single. */
    static final int MAX_STACK = 64;

    static String name(String block) {
        int properties = block.indexOf('[');
        return properties < 0 ? block : block.substring(0, properties);
    }

    @Test
    void everyMaterialExists() {
        for (MoonStructure structure : MoonStructure.values()) {
            for (String block : new HashSet<>(structure.blocks().values())) {
                assertNotNull(Material.getMaterial(name(block).toUpperCase(Locale.ROOT)), structure + " " + block);
            }
        }
    }

    @Test
    void everyStructureFitsIntoTheChunksAPopulatorMayChange() {
        for (MoonStructure structure : MoonStructure.values()) {
            for (BlockPos pos : structure.blocks().keySet()) {
                assertTrue(Math.abs(pos.x()) <= StructureBlueprints.RADIUS, structure + " " + pos);
                assertTrue(Math.abs(pos.z()) <= StructureBlueprints.RADIUS, structure + " " + pos);
                assertTrue(pos.y() >= -20 && pos.y() <= 12, structure + " " + pos);
            }
        }
    }

    @Test
    void structuresWithLootHaveExactlyOneChest() {
        for (MoonStructure structure : MoonStructure.values()) {
            long chests = structure.blocks().values().stream()
                    .filter(block -> name(block).equals("chest"))
                    .count();
            assertEquals(structure.loot().isEmpty() ? 0 : 1, chests, structure.toString());
            for (MoonStructure.Loot loot : structure.loot()) {
                assertTrue(loot.min() >= 1 && loot.min() <= loot.max(), structure + " " + loot);
                assertTrue(loot.max() <= MAX_STACK, structure + " " + loot);
                assertTrue(loot.chance() > 0 && loot.chance() <= 1, structure + " " + loot);
            }
        }
    }

    @Test
    void theGrottoCanBeEnteredAndLeftByItsLadder() {
        var grotto = MoonStructure.GROTTO.blocks();
        int rungs = 0;
        for (int y = 0; grotto.getOrDefault(new BlockPos(0, y, -1), "").startsWith("ladder"); y--) {
            assertEquals("calcite", grotto.get(new BlockPos(0, y, -2)), "wall behind the ladder at " + y);
            assertEquals("air", grotto.get(new BlockPos(0, y, 0)), "room in front of the ladder at " + y);
            rungs++;
        }
        assertTrue(rungs > 10, "rungs: " + rungs);
        // Below the last rung there is a floor
        assertEquals("amethyst_block", grotto.get(new BlockPos(0, -rungs, -1)));
    }

    @Test
    void everyBiomeHasStructuresAndEveryStructureABiome() {
        Set<MoonStructure> used = EnumSet.noneOf(MoonStructure.class);
        for (MoonBiome biome : MoonBiome.values()) {
            assertFalse(MoonStructure.in(biome).isEmpty(), biome.toString());
            used.addAll(MoonStructure.in(biome));
        }
        assertEquals(EnumSet.allOf(MoonStructure.class), used);
    }

    @Test
    void structuresAreRareNeverTouchAndNeverStandAtTheStation() {
        int found = 0;
        int range = 300;
        for (int x = -range; x < range; x++) {
            for (int z = -range; z < range; z++) {
                if (!StructureGrid.hasStructure(42, x, z)) continue;
                found++;
                assertTrue(Math.max(Math.abs(x), Math.abs(z)) > StructureGrid.CLEAR_CHUNKS, x + " " + z);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        assertFalse(StructureGrid.hasStructure(42, x + dx, z + dz), x + " " + z);
                    }
                }
            }
        }
        int cells = (2 * range / StructureGrid.CELL) * (2 * range / StructureGrid.CELL);
        assertTrue(found > cells * 0.6 && found <= cells * 1.1, "found " + found + " in " + cells + " cells");
    }
}
