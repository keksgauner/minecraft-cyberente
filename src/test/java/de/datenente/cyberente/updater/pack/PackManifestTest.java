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
package de.datenente.cyberente.updater.pack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.updater.Version;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackManifestTest {

    static final String MANIFEST = """
            {"format_version": 2, "header": {"name": "CyberEnte", "version": [3, 0, 2]},
             "modules": [{"type": "resources", "version": [3, 0, 2]}]}
            """;

    static void zip(Path file, String entry, String content) throws IOException {
        try (OutputStream output = Files.newOutputStream(file);
                ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("textures/item/bread.png"));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry(entry));
            zip.write(content.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    @Test
    void readsTheHeaderVersion() {
        assertEquals(Version.of(3, 0, 2), PackManifest.version(MANIFEST).orElseThrow());
        assertTrue(
                PackManifest.version("{\"header\": {\"version\": \"3.0.2\"}}").isEmpty());
        assertTrue(PackManifest.version("{\"header\": {\"version\": [3]}}").isEmpty());
        assertTrue(PackManifest.version("{\"modules\": []}").isEmpty());
        assertTrue(PackManifest.version("kaputt {").isEmpty());
    }

    @Test
    void readsTheManifestInsideThePack(@TempDir Path folder) throws IOException {
        Path root = folder.resolve("root.mcpack");
        zip(root, "manifest.json", MANIFEST);
        assertEquals(Version.of(3, 0, 2), PackManifest.read(root).orElseThrow());
        Path nested = folder.resolve("nested.mcpack");
        zip(nested, "CyberEnte/manifest.json", MANIFEST);
        assertEquals(Version.of(3, 0, 2), PackManifest.read(nested).orElseThrow());
        assertTrue(PackManifest.read(folder.resolve("fehlt.mcpack")).isEmpty());
    }
}
