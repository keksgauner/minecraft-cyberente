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

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SHA-256 checksums. The release workflow attaches {@code SHA256SUMS.txt} in the format of {@code sha256sum}:
 * one line per file, {@code <64 hex digits>  <file name>} (binary mode: {@code *} before the name).
 */
public final class Checksums {

    /** Asset with the checksums of all release files. */
    public static final String FILE_NAME = "SHA256SUMS.txt";

    static final String ALGORITHM = "SHA-256";

    /** One line of {@code sha256sum}: hash, white space, optional {@code *} (binary mode), file name. */
    static final Pattern LINE = Pattern.compile("([0-9a-fA-F]{64})\\s+\\*?(.+)");

    /** Bytes read per step while hashing a file. */
    static final int BUFFER_SIZE = 64 * 1024;

    private Checksums() {}

    /** File name to lower-case hash; lines in another format are ignored. */
    public static Map<String, String> parse(String content) {
        Map<String, String> checksums = new LinkedHashMap<>();
        for (String line : content.split("\\R")) {
            Matcher matcher = LINE.matcher(line.trim());
            if (matcher.matches()) {
                checksums.put(matcher.group(2).trim(), matcher.group(1).toLowerCase(Locale.ROOT));
            }
        }
        return checksums;
    }

    public static Optional<String> find(String content, String fileName) {
        return Optional.ofNullable(parse(content).get(fileName));
    }

    /** Lower-case SHA-256 of a file. Blocking I/O. */
    public static String sha256(Path file) throws IOException {
        MessageDigest digest = digest();
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream input = Files.newInputStream(file)) {
            for (int read = input.read(buffer); read != -1; read = input.read(buffer)) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    public static boolean matches(String expected, String actual) {
        return expected.equalsIgnoreCase(actual);
    }

    static MessageDigest digest() {
        try {
            return MessageDigest.getInstance(ALGORITHM);
        } catch (NoSuchAlgorithmException ex) {
            // Every Java runtime has to provide SHA-256
            throw new IllegalStateException(ALGORITHM + " is not available", ex);
        }
    }
}
