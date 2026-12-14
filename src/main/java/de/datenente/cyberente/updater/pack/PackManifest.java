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
package de.datenente.cyberente.updater.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import de.datenente.cyberente.updater.Version;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads the version of an installed Bedrock pack ({@code .mcpack}): {@code header.version} in its
 * {@code manifest.json}, e.g. {@code [3, 0, 2]}. The release workflow checks that it equals the tag.
 */
public final class PackManifest {

    static final String MANIFEST = "manifest.json";
    static final String FOLDER_SEPARATOR = "/";
    static final String HEADER = "header";
    static final String VERSION = "version";

    /** Largest manifest read; real ones have a few hundred bytes. */
    static final int MAX_MANIFEST_BYTES = 64 * 1024;

    private PackManifest() {}

    /** The version of the pack file; empty if it does not exist or has no readable manifest. Blocking I/O. */
    public static Optional<Version> read(Path mcpack) throws IOException {
        if (!Files.isRegularFile(mcpack)) return Optional.empty();
        try (ZipFile zip = new ZipFile(mcpack.toFile())) {
            Optional<? extends ZipEntry> entry = zip.stream()
                    .filter(candidate -> isManifest(candidate.getName()))
                    .min(Comparator.comparingInt(
                            candidate -> candidate.getName().length()));
            if (entry.isEmpty()) return Optional.empty();
            try (InputStream input = zip.getInputStream(entry.get())) {
                byte[] bytes = input.readNBytes(MAX_MANIFEST_BYTES + 1);
                if (bytes.length > MAX_MANIFEST_BYTES) return Optional.empty();
                return version(new String(bytes, StandardCharsets.UTF_8));
            }
        }
    }

    static boolean isManifest(String name) {
        return name.equals(MANIFEST) || name.endsWith(FOLDER_SEPARATOR + MANIFEST);
    }

    /** {@code header.version} of a manifest; empty if missing or not a list of numbers. */
    public static Optional<Version> version(String json) {
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) return Optional.empty();
            JsonElement header = root.getAsJsonObject().get(HEADER);
            if (header == null || !header.isJsonObject()) return Optional.empty();
            JsonElement version = ((JsonObject) header).get(VERSION);
            if (version == null || !version.isJsonArray()) return Optional.empty();
            return numbers(version.getAsJsonArray());
        } catch (JsonParseException ex) {
            // A broken manifest counts like a missing one: the installed version is unknown
            return Optional.empty();
        }
    }

    static Optional<Version> numbers(JsonArray array) {
        int[] numbers = new int[array.size()];
        for (int i = 0; i < numbers.length; i++) {
            JsonElement number = array.get(i);
            if (!number.isJsonPrimitive() || !number.getAsJsonPrimitive().isNumber()) return Optional.empty();
            numbers[i] = number.getAsInt();
        }
        try {
            return Optional.of(Version.of(numbers));
        } catch (IllegalArgumentException ex) {
            // Fewer than two numbers
            return Optional.empty();
        }
    }
}
