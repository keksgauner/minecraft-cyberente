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
import de.datenente.cyberente.moon.terrain.MoonBiome;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.bukkit.Material;

/** The structures of the moon with their loot. */
enum MoonStructure {
    LANDER(
            StructureBlueprints.lander(),
            List.of(
                    new Loot(Material.BREAD, 2, 6, 1),
                    new Loot(Material.IRON_INGOT, 2, 6, 0.8),
                    new Loot(Material.GOLD_INGOT, 1, 4, 0.6),
                    new Loot(Material.OAK_SAPLING, 1, 2, 0.4),
                    new Loot(Material.CLOCK, 1, 1, 0.3))),
    PROBE(
            StructureBlueprints.probe(),
            List.of(
                    new Loot(Material.REDSTONE, 4, 12, 1),
                    new Loot(Material.COPPER_INGOT, 3, 10, 0.9),
                    new Loot(Material.IRON_INGOT, 2, 5, 0.7),
                    new Loot(Material.COMPASS, 1, 1, 0.3))),
    OUTPOST(
            StructureBlueprints.outpost(),
            List.of(
                    new Loot(Material.BREAD, 1, 5, 0.9),
                    new Loot(Material.TORCH, 4, 12, 0.9),
                    new Loot(Material.WHEAT_SEEDS, 2, 6, 0.6),
                    new Loot(Material.IRON_PICKAXE, 1, 1, 0.4),
                    new Loot(Material.GLASS, 4, 12, 0.6),
                    new Loot(Material.DIAMOND, 1, 2, 0.2))),
    MONOLITH(StructureBlueprints.monolith(), List.of()),
    GROTTO(
            StructureBlueprints.grotto(),
            List.of(
                    new Loot(Material.AMETHYST_SHARD, 4, 12, 1),
                    new Loot(Material.DIAMOND, 1, 3, 0.4),
                    new Loot(Material.EMERALD, 1, 4, 0.5)));

    /** One kind of item in the chest, there with this chance. */
    record Loot(Material material, int min, int max, double chance) {}

    private final Map<BlockPos, String> blocks;
    private final List<Loot> loot;

    MoonStructure(Map<BlockPos, String> blocks, List<Loot> loot) {
        this.blocks = blocks;
        this.loot = loot;
    }

    Map<BlockPos, String> blocks() {
        return this.blocks;
    }

    List<Loot> loot() {
        return this.loot;
    }

    /** What can stand in a biome. */
    static List<MoonStructure> in(MoonBiome biome) {
        return switch (biome) {
            case HIGHLANDS -> List.of(LANDER, OUTPOST, PROBE);
            case MARE -> List.of(LANDER, PROBE, MONOLITH);
            case ICE -> List.of(OUTPOST, PROBE);
            case CRYSTAL -> List.of(GROTTO, MONOLITH);
        };
    }

    static MoonStructure pick(MoonBiome biome, RandomGenerator random) {
        List<MoonStructure> possible = in(biome);
        return possible.get(random.nextInt(possible.size()));
    }
}
