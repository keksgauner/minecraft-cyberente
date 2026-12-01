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
package de.datenente.cyberente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Special characters (symbols such as the chat image block, sun/moon, middle dot, dashes) must be
 * written as unicode escapes in string and char literals and in JSON resources, so the code point
 * stays visible and cannot get lost when files are copied or edited. Letters (umlauts) and comments
 * are allowed as they are.
 */
class SourceCharactersTest {

    private static final char BACKSLASH = 92;
    private static final char NEWLINE = 10;
    private static final char QUOTE = 34;
    private static final char APOSTROPHE = 39;
    private static final String TEXT_BLOCK = "" + QUOTE + QUOTE + QUOTE;

    @Test
    void specialCharactersAreEscaped() throws IOException {
        List<String> problems = new ArrayList<>();
        for (String root : List.of("src/main/java", "src/test/java")) {
            for (Path file : files(Path.of(root), ".java")) {
                for (String problem : findUnescaped(Files.readString(file, StandardCharsets.UTF_8), true)) {
                    problems.add(file + ":" + problem);
                }
            }
        }
        for (Path file : files(Path.of("src/main/resources"), ".json")) {
            for (String problem : findUnescaped(Files.readString(file, StandardCharsets.UTF_8), false)) {
                problems.add(file + ":" + problem);
            }
        }
        assertTrue(
                problems.isEmpty(),
                () -> "Sonderzeichen als Unicode-Escape schreiben (Backslash + u + vier Hex-Ziffern):" + NEWLINE
                        + String.join(String.valueOf(NEWLINE), problems));
    }

    @Test
    void scannerFindsOnlySymbolsInLiterals() {
        char dot = 0xB7;
        char umlaut = 0xE4;
        String escapedDot = BACKSLASH + "u00B7";

        assertEquals(
                List.of("1: " + BACKSLASH + "u00B7"), findUnescaped("String s = " + QUOTE + dot + QUOTE + ";", true));
        assertEquals(
                List.of("1: " + BACKSLASH + "u00B7"),
                findUnescaped("char c = " + APOSTROPHE + dot + APOSTROPHE + ";", true));
        assertEquals(List.of(), findUnescaped("String s = " + QUOTE + escapedDot + QUOTE + ";", true));
        assertEquals(List.of(), findUnescaped("String s = " + QUOTE + umlaut + QUOTE + ";", true));
        assertEquals(List.of(), findUnescaped("// " + dot + NEWLINE + "/* " + dot + " */ int x;", true));
        assertEquals(
                List.of("2: " + BACKSLASH + "u00B7"),
                findUnescaped("// " + QUOTE + NEWLINE + "String s = " + QUOTE + dot + QUOTE + ";", true));
        assertEquals(List.of("1: " + BACKSLASH + "u00B7"), findUnescaped("{" + QUOTE + "a" + dot + QUOTE + "}", false));
    }

    static List<Path> files(Path root, String extension) throws IOException {
        if (!Files.isDirectory(root)) return List.of();
        try (Stream<Path> stream = Files.walk(root)) {
            return stream.filter(path -> path.toString().endsWith(extension))
                    .sorted()
                    .toList();
        }
    }

    static boolean needsEscape(char c) {
        return c > 0x7E && !Character.isLetter(c);
    }

    static String describe(int line, char c) {
        return String.format("%d: %cu%04X", line, BACKSLASH, (int) c);
    }

    /**
     * Returns "line: escape" for every special character that is written directly. With {@code java}
     * only string, char and text-block literals are checked (comments are skipped), otherwise the
     * whole text.
     */
    static List<String> findUnescaped(String text, boolean java) {
        List<String> problems = new ArrayList<>();
        int line = 1;
        int i = 0;
        int n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            if (!java) {
                if (needsEscape(c)) problems.add(describe(line, c));
                if (c == NEWLINE) line++;
                i++;
                continue;
            }
            if (text.startsWith("//", i)) {
                while (i < n && text.charAt(i) != NEWLINE) i++;
                continue;
            }
            if (text.startsWith("/*", i)) {
                int end = text.indexOf("*/", i + 2);
                end = end < 0 ? n : end + 2;
                line += count(text, i, end);
                i = end;
                continue;
            }
            if (text.startsWith(TEXT_BLOCK, i)) {
                int end = text.indexOf(TEXT_BLOCK, i + 3);
                end = end < 0 ? n : end + 3;
                for (int j = i; j < end; j++) {
                    if (text.charAt(j) == NEWLINE) line++;
                    else if (needsEscape(text.charAt(j))) problems.add(describe(line, text.charAt(j)));
                }
                i = end;
                continue;
            }
            if (c == QUOTE || c == APOSTROPHE) {
                i++;
                while (i < n && text.charAt(i) != c && text.charAt(i) != NEWLINE) {
                    if (text.charAt(i) == BACKSLASH) {
                        i += 2;
                        continue;
                    }
                    if (needsEscape(text.charAt(i))) problems.add(describe(line, text.charAt(i)));
                    i++;
                }
                i++;
                continue;
            }
            if (c == NEWLINE) line++;
            i++;
        }
        return problems;
    }

    static int count(String text, int from, int to) {
        int lines = 0;
        for (int j = from; j < to; j++) if (text.charAt(j) == NEWLINE) lines++;
        return lines;
    }
}
