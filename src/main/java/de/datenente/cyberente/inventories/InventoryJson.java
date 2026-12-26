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
package de.datenente.cyberente.inventories;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Items as JSON files. Unlike {@code JsonFiles} and {@code JsonDocument}, a broken file is an error for the caller and
 * never turns into an empty default.
 */
final class InventoryJson {

    static final String CONTENTS = "base64";
    static final String LEVEL = "level";
    static final String EXP = "xp";

    private InventoryJson() {}

    static JsonObject write(GroupItems items) {
        JsonObject json = new JsonObject();
        json.addProperty(CONTENTS, items.contents());
        json.addProperty(LEVEL, items.level());
        json.addProperty(EXP, items.exp());
        return json;
    }

    /** @throws IOException if the items are missing or broken; older files may lack level and XP */
    static GroupItems items(JsonObject json) throws IOException {
        try {
            JsonElement contents = json.get(CONTENTS);
            if (contents == null || contents.getAsString().isBlank()) throw new IOException("No items in the file");
            return new GroupItems(
                    contents.getAsString(),
                    json.has(LEVEL) ? json.get(LEVEL).getAsInt() : 0,
                    json.has(EXP) ? json.get(EXP).getAsFloat() : 0f);
        } catch (IllegalStateException | UnsupportedOperationException | NumberFormatException ex) {
            throw new IOException("Broken items", ex);
        }
    }

    static JsonObject read(Path file) throws IOException {
        try {
            return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (JsonParseException | IllegalStateException ex) {
            throw new IOException("No valid JSON in " + file, ex);
        }
    }

    /** Writes to the disk next to the file, then swaps it in: a crash never leaves half a file. */
    static void save(Path file, JsonObject json) throws IOException {
        Files.createDirectories(file.getParent());
        Path written = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(
                written,
                json.toString(),
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE,
                StandardOpenOption.SYNC);
        Files.move(written, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
