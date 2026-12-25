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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns the blueprints into the structure templates of the datapack ({@code data/cyberente/structure/moon/*.nbt}). The
 * build runs this ({@code generateMoonTemplates}), so the blueprints stay the only place where the blocks are written.
 */
final class StructureTemplates {

    /** The data version of Minecraft 26.2; a newer server updates older templates on its own. */
    static final int DATA_VERSION = 4903;

    private static final String MINECRAFT = "minecraft:";
    private static final String CHEST = "chest";

    private static final Comparator<BlockPos> LAYERS =
            Comparator.comparingInt(BlockPos::y).thenComparingInt(BlockPos::x).thenComparingInt(BlockPos::z);

    private StructureTemplates() {}

    /** Writes one template per structure into the folder given as the only argument. */
    public static void main(String[] args) throws IOException {
        Path folder = Path.of(args[0]);
        Files.createDirectories(folder);
        for (MoonStructure structure : MoonStructure.values()) {
            Files.write(folder.resolve(structure.id() + ".nbt"), NbtWriter.compressed(template(structure)));
        }
    }

    /** The template as the game stores it; its corner with the lowest coordinates is the origin. */
    static Map<String, Object> template(MoonStructure structure) {
        TreeMap<BlockPos, String> blocks = new TreeMap<>(LAYERS);
        blocks.putAll(structure.blocks());
        BlockPos min = corner(blocks, Math::min);
        BlockPos max = corner(blocks, Math::max);

        List<String> states = new ArrayList<>();
        List<Object> placed = new ArrayList<>();
        blocks.forEach((pos, block) -> {
            if (!states.contains(block)) states.add(block);
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("pos", List.of(pos.x() - min.x(), pos.y() - min.y(), pos.z() - min.z()));
            entry.put("state", states.indexOf(block));
            if (name(block).equals(CHEST))
                entry.put("nbt", Map.of("id", MINECRAFT + CHEST, "LootTable", structure.lootTable()));
            placed.add(entry);
        });

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("DataVersion", DATA_VERSION);
        root.put("size", List.of(max.x() - min.x() + 1, max.y() - min.y() + 1, max.z() - min.z() + 1));
        root.put("palette", states.stream().map(StructureTemplates::state).toList());
        root.put("blocks", placed);
        root.put("entities", List.of());
        return root;
    }

    private interface Pick {
        int of(int first, int second);
    }

    private static BlockPos corner(TreeMap<BlockPos, String> blocks, Pick pick) {
        BlockPos corner = blocks.firstKey();
        for (BlockPos pos : blocks.keySet()) {
            corner = new BlockPos(
                    pick.of(corner.x(), pos.x()), pick.of(corner.y(), pos.y()), pick.of(corner.z(), pos.z()));
        }
        return corner;
    }

    /** The block without its properties: {@code chest[facing=south]} is {@code chest}. */
    static String name(String block) {
        int properties = block.indexOf('[');
        return properties < 0 ? block : block.substring(0, properties);
    }

    /** {@code chest[facing=south]} as a block state of the palette. */
    static Map<String, Object> state(String block) {
        Map<String, Object> state = new LinkedHashMap<>();
        String name = name(block);
        state.put("Name", MINECRAFT + name);
        if (name.length() == block.length()) return state;
        Map<String, Object> properties = new LinkedHashMap<>();
        for (String property :
                block.substring(name.length() + 1, block.length() - 1).split(",")) {
            int equals = property.indexOf('=');
            properties.put(property.substring(0, equals), property.substring(equals + 1));
        }
        state.put("Properties", properties);
        return state;
    }
}
