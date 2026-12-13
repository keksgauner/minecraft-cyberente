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
package de.datenente.cyberente.updater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChecksumsTest {

    /** SHA-256 of "abc" (FIPS 180-2 example). */
    static final String ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    static final String OTHER = "99d068d050d1abd93daabc89afab1e6a1f9205f8377f3bb1c77da2e76fe53610";

    @Test
    void readsTheFormatOfSha256sum() {
        String content = ABC + "  CyberEnte-paper.jar\n"
                + OTHER.toUpperCase() + " *CyberEnte-Extended-paper.jar\r\n"
                + "\n"
                + "keine Pruefsumme  datei.txt\n"
                + "abc123  zu-kurz.jar\n";
        Map<String, String> checksums = Checksums.parse(content);
        assertEquals(Map.of("CyberEnte-paper.jar", ABC, "CyberEnte-Extended-paper.jar", OTHER), checksums);
        assertEquals(ABC, Checksums.find(content, "CyberEnte-paper.jar").orElseThrow());
        assertTrue(Checksums.find(content, "fehlt.jar").isEmpty());
    }

    @Test
    void hashesFiles(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("abc.txt");
        Files.writeString(file, "abc", StandardCharsets.US_ASCII);
        assertEquals(ABC, Checksums.sha256(file));
    }

    @Test
    void comparesIgnoringCase() {
        assertTrue(Checksums.matches(ABC.toUpperCase(), ABC));
        assertFalse(Checksums.matches(OTHER, ABC));
    }
}
