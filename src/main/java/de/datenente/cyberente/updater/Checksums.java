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
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reading and computing checksums. The release workflows attach {@code SHA256SUMS.txt} in the format of
 * {@code sha256sum} (one line per file, {@code <64 hex digits>  <file name>}, binary mode: {@code *} before the
 * name) and write the SHA-1 of each file into the release description.
 */
public final class Checksums {

    /** Asset with the SHA-256 checksums of all release files. */
    public static final String FILE_NAME = "SHA256SUMS.txt";

    /** One line of {@code sha256sum}: hash, white space, optional {@code *} (binary mode), file name. */
    static final Pattern LINE = Pattern.compile("([0-9a-fA-F]{64})\\s+\\*?(.+)");

    /** A SHA-1 in a description line: 40 hex digits that are not part of a longer hex word. */
    static final String SHA1_IN_LINE = "(?<![0-9a-fA-F])([0-9a-fA-F]{40})(?![0-9a-fA-F])";

    /** Bytes read per step while hashing a file. */
    static final int BUFFER_SIZE = 64 * 1024;

    private Checksums() {}

    /** File name to lower-case SHA-256; lines in another format are ignored. */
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

    /** The SHA-256 of {@code fileName} in the content of {@code SHA256SUMS.txt}. */
    public static Optional<Checksum> sha256(String content, String fileName) {
        return Checksum.of(HashAlgorithm.SHA256, parse(content).get(fileName));
    }

    /**
     * The SHA-1 of {@code fileName} in a release description. Both formats of the release workflows are read:
     * {@code **<file> SHA-1:** `<hash>`} (older releases) and the table row {@code | `<file>` | `<hash>` |}. The
     * hash has to stand in the same line as the file name.
     */
    public static Optional<Checksum> sha1InDescription(String description, String fileName) {
        Pattern pattern = Pattern.compile(Pattern.quote(fileName) + "[^\\r\\n]*?" + SHA1_IN_LINE);
        Matcher matcher = pattern.matcher(description);
        if (!matcher.find()) return Optional.empty();
        return Checksum.of(HashAlgorithm.SHA1, matcher.group(1));
    }

    /** Lower-case hash of a file. Blocking I/O. */
    public static String hash(Path file, HashAlgorithm algorithm) throws IOException {
        return hashes(file).get(algorithm);
    }

    /** All supported hashes of a file in one read. Blocking I/O. */
    public static Map<HashAlgorithm, String> hashes(Path file) throws IOException {
        Map<HashAlgorithm, MessageDigest> digests = new EnumMap<>(HashAlgorithm.class);
        for (HashAlgorithm algorithm : HashAlgorithm.values()) digests.put(algorithm, algorithm.digest());
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream input = Files.newInputStream(file)) {
            for (int read = input.read(buffer); read != -1; read = input.read(buffer)) {
                for (MessageDigest digest : digests.values()) digest.update(buffer, 0, read);
            }
        }
        Map<HashAlgorithm, String> hashes = new EnumMap<>(HashAlgorithm.class);
        digests.forEach(
                (algorithm, digest) -> hashes.put(algorithm, HexFormat.of().formatHex(digest.digest())));
        return hashes;
    }
}
