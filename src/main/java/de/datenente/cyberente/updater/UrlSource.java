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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.jspecify.annotations.Nullable;

/**
 * A direct download link to a jar (source {@code url}, ADR-028). A check downloads the jar and reads the version from
 * its {@code paper-plugin.yml} or {@code plugin.yml}; it is only downloaded again when {@code ETag}/{@code
 * Last-Modified} changed (kept in memory while the server runs). Installable with a checksum ({@code checksum} or the
 * file behind {@code checksumUrl}); without one only with {@code requireChecksum: false}, then the install must match
 * the checked file.
 */
public final class UrlSource implements UpdateSource {

    /** Largest jar accepted (same as for plugin installs). */
    static final long MAX_JAR_BYTES = PluginTarget.MAX_JAR_BYTES;

    /** Largest checksum file accepted. */
    static final long MAX_CHECKSUM_BYTES = 64L * 1024;

    /** Plugin descriptors, the Paper one first. */
    static final List<String> DESCRIPTORS = List.of("paper-plugin.yml", "plugin.yml");

    /** Largest descriptor read. */
    static final int MAX_DESCRIPTOR_BYTES = 256 * 1024;

    /** {@code version: 1.2.3} at the start of a line, with or without quotes. */
    static final Pattern VERSION_LINE = Pattern.compile("^version:\\s*['\"]?([^'\"#\\s]+)");

    /** A hash on its own: 64 (SHA-256) or 128 (SHA-512) hex digits. */
    static final Pattern HASH = Pattern.compile("(?<![0-9a-fA-F])([0-9a-fA-F]{128}|[0-9a-fA-F]{64})(?![0-9a-fA-F])");

    static final String TEMP_PREFIX = "cyberente-url-";
    static final String JAR = ".jar";

    final UpdateHttp http;
    final URI url;
    final @Nullable URI checksumUrl;
    final @Nullable Checksum checksum;
    final boolean requireChecksum;
    final @Nullable Credential credential;
    /** File name of the download, for logs and {@code SHA256SUMS}-style checksum files. */
    final String fileName;

    /** Validator and result of the last check; the jar is not downloaded again while the validator is the same. */
    volatile @Nullable Checked last;

    record Checked(String validator, Candidate candidate) {}

    public UrlSource(
            UpdateHttp http,
            URI url,
            @Nullable URI checksumUrl,
            @Nullable Checksum checksum,
            boolean requireChecksum,
            @Nullable Credential credential,
            String fileName) {
        this.http = http;
        this.url = url;
        this.checksumUrl = checksumUrl;
        this.checksum = checksum;
        this.requireChecksum = requireChecksum;
        this.credential = credential;
        this.fileName = fileName;
    }

    @Override
    public UpdateCandidates check(Installed installed) throws IOException {
        UpdateRequest request = UpdateRequest.of(this.url, this.credential);
        Optional<String> validator = validator(request);
        Checked previous = this.last;
        if (validator.isPresent() && previous != null && previous.validator().equals(validator.get())) {
            return UpdateCandidates.select(installed, List.of(previous.candidate()));
        }
        Candidate candidate = download(request);
        this.last = validator.map(value -> new Checked(value, candidate)).orElse(null);
        return UpdateCandidates.select(installed, List.of(candidate));
    }

    /** {@code ETag}/{@code Last-Modified}; empty if the server does not answer HEAD (then the jar is downloaded). */
    Optional<String> validator(UpdateRequest request) {
        try {
            return this.http.validator(request);
        } catch (IOException ex) {
            // e.g. HTTP 405: some download servers only allow GET
            return Optional.empty();
        }
    }

    /** Downloads the jar once, reads its version and builds the candidate with the checksums to install it. */
    Candidate download(UpdateRequest request) throws IOException {
        Path temporary = Files.createTempFile(TEMP_PREFIX, JAR);
        try {
            this.http.download(request, temporary, MAX_JAR_BYTES);
            String version = version(temporary)
                    .orElseThrow(() -> new IOException("No version in plugin.yml of " + this.fileName));
            Map<HashAlgorithm, String> actual = Checksums.hashes(temporary);
            List<Checksum> expected = new ArrayList<>();
            expectedChecksum().ifPresent(expected::add);
            for (Checksum checksum : expected) {
                if (!checksum.matches(actual.get(checksum.algorithm()))) {
                    throw new IOException(this.fileName + ": " + checksum.algorithm() + " does not match the download");
                }
            }
            if (expected.isEmpty() && !this.requireChecksum) {
                // Opt-in without a published checksum: the install has to be the file checked here
                expected.add(new Checksum(HashAlgorithm.SHA256, actual.get(HashAlgorithm.SHA256)));
            }
            Candidate.Artifact file = new Candidate.Artifact(this.fileName, this.url, expected, request);
            return new Candidate(version, Version.parseLoose(version).orElse(null), this.url, List.of(file));
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** {@code checksum} from the config, else the hash in the file behind {@code checksumUrl}. */
    Optional<Checksum> expectedChecksum() throws IOException {
        if (this.checksum != null) return Optional.of(this.checksum);
        if (this.checksumUrl == null) return Optional.empty();
        String content = this.http.text(UpdateRequest.of(this.checksumUrl, this.credential), MAX_CHECKSUM_BYTES);
        Optional<Checksum> hash = checksumIn(content, this.fileName);
        if (hash.isEmpty()) throw new IOException("No SHA-256/SHA-512 found in " + this.checksumUrl);
        return hash;
    }

    /**
     * The hash for {@code fileName} in a checksum file: the line naming the file ({@code sha256sum} format), else the
     * first hash in the text (a file with only the hash).
     */
    static Optional<Checksum> checksumIn(String content, String fileName) {
        Optional<Checksum> named = Checksums.sha256(content, fileName);
        if (named.isPresent()) return named;
        Matcher matcher = HASH.matcher(content);
        if (!matcher.find()) return Optional.empty();
        String hex = matcher.group(1).toLowerCase(Locale.ROOT);
        return Optional.of(checksumOf(hex));
    }

    /**
     * SHA-256 or SHA-512 by length.
     *
     * @throws IllegalArgumentException if it is neither
     */
    public static Checksum checksumOf(String hex) {
        String lower = hex.toLowerCase(Locale.ROOT);
        HashAlgorithm algorithm =
                lower.length() == HashAlgorithm.SHA512.hexLength() ? HashAlgorithm.SHA512 : HashAlgorithm.SHA256;
        return new Checksum(algorithm, lower);
    }

    /** The {@code version} of the plugin descriptor in a jar. */
    static Optional<String> version(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (String name : DESCRIPTORS) {
                ZipEntry entry = zip.getEntry(name);
                if (entry == null) continue;
                try (BufferedReader reader =
                        new BufferedReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8))) {
                    Optional<String> version = versionLine(reader);
                    if (version.isPresent()) return version;
                }
            }
        }
        return Optional.empty();
    }

    static Optional<String> versionLine(BufferedReader reader) throws IOException {
        int read = 0;
        for (String line = reader.readLine(); line != null; line = reader.readLine()) {
            read += line.length();
            if (read > MAX_DESCRIPTOR_BYTES) break;
            Matcher matcher = VERSION_LINE.matcher(line);
            if (matcher.find()) return Optional.of(matcher.group(1));
        }
        return Optional.empty();
    }

    @Override
    public String describe() {
        return "URL " + this.url.getHost();
    }
}
