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
package de.datenente.cyberente.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.utils.LegacyCodes;
import de.datenente.cyberente.utils.PlayerFormatting;
import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class SignCommandTest {

    static String plain(String raw) {
        return PlainTextComponentSerializer.plainText()
                .serialize(PlayerFormatting.parseStyle(LegacyCodes.toMiniMessage(raw)));
    }

    @Test
    void gradientRunsOverAllLines() {
        TextColor black = TextColor.color(0x000000);
        TextColor white = TextColor.color(0xFFFFFF);
        List<String> lines = SignCommand.gradient(List.of("ab", "", "cd"), black, white);
        assertEquals("<gradient:#000000:#555555>ab</gradient>", lines.get(0));
        assertEquals("", lines.get(1));
        assertEquals("<gradient:#AAAAAA:#FFFFFF>cd</gradient>", lines.get(2));
        assertEquals("cd", plain(lines.get(2)));
    }

    @Test
    void escapedTextStaysPlain() {
        for (String text : List.of("Tom & Jerry", "&cnicht rot", "<red>kein Tag</red>", "a && b")) {
            assertEquals(text, plain(PlayerFormatting.escape(text)));
        }
    }

    @Test
    void colors() {
        assertEquals(NamedTextColor.GOLD, SignCommand.color("gold"));
        assertEquals(TextColor.color(0xFF8800), SignCommand.color("#FF8800"));
        assertNull(SignCommand.color("lila"));
        assertTrue(SignCommand.COLOR_SUGGESTIONS.contains("red"));
    }
}
