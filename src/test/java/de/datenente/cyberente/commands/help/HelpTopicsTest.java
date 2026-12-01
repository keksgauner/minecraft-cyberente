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
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

class HelpTopicsTest {

    @Test
    void everyTopicHasNameTitleAndText() {
        for (HelpTopics.Topic topic : HelpTopics.TOPICS) {
            assertTrue(topic.name().matches("[a-z]+"), topic.name());
            assertFalse(topic.title().isBlank(), topic.name());
            assertFalse(topic.lines().isEmpty(), topic.name());
        }
        assertEquals(HelpTopics.TOPICS.size(), new HashSet<>(HelpTopics.names()).size(), "Themen doppelt");
    }

    @Test
    void linesAreValidMiniMessage() {
        MiniMessage strict = MiniMessage.builder().strict(true).build();
        for (HelpTopics.Topic topic : HelpTopics.TOPICS) {
            for (String line : topic.lines()) {
                assertDoesNotThrow(() -> strict.deserialize("<gray>" + line + "</gray>"), line);
            }
        }
    }

    @Test
    void findIgnoresCase() {
        assertEquals("flags", HelpTopics.find("Flags").orElseThrow().name());
        assertEquals("flags", HelpTopics.find("Flaggen").orElseThrow().name());
        assertTrue(HelpTopics.completions(permission -> true).containsAll(List.of("car", "auto")));
        assertTrue(HelpTopics.find("gibtsnicht").isEmpty());
    }

    @Test
    void topicsNeedTheirPermission() {
        assertTrue(HelpTopics.names().containsAll(List.of("flags", "car", "sit")));
        List<String> withoutPermissions = HelpTopics.visible(permission -> false).stream()
                .map(HelpTopics.Topic::name)
                .toList();
        assertFalse(withoutPermissions.contains("flags"));
        assertFalse(withoutPermissions.contains("car"));
        assertTrue(withoutPermissions.contains("sit"));
        assertFalse(HelpTopics.completions(permission -> false).contains("flaggen"));
    }

    @Test
    void docsDescribeEveryTopic() throws IOException {
        String docs = Files.readString(Path.of("docs/help.md"), StandardCharsets.UTF_8);
        for (String name : HelpTopics.names()) {
            assertTrue(docs.contains("`/cyberente help " + name + "`"), "docs/help.md fehlt: " + name);
        }
    }
}
