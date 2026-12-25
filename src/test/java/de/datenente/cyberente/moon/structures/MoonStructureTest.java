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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.moon.station.BlockPos;
import de.datenente.cyberente.moon.terrain.MoonBiome;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class MoonStructureTest {

    static final String DATA = "/moon-datapack/data/cyberente/";

    static JsonObject json(String path) throws IOException {
        try (InputStream in = MoonStructureTest.class.getResourceAsStream(DATA + path)) {
            assertNotNull(in, path);
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    static boolean hasChest(MoonStructure structure) {
        return structure.blocks().values().stream()
                .anyMatch(block -> StructureTemplates.name(block).equals("chest"));
    }

    // region Blueprints
    @Test
    void everyMaterialExists() {
        for (MoonStructure structure : MoonStructure.values()) {
            for (String block : new HashSet<>(structure.blocks().values())) {
                assertNotNull(
                        Material.getMaterial(StructureTemplates.name(block).toUpperCase(Locale.ROOT)),
                        structure + " " + block);
            }
        }
    }

    @Test
    void everyStructureIsNoWiderThanTheSitesExpect() {
        for (MoonStructure structure : MoonStructure.values()) {
            for (BlockPos pos : structure.blocks().keySet()) {
                assertTrue(Math.abs(pos.x()) <= StructureBlueprints.RADIUS, structure + " " + pos);
                assertTrue(Math.abs(pos.z()) <= StructureBlueprints.RADIUS, structure + " " + pos);
                assertTrue(pos.y() >= -20 && pos.y() <= 12, structure + " " + pos);
            }
        }
        assertEquals(StructureSites.REACH, 2 * StructureBlueprints.RADIUS);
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
    // endregion

    // region Templates
    @Test
    void aBlockWithPropertiesBecomesAStateOfThePalette() {
        assertEquals(Map.of("Name", "minecraft:tuff"), StructureTemplates.state("tuff"));
        assertEquals(
                Map.of("Name", "minecraft:ladder", "Properties", Map.of("facing", "south", "waterlogged", "false")),
                StructureTemplates.state("ladder[facing=south,waterlogged=false]"));
    }

    @Test
    void aTemplateStartsAtZeroAndHoldsEveryBlock() {
        for (MoonStructure structure : MoonStructure.values()) {
            Map<String, Object> template = StructureTemplates.template(structure);
            List<?> size = (List<?>) template.get("size");
            List<?> blocks = (List<?>) template.get("blocks");
            List<?> palette = (List<?>) template.get("palette");
            assertEquals(structure.blocks().size(), blocks.size(), structure.toString());
            long chests = 0;
            for (Object block : blocks) {
                Map<?, ?> entry = (Map<?, ?>) block;
                List<?> pos = (List<?>) entry.get("pos");
                for (int axis = 0; axis < 3; axis++) {
                    int value = (Integer) pos.get(axis);
                    assertTrue(value >= 0 && value < (Integer) size.get(axis), structure + " " + pos);
                }
                assertTrue((Integer) entry.get("state") < palette.size(), structure + " " + pos);
                if (entry.containsKey("nbt")) chests++;
            }
            assertEquals(hasChest(structure) ? 1 : 0, chests, structure.toString());
        }
    }

    @Test
    void theBuildWritesEveryTemplateAsCompressedNbt() throws IOException {
        for (MoonStructure structure : MoonStructure.values()) {
            String path = DATA + "structure/moon/" + structure.id() + ".nbt";
            try (InputStream in = MoonStructureTest.class.getResourceAsStream(path)) {
                assertNotNull(in, path);
                DataInputStream data = new DataInputStream(new GZIPInputStream(in));
                assertEquals(10, data.readByte(), "the root is a compound");
                assertEquals("", data.readUTF());
                assertEquals(3, data.readByte(), "the first entry is an int");
                assertEquals("DataVersion", data.readUTF());
                assertEquals(StructureTemplates.DATA_VERSION, data.readInt());
            }
        }
    }
    // endregion

    // region Datapack
    @Test
    void everyStructureIsCompleteInTheDatapack() throws IOException {
        Set<String> biomes = Arrays.stream(MoonBiome.values())
                .map(biome -> biome.key().toString())
                .collect(Collectors.toSet());
        Set<String> used = new HashSet<>();
        for (MoonStructure structure : MoonStructure.values()) {
            String key = "cyberente:moon/" + structure.id();
            JsonObject definition = json("worldgen/structure/moon_" + structure.id() + ".json");
            assertEquals(key, definition.get("start_pool").getAsString());
            assertEquals(
                    "#cyberente:has_structure/moon_" + structure.id(),
                    definition.get("biomes").getAsString());
            // The second layer of a template is put on the ground, so the lowest one decides how deep it starts
            assertEquals(
                    structure.lowest(),
                    definition.getAsJsonObject("start_height").get("absolute").getAsInt(),
                    structure.toString());

            JsonObject pool = json("worldgen/template_pool/moon/" + structure.id() + ".json");
            JsonObject element =
                    pool.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("element");
            assertEquals(key, element.get("location").getAsString());

            JsonObject tag = json("tags/worldgen/biome/has_structure/moon_" + structure.id() + ".json");
            assertFalse(tag.getAsJsonArray("values").isEmpty(), structure.toString());
            for (JsonElement biome : tag.getAsJsonArray("values")) {
                assertTrue(biomes.contains(biome.getAsString()), structure + " " + biome);
                used.add(biome.getAsString());
            }

            if (hasChest(structure)) {
                String table = structure.lootTable().replace("cyberente:", "loot_table/") + ".json";
                assertFalse(json(table).getAsJsonArray("pools").isEmpty(), table);
            }
        }
        assertEquals(biomes, used, "every biome has a structure");
    }

    @Test
    void theStructureSetListsEveryStructure() throws IOException {
        JsonObject set = json("worldgen/structure_set/moon_structures.json");
        Set<String> listed = new HashSet<>();
        for (JsonElement entry : set.getAsJsonArray("structures")) {
            listed.add(entry.getAsJsonObject().get("structure").getAsString());
        }
        Set<String> expected = Arrays.stream(MoonStructure.values())
                .map(structure -> "cyberente:moon_" + structure.id())
                .collect(Collectors.toSet());
        assertEquals(expected, listed);
        // A template reaches up to 16 blocks out of its chunk, so two starts need room for two of them
        JsonObject placement = set.getAsJsonObject("placement");
        assertTrue(placement.get("separation").getAsInt() * 16 > 2 * StructureSites.REACH);
    }
    // endregion
}
