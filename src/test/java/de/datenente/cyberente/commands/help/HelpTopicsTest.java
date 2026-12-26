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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

class HelpTopicsTest {

    static final Logger LOGGER = Logger.getLogger(HelpTopicsTest.class.getName());

    final HelpTopics topics = HelpTopics.bundled(LOGGER);

    @Test
    void everyTopicHasNameTitleAndText() {
        for (HelpTopics.Topic topic : this.topics.all()) {
            assertTrue(topic.name().matches("[a-z]+"), topic.name());
            assertFalse(topic.title().isBlank(), topic.name());
            assertFalse(topic.lines().isEmpty(), topic.name());
        }
        assertEquals(this.topics.all().size(), new HashSet<>(this.topics.names()).size(), "Themen doppelt");
    }

    @Test
    void linesAreValidMiniMessage() {
        MiniMessage strict = MiniMessage.builder().strict(true).build();
        for (HelpTopics.Topic topic : this.topics.all()) {
            for (String line : topic.lines()) {
                assertDoesNotThrow(() -> strict.deserialize("<gray>" + line + "</gray>"), line);
            }
        }
    }

    @Test
    void findIgnoresCase() {
        assertEquals("flags", this.topics.find("Flags").orElseThrow().name());
        assertEquals("flags", this.topics.find("Flaggen").orElseThrow().name());
        assertEquals(
                List.of("car", "auto"), this.topics.find("auto").orElseThrow().keys());
        assertTrue(this.topics.find("gibtsnicht").isEmpty());
    }

    @Test
    void topicsNeedTheirPermission() {
        assertTrue(this.topics.names().containsAll(List.of("flags", "car", "sit")));
        List<String> withoutPermissions = this.topics.visible(permission -> false).stream()
                .map(HelpTopics.Topic::name)
                .toList();
        assertFalse(withoutPermissions.contains("flags"));
        assertFalse(withoutPermissions.contains("car"));
        assertTrue(withoutPermissions.contains("sit"));
    }

    /** Another plugin with the same topics as here: every name is taken. */
    @Test
    void addedTopicsNeedAFreeName() {
        int before = this.topics.all().size();
        this.topics.add(HelpTopics.class, LOGGER);
        assertEquals(before, this.topics.all().size());

        HelpTopics empty = new HelpTopics(List.of());
        empty.add(HelpTopics.class, LOGGER);
        assertEquals(this.topics.names(), empty.names());
    }

    @Test
    void docsDescribeEveryTopic() throws IOException {
        String docs = Files.readString(Path.of("docs/help.md"), StandardCharsets.UTF_8);
        for (String name : this.topics.names()) {
            assertTrue(docs.contains("`/cyberente help " + name + "`"), "docs/help.md fehlt: " + name);
        }
    }
}
