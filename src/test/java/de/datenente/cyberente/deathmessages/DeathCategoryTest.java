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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeathCategoryTest {

    static final DeathCategory.Killer NONE = DeathCategory.Killer.NONE;

    @Test
    void environment() {
        assertEquals("fall", DeathCategory.of("minecraft:fall", NONE, false));
        assertEquals("lava", DeathCategory.of("lava", NONE, false));
        assertEquals("fire", DeathCategory.of("on_fire", NONE, false));
        assertEquals("drown", DeathCategory.of("drown", NONE, false));
        assertEquals("void", DeathCategory.of("out_of_world", NONE, false));
        assertEquals("suffocate", DeathCategory.of("in_wall", NONE, false));
        assertEquals("generic", DeathCategory.of("magic", NONE, false));
    }

    @Test
    void killers() {
        // A creeper explosion is an explosion, a zombie hit a mob death, a player always wins
        assertEquals("explosion", DeathCategory.of("explosion", DeathCategory.Killer.MOB, false));
        assertEquals("mob", DeathCategory.of("mob_attack", DeathCategory.Killer.MOB, false));
        assertEquals("player", DeathCategory.of("lava", DeathCategory.Killer.PLAYER, true));
        assertEquals("space", DeathCategory.of("fall", DeathCategory.Killer.MOB, true));
    }

    @Test
    void bundledMessagesCoverAllCategories() throws Exception {
        JsonObject messages;
        String resource = JsonFiles.RESOURCE_FOLDER + DeathMessages.FILE_NAME;
        try (InputStream in = DeathMessages.class.getResourceAsStream(resource)) {
            assertNotNull(in);
            messages = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject()
                    .getAsJsonObject("messages");
        }
        Set<String> categories = new java.util.HashSet<>(DeathCategory.BY_DAMAGE_TYPE.values());
        categories.addAll(Set.of(DeathCategory.MOB, DeathCategory.PLAYER, DeathCategory.SPACE, DeathCategory.GENERIC));
        for (String category : categories) {
            assertTrue(messages.has(category), "no messages for " + category);
            assertTrue(messages.getAsJsonArray(category).size() >= 4, "too few messages for " + category);
        }
        for (String mobOrPlayer : Set.of("mob", "player")) {
            messages.getAsJsonArray(mobOrPlayer)
                    .forEach(line -> assertTrue(line.getAsString().contains("{killer}"), line.getAsString()));
        }
    }

    @Test
    void neverTheSameMessageTwiceInARow(@TempDir Path folder) {
        DeathMessages messages = new DeathMessages(Logger.getLogger("test"), folder);
        messages.load();
        assertTrue(messages.size() > 50);
        UUID player = UUID.randomUUID();
        String previous = messages.pick("fall", player).orElseThrow();
        for (int i = 0; i < 200; i++) {
            String next = messages.pick("fall", player).orElseThrow();
            assertNotEquals(previous, next);
            previous = next;
        }
        // Unknown category: generic
        assertTrue(messages.pick("does_not_exist", player).isPresent());
    }
}
