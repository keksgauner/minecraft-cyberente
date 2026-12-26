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
package de.datenente.cyberente.commands.help;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Short player guides for features without a command of their own, shown by {@code /cyberente help <topic>}.
 * The topics come from {@code help.json} in the jar (not a config), a plugin that builds on CyberEnte can add its own
 * ({@link #add}): fixed MiniMessage lines without player input; literal angle brackets are escaped with a backslash. {@code docs/help.md} holds the same topics for
 * reading outside the game.
 */
public final class HelpTopics {

    static final String RESOURCE = "help.json";

    /**
     * One help topic: English lower-case name for the command, German aliases, the permission needed to see
     * it ({@code null} = everyone), title and the text lines.
     */
    public record Topic(
            String name, List<String> aliases, @Nullable String permission, String title, List<String> lines) {

        /** Name and aliases, everything {@code /cyberente help <topic>} accepts. */
        public List<String> keys() {
            return Stream.concat(Stream.of(this.name), this.aliases.stream()).toList();
        }

        /** Whether a sender with these permissions may see the topic. */
        public boolean visibleFor(Predicate<String> hasPermission) {
            return this.permission == null || hasPermission.test(this.permission);
        }
    }

    private final List<Topic> topics;

    HelpTopics(List<Topic> topics) {
        this.topics = new CopyOnWriteArrayList<>(topics);
    }

    /** The topics of CyberEnte. */
    public static HelpTopics bundled(Logger logger) {
        return new HelpTopics(load(HelpTopics.class, logger));
    }

    /**
     * Adds the topics of another plugin. Call it in its {@code onEnable}: the names go into the command tree, which is
     * built after all plugins are enabled. A topic with a name or alias that is taken is left out (logged).
     *
     * @param owner a class of that plugin, its jar holds {@code storage/help.json}
     */
    public synchronized void add(Class<?> owner, Logger logger) {
        for (Topic topic : load(owner, logger)) {
            if (topic.keys().stream().anyMatch(key -> find(key).isPresent())) {
                logger.warning("Help topic '" + topic.name() + "' is left out, its name or an alias is taken");
                continue;
            }
            this.topics.add(topic);
        }
    }

    private static List<Topic> load(Class<?> owner, Logger logger) {
        JsonObject root = JsonFiles.resource(owner, RESOURCE, logger)
                .orElseThrow(() -> new IllegalStateException(RESOURCE + " is missing or broken in the jar"));
        List<Topic> topics = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray("topics")) {
            JsonObject topic = element.getAsJsonObject();
            JsonElement permission = topic.get("permission");
            topics.add(new Topic(
                    topic.get("name").getAsString(),
                    strings(topic, "aliases"),
                    permission == null || permission.isJsonNull() ? null : permission.getAsString(),
                    topic.get("title").getAsString(),
                    strings(topic, "lines")));
        }
        return List.copyOf(topics);
    }

    static List<String> strings(JsonObject object, String member) {
        List<String> values = new ArrayList<>();
        object.getAsJsonArray(member).forEach(value -> values.add(value.getAsString()));
        return List.copyOf(values);
    }

    /** All topics in display order. */
    public List<Topic> all() {
        return List.copyOf(this.topics);
    }

    /** All topic names in display order. */
    public List<String> names() {
        return this.topics.stream().map(Topic::name).toList();
    }

    /** The topics a sender with these permissions may see, in display order. */
    public List<Topic> visible(Predicate<String> hasPermission) {
        return this.topics.stream()
                .filter(topic -> topic.visibleFor(hasPermission))
                .toList();
    }

    /** The topic with this name or alias, ignoring case. */
    public Optional<Topic> find(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        return this.topics.stream()
                .filter(topic -> topic.name().equals(key) || topic.aliases().contains(key))
                .findFirst();
    }
}
