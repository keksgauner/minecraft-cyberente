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
package de.datenente.cyberente.utils.configuration;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reading JSON from the jar and from the plugin folder, the pattern behind {@code flags.json},
 * {@code death-messages.json}, {@code messages.json} (bundled file, overridden by the plugin folder) and
 * {@code help.json} (jar only). Problems are logged and give an empty result, the files are never deleted.
 */
public final class JsonFiles {

    /** Folder in the jar ({@code src/main/resources/storage}) that holds the bundled JSON files. */
    public static final String RESOURCE_FOLDER = "/storage/";

    private JsonFiles() {}

    /** A JSON object bundled in the jar under {@link #RESOURCE_FOLDER}; empty (logged) if missing or broken. */
    public static Optional<JsonObject> resource(String name, Logger logger) {
        return resource(JsonFiles.class, name, logger);
    }

    /**
     * Like {@link #resource(String, Logger)}, from the jar of another plugin.
     *
     * @param owner a class of the plugin whose jar holds the file
     */
    public static Optional<JsonObject> resource(Class<?> owner, String name, Logger logger) {
        try (InputStream resource = owner.getResourceAsStream(RESOURCE_FOLDER + name)) {
            if (resource == null) {
                logger.warning("Bundled " + name + " is missing");
                return Optional.empty();
            }
            return Optional.of(parse(new InputStreamReader(resource, StandardCharsets.UTF_8)));
        } catch (IOException | JsonParseException | IllegalStateException ex) {
            logger.log(Level.WARNING, "Could not read the bundled " + name, ex);
            return Optional.empty();
        }
    }

    /** A JSON object from the plugin folder; empty if the file does not exist or is broken (logged). */
    public static Optional<JsonObject> file(Path file, Logger logger) {
        if (Files.notExists(file)) return Optional.empty();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return Optional.of(parse(reader));
        } catch (IOException | JsonParseException | IllegalStateException ex) {
            logger.log(Level.WARNING, "Could not read " + file, ex);
            return Optional.empty();
        }
    }

    /** Writes {@code content} if the file does not exist yet, so server admins find it. */
    public static void createIfMissing(Path file, String content, Logger logger) {
        if (Files.exists(file)) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not create " + file, ex);
        }
    }

    /** Writes pretty-printed JSON (UTF-8, without HTML escaping). */
    public static void write(Path file, JsonElement json, Logger logger) {
        String text = new GsonBuilder()
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .create()
                .toJson(json);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text + "\n", StandardCharsets.UTF_8);
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not write " + file, ex);
        }
    }

    static JsonObject parse(Reader reader) {
        JsonElement element = JsonParser.parseReader(reader);
        return element.isJsonNull() ? new JsonObject() : element.getAsJsonObject();
    }
}
