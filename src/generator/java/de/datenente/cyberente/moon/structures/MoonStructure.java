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
import java.util.Map;

/**
 * The structures of the moon. Their blocks become the templates of the datapack ({@link StructureTemplates}); where
 * they stand and what is in their chests is written in {@code src/main/resources/moon-datapack}.
 */
enum MoonStructure {
    LANDER("lander", StructureBlueprints.lander()),
    PROBE("probe", StructureBlueprints.probe()),
    OUTPOST("outpost", StructureBlueprints.outpost()),
    MONOLITH("monolith", StructureBlueprints.monolith()),
    GROTTO("grotto", StructureBlueprints.grotto());

    static final String NAMESPACE = "cyberente";

    private final String id;
    private final Map<BlockPos, String> blocks;

    MoonStructure(String id, Map<BlockPos, String> blocks) {
        this.id = id;
        this.blocks = blocks;
    }

    /** The name of the template and of the pool: {@code cyberente:moon/<id>}. */
    String id() {
        return this.id;
    }

    Map<BlockPos, String> blocks() {
        return this.blocks;
    }

    /** The loot table of the chest. */
    String lootTable() {
        return NAMESPACE + ":chests/moon_" + this.id;
    }

    /** The lowest layer, relative to the ground: the start height of the structure in the datapack. */
    int lowest() {
        return this.blocks.keySet().stream().mapToInt(BlockPos::y).min().orElse(0);
    }
}
