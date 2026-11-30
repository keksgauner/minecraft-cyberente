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
package de.datenente.cyberente.deathmessages;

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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The death messages: the bundled {@code death-messages.json}, then
 * {@code plugins/CyberEnte/death-messages.json} (a category there replaces the bundled one, its
 * {@code mode} wins).
 *
 * <pre>
 * { "mode": "append", "messages": { "fall": ["{player} hat die Schwerkraft unterschätzt."], … } }
 * </pre>
 */
public final class DeathMessages {

    /** {@code append}: vanilla message plus the joke below; {@code replace}: only the joke. */
    public enum Mode {
        APPEND,
        REPLACE
    }

    static final String FILE_NAME = "death-messages.json";
    static final String DEFAULT_FILE = "{\n  \"mode\": \"append\",\n  \"messages\": {}\n}\n";

    final Logger logger;
    final Path file;

    volatile Map<String, List<String>> messages = Map.of();
    volatile Mode mode = Mode.APPEND;

    /** Last message per player, so the same one does not come twice in a row. */
    final Map<UUID, String> last = new ConcurrentHashMap<>();

    public DeathMessages(Logger logger, Path dataDirectory) {
        this.logger = logger;
        this.file = dataDirectory.resolve(FILE_NAME);
    }

    public void load() {
        Map<String, List<String>> loaded = new HashMap<>();
        Mode loadedMode = Mode.APPEND;
        try (InputStream resource = DeathMessages.class.getResourceAsStream("/" + FILE_NAME)) {
            if (resource != null) {
                loadedMode = read(new InputStreamReader(resource, StandardCharsets.UTF_8), loaded, loadedMode);
            }
        } catch (IOException | JsonParseException | IllegalStateException ex) {
            this.logger.log(Level.WARNING, "Could not read the bundled " + FILE_NAME, ex);
        }
        try {
            if (Files.notExists(this.file)) {
                Files.createDirectories(this.file.getParent());
                Files.writeString(this.file, DEFAULT_FILE, StandardCharsets.UTF_8);
            }
            try (Reader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
                loadedMode = read(reader, loaded, loadedMode);
            }
        } catch (IOException | JsonParseException | IllegalStateException ex) {
            this.logger.log(Level.WARNING, "Could not read " + this.file + ", using the bundled messages", ex);
        }
        this.messages = Map.copyOf(loaded);
        this.mode = loadedMode;
    }

    Mode read(Reader reader, Map<String, List<String>> target, Mode current) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        Mode result = current;
        if (root.has("mode")) {
            try {
                result = Mode.valueOf(root.get("mode").getAsString().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                this.logger.warning(
                        "Unknown death message mode '" + root.get("mode").getAsString() + "'");
            }
        }
        if (root.has("messages")) {
            for (Map.Entry<String, JsonElement> entry :
                    root.getAsJsonObject("messages").entrySet()) {
                List<String> lines = new ArrayList<>();
                entry.getValue().getAsJsonArray().forEach(line -> lines.add(line.getAsString()));
                if (!lines.isEmpty()) target.put(entry.getKey().toLowerCase(Locale.ROOT), List.copyOf(lines));
            }
        }
        return result;
    }

    public Mode mode() {
        return this.mode;
    }

    /**
     * A random message of the category (falls back to {@code generic}), not the same as this
     * player's last one if there is a choice.
     */
    public Optional<String> pick(String category, UUID player) {
        List<String> candidates = this.messages.getOrDefault(category, this.messages.get(DeathCategory.GENERIC));
        if (candidates == null || candidates.isEmpty()) return Optional.empty();
        String last = this.last.get(player);
        // Immutable lists do not accept indexOf(null)
        int previous = last == null ? -1 : candidates.indexOf(last);
        int index;
        if (candidates.size() > 1 && previous >= 0) {
            // Any other index: draw from size - 1 and skip the previous one
            index = ThreadLocalRandom.current().nextInt(candidates.size() - 1);
            if (index >= previous) index++;
        } else {
            index = ThreadLocalRandom.current().nextInt(candidates.size());
        }
        String message = candidates.get(index);
        this.last.put(player, message);
        return Optional.of(message);
    }

    /** Player left: forget their last message. */
    public void forget(UUID player) {
        this.last.remove(player);
    }

    public int size() {
        return this.messages.values().stream().mapToInt(List::size).sum();
    }
}
