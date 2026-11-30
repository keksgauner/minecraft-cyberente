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

import java.util.Map;

/**
 * Translates short {@code &} codes into MiniMessage tags (text only, no Bukkit dependency).
 *
 * <p>A sign line has little room: {@code &c} is much narrower than {@code <red>}. The result is
 * parsed afterwards with {@link PlayerFormatting#parseStyle(String)}, so {@code &} codes and
 * MiniMessage tags can be mixed freely.
 *
 * <table>
 *   <tr><td>{@code &0} … {@code &f}</td><td>{@code <black>} … {@code <white>}</td></tr>
 *   <tr><td>{@code &#rrggbb}</td><td>{@code <#rrggbb>}</td></tr>
 *   <tr><td>{@code &l &o &n &m &k}</td><td>{@code <b> <i> <u> <st> <obf>}</td></tr>
 *   <tr><td>{@code &r}</td><td>{@code <reset>}</td></tr>
 *   <tr><td>{@code &&}</td><td>a literal {@code &}</td></tr>
 * </table>
 *
 * Anything else after an {@code &} stays as it is.
 */
public final class LegacyCodes {

    static final Map<Character, String> CODES = Map.ofEntries(
            Map.entry('0', "black"),
            Map.entry('1', "dark_blue"),
            Map.entry('2', "dark_green"),
            Map.entry('3', "dark_aqua"),
            Map.entry('4', "dark_red"),
            Map.entry('5', "dark_purple"),
            Map.entry('6', "gold"),
            Map.entry('7', "gray"),
            Map.entry('8', "dark_gray"),
            Map.entry('9', "blue"),
            Map.entry('a', "green"),
            Map.entry('b', "aqua"),
            Map.entry('c', "red"),
            Map.entry('d', "light_purple"),
            Map.entry('e', "yellow"),
            Map.entry('f', "white"),
            Map.entry('l', "b"),
            Map.entry('o', "i"),
            Map.entry('n', "u"),
            Map.entry('m', "st"),
            Map.entry('k', "obf"),
            Map.entry('r', "reset"));

    static final int HEX_LENGTH = 6;

    private LegacyCodes() {}

    public static String toMiniMessage(String input) {
        if (input.indexOf('&') < 0) return input;

        StringBuilder result = new StringBuilder(input.length() + 16);
        int i = 0;
        while (i < input.length()) {
            char current = input.charAt(i);
            if (current != '&' || i + 1 >= input.length()) {
                result.append(current);
                i++;
                continue;
            }

            char code = Character.toLowerCase(input.charAt(i + 1));
            if (code == '&') {
                // Escaped: one literal '&', never read as the start of a code
                result.append('&');
                i += 2;
                continue;
            }
            if (code == '#' && isHex(input, i + 2)) {
                result.append("<#").append(input, i + 2, i + 2 + HEX_LENGTH).append('>');
                i += 2 + HEX_LENGTH;
                continue;
            }
            String tag = CODES.get(code);
            if (tag != null) {
                result.append('<').append(tag).append('>');
                i += 2;
                continue;
            }
            result.append(current);
            i++;
        }
        return result.toString();
    }

    static boolean isHex(String input, int start) {
        if (start + HEX_LENGTH > input.length()) return false;
        for (int i = start; i < start + HEX_LENGTH; i++) {
            if (Character.digit(input.charAt(i), 16) < 0) return false;
        }
        return true;
    }
}
