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

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * An expected hash of a file, e.g. from {@code SHA256SUMS.txt}, the Modrinth API or a release description.
 *
 * @param hex lower-case hex digits
 */
public record Checksum(HashAlgorithm algorithm, String hex) {

    static final Pattern HEX = Pattern.compile("[0-9a-f]+");

    public Checksum {
        hex = hex.toLowerCase(Locale.ROOT);
        if (hex.length() != algorithm.hexLength() || !HEX.matcher(hex).matches()) {
            throw new IllegalArgumentException("Not a " + algorithm + " hash: " + hex);
        }
    }

    /** Empty if the text is no valid hash of this algorithm (e.g. a broken API answer). */
    public static Optional<Checksum> of(HashAlgorithm algorithm, @Nullable String hex) {
        if (hex == null) return Optional.empty();
        try {
            return Optional.of(new Checksum(algorithm, hex));
        } catch (IllegalArgumentException ex) {
            // Wrong length or no hex: treated like a missing checksum (the file is not installed)
            return Optional.empty();
        }
    }

    public boolean matches(@Nullable String actualHex) {
        return this.hex.equalsIgnoreCase(actualHex);
    }
}
