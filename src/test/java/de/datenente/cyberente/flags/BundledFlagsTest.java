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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.DyeColor;
import org.junit.jupiter.api.Test;

/**
 * Checks the bundled flags.json without a server: the plugin would skip broken designs with
 * only a log warning, this catches them at build time.
 */
class BundledFlagsTest {

    static final Set<String> EU_STATES = Set.of(
            "be", "bg", "dk", "de", "ee", "fi", "fr", "gr", "ie", "it", "hr", "lv", "lt", "lu", "mt", "nl", "at", "pl",
            "pt", "ro", "se", "sk", "si", "es", "cz", "hu", "cy");

    /** Vanilla banner pattern keys (minecraft:banner_pattern registry). */
    static final Set<String> PATTERNS = Set.of(
            "base",
            "square_bottom_left",
            "square_bottom_right",
            "square_top_left",
            "square_top_right",
            "stripe_bottom",
            "stripe_top",
            "stripe_left",
            "stripe_right",
            "stripe_center",
            "stripe_middle",
            "stripe_downright",
            "stripe_downleft",
            "small_stripes",
            "cross",
            "straight_cross",
            "triangle_bottom",
            "triangle_top",
            "triangles_bottom",
            "triangles_top",
            "diagonal_left",
            "diagonal_up_right",
            "diagonal_up_left",
            "diagonal_right",
            "circle",
            "rhombus",
            "half_vertical",
            "half_horizontal",
            "half_vertical_right",
            "half_horizontal_bottom",
            "border",
            "curly_border",
            "gradient",
            "gradient_up",
            "bricks",
            "globe",
            "creeper",
            "skull",
            "flower",
            "mojang",
            "piglin",
            "flow",
            "guster");

    static final int MAX_DISPLAYS = 128;

    static JsonObject bundled() throws Exception {
        String resource = JsonFiles.RESOURCE_FOLDER + FlagDesigns.FILE_NAME;
        try (InputStream in = FlagDesigns.class.getResourceAsStream(resource)) {
            assertNotNull(in, "flags.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    @Test
    void allEuStatesAreThere() throws Exception {
        Set<String> ids = bundled().keySet();
        for (String state : EU_STATES) assertTrue(ids.contains(state), "missing EU state " + state);
    }

    @Test
    void everyDesignIsValid() throws Exception {
        for (Map.Entry<String, JsonElement> entry : bundled().entrySet()) {
            String id = entry.getKey();
            JsonObject design = entry.getValue().getAsJsonObject();
            assertTrue(FlagDesigns.ID_PATTERN.matcher(id).matches(), id + ": id");
            assertTrue(design.has("name"), id + ": name");

            List<List<FlagGrid.Run<String>>> columns;
            if (design.has("stripes")) {
                JsonObject stripes = design.getAsJsonObject("stripes");
                List<String> colors = new ArrayList<>();
                stripes.getAsJsonArray("colors").forEach(color -> colors.add(block(id, color.getAsString())));
                int width = design.get("width").getAsInt();
                int height = design.get("height").getAsInt();
                columns = stripes.get("direction").getAsString().equals("vertical")
                        ? FlagGrid.verticalStripes(width, height, colors)
                        : FlagGrid.horizontalStripes(width, height, colors);
            } else {
                JsonObject palette = design.getAsJsonObject("palette");
                palette.entrySet().forEach(color -> block(id, color.getValue().getAsString()));
                List<List<String>> rows = new ArrayList<>();
                for (JsonElement row : design.getAsJsonArray("rows")) {
                    List<String> pixels = new ArrayList<>();
                    for (char pixel : row.getAsString().toCharArray()) {
                        assertTrue(palette.has(String.valueOf(pixel)), id + ": '" + pixel + "' not in palette");
                        pixels.add(String.valueOf(pixel));
                    }
                    rows.add(pixels);
                }
                columns = FlagGrid.fromRows(rows);
            }
            assertTrue(FlagGrid.displayCount(columns) <= MAX_DISPLAYS, id + ": too many displays");

            JsonObject banner = design.getAsJsonObject("banner");
            assertNotNull(banner, id + ": banner");
            dye(id, banner.get("base").getAsString());
            for (JsonElement element : banner.getAsJsonArray("patterns")) {
                assertEquals(2, element.getAsJsonArray().size(), id + ": pattern");
                String pattern = element.getAsJsonArray().get(0).getAsString();
                assertTrue(PATTERNS.contains(pattern), id + ": unknown banner pattern " + pattern);
                dye(id, element.getAsJsonArray().get(1).getAsString());
            }
        }
    }

    /** Concrete of a dye color, e.g. {@code light_blue_concrete}. */
    static String block(String id, String material) {
        assertTrue(material.endsWith("_concrete"), id + ": " + material + " is no concrete");
        dye(id, material.substring(0, material.length() - "_concrete".length()));
        return material;
    }

    static void dye(String id, String color) {
        try {
            DyeColor.valueOf(color.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new AssertionError(id + ": unknown color " + color, ex);
        }
    }
}
