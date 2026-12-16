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
package de.datenente.cyberente.updater.server;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;

/** Test data: Fill API answers and Paperclip-like jars. */
final class FillData {

    private FillData() {}

    /** A jar with the Paperclip main class (or another) in its manifest and {@code content} as one entry. */
    static byte[] jar(String mainClass, String content) throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, mainClass);
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (JarOutputStream out = new JarOutputStream(bytes, manifest)) {
            out.putNextEntry(new ZipEntry("content.txt"));
            out.write(content.getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
        return bytes.toByteArray();
    }

    static byte[] paperclip(String content) throws IOException {
        return jar(RunningJar.PAPERCLIP_MAIN, content);
    }

    static Path write(Path file, byte[] content) throws IOException {
        try (OutputStream out = Files.newOutputStream(file)) {
            out.write(content);
        }
        return file;
    }

    static String sha256(byte[] content) {
        try {
            return HexFormat.of()
                    .formatHex(
                            java.security.MessageDigest.getInstance("SHA-256").digest(content));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** {@code /v3/projects/paper}: versions grouped, newest first. */
    static String project(String project) {
        return """
                {"project": {"id": "%s", "name": "Paper"},
                 "versions": {"26.4": ["26.4", "26.4-rc-1"], "26.3": ["26.3"], "26.2": ["26.2", "26.2-rc-2"],
                              "1.21": ["1.21.11"]}}
                """.formatted(project);
    }

    /** One build of the builds list. */
    static String build(String project, String version, int id, String channel, String sha256) {
        String name = project + "-" + version + "-" + id + ".jar";
        return """
                {"id": %d, "time": "2026-12-12T21:58:22Z", "channel": "%s", "commits": [],
                 "downloads": {"server:default": {"name": "%s", "checksums": {"sha256": "%s"}, "size": 1,
                   "url": "https://fill-data.papermc.io/v1/objects/%s/%s"}}}
                """.formatted(id, channel, name, sha256, sha256, name);
    }

    static String builds(String... builds) {
        return "[" + String.join(",", builds) + "]";
    }
}
