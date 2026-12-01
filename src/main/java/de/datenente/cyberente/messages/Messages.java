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
package de.datenente.cyberente.messages;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import de.datenente.cyberente.utils.Message;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.Nullable;

/**
 * All texts players see, from {@code messages.json}: the bundled file in the jar, overridden by
 * {@code plugins/CyberEnte/messages.json}. Keys missing there are added on load, so new texts of an update
 * show up for editing. Values are MiniMessage strings (or lists of them); {@code {0}}, {@code {1}} … are
 * filled like {@link Message#text(String, Object...)}, as placeholders, never parsed.
 */
public final class Messages {

    static final String FILE_NAME = "messages.json";

    final Logger logger;
    final @Nullable Path file;

    volatile Map<String, List<String>> texts = Map.of();

    public Messages(Logger logger, @Nullable Path dataDirectory) {
        this.logger = logger;
        this.file = dataDirectory == null ? null : dataDirectory.resolve(FILE_NAME);
    }

    /** Only the bundled texts, without a file in the plugin folder (tests). */
    public static Messages bundled(Logger logger) {
        Messages messages = new Messages(logger, null);
        messages.load();
        return messages;
    }

    // region Loading
    public void load() {
        Map<String, List<String>> bundled = new LinkedHashMap<>();
        try (InputStream resource = Messages.class.getResourceAsStream("/" + FILE_NAME)) {
            if (resource != null) read(new InputStreamReader(resource, StandardCharsets.UTF_8), bundled);
        } catch (IOException | JsonParseException | IllegalStateException ex) {
            this.logger.log(Level.SEVERE, "Could not read the bundled " + FILE_NAME, ex);
        }
        Map<String, List<String>> merged = new LinkedHashMap<>(bundled);
        if (this.file != null) {
            Map<String, List<String>> custom = new LinkedHashMap<>();
            boolean readable = true;
            try {
                if (Files.exists(this.file)) {
                    try (Reader reader = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
                        read(reader, custom);
                    }
                }
            } catch (IOException | JsonParseException | IllegalStateException ex) {
                readable = false;
                this.logger.log(Level.WARNING, "Could not read " + this.file + ", using the bundled texts", ex);
            }
            custom.forEach((key, value) -> {
                if (bundled.containsKey(key)) {
                    merged.put(key, value);
                } else {
                    this.logger.warning("Unknown key '" + key + "' in " + this.file + " is ignored");
                }
            });
            if (readable && !custom.keySet().containsAll(bundled.keySet())) write(merged);
        }
        this.texts = Map.copyOf(merged);
    }

    static void read(Reader reader, Map<String, List<String>> target) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            List<String> lines = new ArrayList<>();
            if (entry.getValue().isJsonArray()) {
                entry.getValue().getAsJsonArray().forEach(line -> lines.add(line.getAsString()));
            } else {
                lines.add(entry.getValue().getAsString());
            }
            target.put(entry.getKey(), List.copyOf(lines));
        }
    }

    void write(Map<String, List<String>> merged) {
        JsonObject root = new JsonObject();
        merged.forEach((key, lines) -> {
            if (lines.size() == 1) {
                root.add(key, new JsonPrimitive(lines.getFirst()));
            } else {
                JsonArray array = new JsonArray();
                lines.forEach(array::add);
                root.add(key, array);
            }
        });
        try {
            Files.createDirectories(this.file.getParent());
            Files.writeString(
                    this.file,
                    new GsonBuilder()
                                    .setPrettyPrinting()
                                    .disableHtmlEscaping()
                                    .create()
                                    .toJson(root) + "\n",
                    StandardCharsets.UTF_8);
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not write " + this.file, ex);
        }
    }
    // endregion

    // region Texts
    /** All keys, in file order. */
    public List<String> keys() {
        return List.copyOf(this.texts.keySet());
    }

    /** The lines of a key; a missing key gives the key itself, so the gap is visible in the game. */
    public List<String> rawLines(String key) {
        List<String> lines = this.texts.get(key);
        if (lines == null) {
            this.logger.warning("Missing message key '" + key + "'");
            return List.of(key);
        }
        return lines;
    }

    /** The MiniMessage text of a key; lists are joined with line breaks. */
    public String raw(String key) {
        return String.join("\n", rawLines(key));
    }

    public Component text(String key, Object... replacements) {
        return Message.text(raw(key), replacements);
    }

    public List<Component> lines(String key, Object... replacements) {
        return rawLines(key).stream()
                .map(line -> Message.text(line, replacements))
                .toList();
    }

    public void send(CommandSender receiver, String key, Object... replacements) {
        receiver.sendMessage(text(key, replacements));
    }

    public void broadcast(String key, Object... replacements) {
        Component message = text(key, replacements);
        Bukkit.getOnlinePlayers().forEach(player -> player.sendMessage(message));
    }
    // endregion
}
