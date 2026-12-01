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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.banner.PatternType;

/**
 * Loads the flag designs: the bundled {@code flags.json} resource, then
 * {@code plugins/CyberEnte/flags.json} (same format, entries replace bundled ones with the same
 * id). Broken designs are skipped with a warning.
 *
 * <pre>
 * "de": {
 *   "name": "Deutschland",
 *   "stripes": { "direction": "horizontal", "colors": ["black_concrete", "red_concrete", "yellow_concrete"] },
 *   "width": 15, "height": 9,
 *   "banner": { "base": "red", "patterns": [["stripe_top", "black"], ["stripe_bottom", "yellow"]] }
 * }
 * "ch": { "name": "Schweiz", "palette": { "R": "red_concrete", "W": "white_concrete" }, "rows": ["RRRR", …], "banner": … }
 * </pre>
 */
public final class FlagDesigns {

    static final String FILE_NAME = "flags.json";
    static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_-]{1,32}");
    static final int MAX_SIZE = 64;
    static final int DEFAULT_WIDTH = 15;
    static final int DEFAULT_HEIGHT = 9;

    final Logger logger;
    final Path file;
    final int maxDisplays;

    volatile Map<String, FlagDesign> designs = Map.of();
    /** Bundled designs not replaced by the server's file: only these are in the resource pack. */
    volatile Set<String> resourcePackIds = Set.of();

    public FlagDesigns(Logger logger, Path dataDirectory, int maxDisplays) {
        this.logger = logger;
        this.file = dataDirectory.resolve(FILE_NAME);
        this.maxDisplays = maxDisplays;
    }

    // region Loading and queries
    public void load() {
        Map<String, FlagDesign> loaded = new LinkedHashMap<>();
        try (InputStream resource = FlagDesigns.class.getResourceAsStream("/" + FILE_NAME)) {
            if (resource == null) {
                this.logger.warning("Bundled " + FILE_NAME + " is missing.");
            } else {
                read(new InputStreamReader(resource, StandardCharsets.UTF_8), "bundled " + FILE_NAME, loaded);
            }
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not read the bundled " + FILE_NAME, ex);
        }

        Set<String> bundledIds = new HashSet<>(loaded.keySet());
        Map<String, FlagDesign> custom = new LinkedHashMap<>();
        try {
            if (Files.notExists(this.file)) {
                Files.createDirectories(this.file.getParent());
                Files.writeString(this.file, "{}\n", StandardCharsets.UTF_8);
            }
            try (Reader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
                read(reader, this.file.toString(), custom);
            }
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not read " + this.file, ex);
        }
        loaded.putAll(custom);
        bundledIds.removeAll(custom.keySet());

        this.designs = Map.copyOf(loaded);
        this.resourcePackIds = Set.copyOf(bundledIds);
        this.logger.info("Loaded " + loaded.size() + " flag designs: " + String.join(", ", ids()));
    }

    /**
     * Whether the resource pack has a model for the design (Bedrock players see it): the designs
     * bundled with the plugin, unless the server's {@code flags.json} replaces them.
     */
    public boolean inResourcePack(String id) {
        return this.resourcePackIds.contains(id.toLowerCase(Locale.ROOT));
    }

    public Optional<FlagDesign> get(String id) {
        return Optional.ofNullable(this.designs.get(id.toLowerCase(Locale.ROOT)));
    }

    public List<FlagDesign> all() {
        return this.designs.values().stream()
                .sorted(Comparator.comparing(FlagDesign::id))
                .toList();
    }

    public List<String> ids() {
        return all().stream().map(FlagDesign::id).toList();
    }
    // endregion

    // region Parsing
    void read(Reader reader, String source, Map<String, FlagDesign> target) {
        JsonObject root;
        try {
            JsonElement element = JsonParser.parseReader(reader);
            if (element.isJsonNull()) return;
            root = element.getAsJsonObject();
        } catch (JsonParseException | IllegalStateException ex) {
            this.logger.warning("Could not parse " + source + ": " + ex.getMessage());
            return;
        }
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String id = entry.getKey().toLowerCase(Locale.ROOT);
            try {
                FlagDesign design = parse(id, entry.getValue().getAsJsonObject());
                target.put(id, design);
            } catch (RuntimeException ex) {
                this.logger.warning(
                        "Skipping flag design '" + entry.getKey() + "' in " + source + ": " + ex.getMessage());
            }
        }
    }

    FlagDesign parse(String id, JsonObject json) {
        if (!ID_PATTERN.matcher(id).matches()) throw new IllegalArgumentException("invalid id (a-z, 0-9, _ and -)");
        String name = json.has("name") ? json.get("name").getAsString() : id;

        List<List<FlagGrid.Run<Material>>> columns;
        int width;
        int height;
        if (json.has("stripes")) {
            JsonObject stripes = json.getAsJsonObject("stripes");
            width = json.has("width") ? json.get("width").getAsInt() : DEFAULT_WIDTH;
            height = json.has("height") ? json.get("height").getAsInt() : DEFAULT_HEIGHT;
            checkSize(width, height);
            List<Material> colors = new ArrayList<>();
            for (JsonElement color : stripes.getAsJsonArray("colors")) colors.add(block(color.getAsString()));
            String direction = stripes.has("direction")
                    ? stripes.get("direction").getAsString().toLowerCase(Locale.ROOT)
                    : "horizontal";
            columns = switch (direction) {
                case "horizontal" -> FlagGrid.horizontalStripes(width, height, colors);
                case "vertical" -> FlagGrid.verticalStripes(width, height, colors);
                default -> throw new IllegalArgumentException("unknown stripe direction '" + direction + "'");
            };
        } else if (json.has("rows") && json.has("palette")) {
            Map<Character, Material> palette = new HashMap<>();
            for (Map.Entry<String, JsonElement> entry :
                    json.getAsJsonObject("palette").entrySet()) {
                if (entry.getKey().length() != 1) {
                    throw new IllegalArgumentException("palette keys must be single characters");
                }
                palette.put(entry.getKey().charAt(0), block(entry.getValue().getAsString()));
            }
            List<List<Material>> rows = new ArrayList<>();
            for (JsonElement rowElement : json.getAsJsonArray("rows")) {
                String row = rowElement.getAsString();
                List<Material> pixels = new ArrayList<>(row.length());
                for (char pixel : row.toCharArray()) {
                    Material material = palette.get(pixel);
                    if (material == null) throw new IllegalArgumentException("'" + pixel + "' is not in the palette");
                    pixels.add(material);
                }
                rows.add(pixels);
            }
            columns = FlagGrid.fromRows(rows);
            width = columns.size();
            height = rows.size();
            checkSize(width, height);
        } else {
            throw new IllegalArgumentException("needs either 'stripes' or 'palette' + 'rows'");
        }

        if (!json.has("banner")) throw new IllegalArgumentException("'banner' is missing");
        JsonObject banner = json.getAsJsonObject("banner");
        DyeColor base = dye(banner.get("base").getAsString());
        List<org.bukkit.block.banner.Pattern> patterns = new ArrayList<>();
        if (banner.has("patterns")) {
            for (JsonElement element : banner.getAsJsonArray("patterns")) {
                JsonArray pattern = element.getAsJsonArray();
                if (pattern.size() != 2) throw new IllegalArgumentException("banner patterns are [pattern, color]");
                patterns.add(new org.bukkit.block.banner.Pattern(
                        dye(pattern.get(1).getAsString()),
                        patternType(pattern.get(0).getAsString())));
            }
        }

        FlagDesign design = new FlagDesign(id, name, width, height, columns, base, List.copyOf(patterns));
        if (design.displayCount() > this.maxDisplays) {
            throw new IllegalArgumentException(
                    "needs " + design.displayCount() + " displays, the limit is " + this.maxDisplays);
        }
        return design;
    }

    static void checkSize(int width, int height) {
        if (width < 1 || height < 1 || width > MAX_SIZE || height > MAX_SIZE) {
            throw new IllegalArgumentException("width and height must be between 1 and " + MAX_SIZE);
        }
    }

    static Material block(String name) {
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isBlock() || material.isAir()) {
            throw new IllegalArgumentException("'" + name + "' is not a block");
        }
        return material;
    }

    static DyeColor dye(String name) {
        try {
            return DyeColor.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("'" + name + "' is not a dye color");
        }
    }

    static PatternType patternType(String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        PatternType type = key == null
                ? null
                : RegistryAccess.registryAccess()
                        .getRegistry(RegistryKey.BANNER_PATTERN)
                        .get(key);
        if (type == null) throw new IllegalArgumentException("'" + name + "' is not a banner pattern");
        return type;
    }
    // endregion
}
