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
package de.datenente.cyberente.utils.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.google.gson.JsonObject;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonFilesTest {

    @TempDir
    Path dir;

    private final Logger logger = mock(Logger.class);

    @Test
    void parseReturnsEmptyObjectForEmptyInput() {
        assertTrue(JsonFiles.parse(new StringReader("")).isEmpty());
    }

    @Test
    void writeThenReadRoundTrips() {
        Path file = dir.resolve("nested/data.json");
        JsonObject json = new JsonObject();
        json.addProperty("name", "Ente");
        json.addProperty("html", "<b>&</b>");

        JsonFiles.write(file, json, logger);

        JsonObject read = JsonFiles.file(file, logger).orElseThrow();
        assertEquals("Ente", read.get("name").getAsString());
        assertEquals("<b>&</b>", read.get("html").getAsString());
        verify(logger, never()).log(any(Level.class), anyString(), any(Throwable.class));
    }

    @Test
    void missingFileIsEmptyWithoutWarning() {
        assertTrue(JsonFiles.file(dir.resolve("none.json"), logger).isEmpty());
        verify(logger, never()).log(any(Level.class), anyString(), any(Throwable.class));
    }

    @Test
    void brokenFileIsEmptyAndWarns() throws Exception {
        Path file = dir.resolve("broken.json");
        Files.writeString(file, "{ not json");

        assertTrue(JsonFiles.file(file, logger).isEmpty());
        verify(logger).log(eq(Level.WARNING), anyString(), any(Throwable.class));
    }

    @Test
    void createIfMissingKeepsExistingContent() throws Exception {
        Path file = dir.resolve("a/b.json");
        JsonFiles.createIfMissing(file, "{\"v\":1}", logger);
        JsonFiles.createIfMissing(file, "{\"v\":2}", logger);

        assertEquals("{\"v\":1}", Files.readString(file));
    }

    @Test
    void missingBundledResourceWarns() {
        assertFalse(JsonFiles.resource("does-not-exist.json", logger).isPresent());
        verify(logger).warning(anyString());
    }
}
