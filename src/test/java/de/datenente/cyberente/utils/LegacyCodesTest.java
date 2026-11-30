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
package de.datenente.cyberente.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class LegacyCodesTest {

    @Test
    void plainTextStaysTheSame() {
        assertEquals("Hallo Welt", LegacyCodes.toMiniMessage("Hallo Welt"));
        assertEquals("", LegacyCodes.toMiniMessage(""));
    }

    @Test
    void colorCodes() {
        assertEquals("<red>Hallo", LegacyCodes.toMiniMessage("&cHallo"));
        assertEquals("<red>Hallo", LegacyCodes.toMiniMessage("&CHallo"));
        assertEquals("<black>a<white>b", LegacyCodes.toMiniMessage("&0a&fb"));
        assertEquals("<dark_aqua>x", LegacyCodes.toMiniMessage("&3x"));
    }

    @Test
    void decorationsAndReset() {
        assertEquals("<b><i><u><st><obf><reset>", LegacyCodes.toMiniMessage("&l&o&n&m&k&r"));
    }

    @Test
    void hexColors() {
        assertEquals("<#ff8800>Hallo", LegacyCodes.toMiniMessage("&#ff8800Hallo"));
        assertEquals("<#FF8800>x", LegacyCodes.toMiniMessage("&#FF8800x"));
        // Not six hex digits: stays text
        assertEquals("&#ff88", LegacyCodes.toMiniMessage("&#ff88"));
        assertEquals("&#gg0000x", LegacyCodes.toMiniMessage("&#gg0000x"));
    }

    @Test
    void escapedAmpersand() {
        assertEquals("Tom & Jerry", LegacyCodes.toMiniMessage("Tom && Jerry"));
        // "&&c" is a literal "&c", not a color
        assertEquals("&c", LegacyCodes.toMiniMessage("&&c"));
    }

    @Test
    void unknownCodesStay() {
        assertEquals("Tom & Jerry", LegacyCodes.toMiniMessage("Tom & Jerry"));
        assertEquals("&x&", LegacyCodes.toMiniMessage("&x&"));
    }

    @Test
    void mixedWithMiniMessage() {
        Component line = PlayerFormatting.parseStyle(LegacyCodes.toMiniMessage("&cRot <blue>Blau"));
        assertEquals("Rot Blau", PlainTextComponentSerializer.plainText().serialize(line));
        assertEquals(NamedTextColor.RED, firstColor(line));
    }

    @Test
    void boldComesThrough() {
        Component line = PlayerFormatting.parseStyle(LegacyCodes.toMiniMessage("&lFett"));
        assertTrue(hasDecoration(line, TextDecoration.BOLD));
    }

    @Test
    void clickTagsAreNotAllowed() {
        Component line = PlayerFormatting.parseStyle("<click:run_command:/op me>klick</click>");
        assertTrue(PlainTextComponentSerializer.plainText().serialize(line).contains("<click"));
    }

    @Test
    void hasFormatting() {
        assertTrue(PlayerFormatting.hasFormatting("&cx"));
        assertTrue(PlayerFormatting.hasFormatting("<red>x"));
        assertFalse(PlayerFormatting.hasFormatting("Hallo"));
    }

    static TextColor firstColor(Component component) {
        if (component.color() != null) return component.color();
        for (Component child : component.children()) {
            TextColor color = firstColor(child);
            if (color != null) return color;
        }
        return null;
    }

    static boolean hasDecoration(Component component, TextDecoration decoration) {
        if (component.decoration(decoration) == TextDecoration.State.TRUE) return true;
        return component.children().stream().anyMatch(child -> hasDecoration(child, decoration));
    }
}
