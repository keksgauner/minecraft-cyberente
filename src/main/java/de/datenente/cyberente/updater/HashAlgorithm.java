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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The hash algorithms the update sources use: SHA-1 (release descriptions, Java resource pack), SHA-256
 * ({@code SHA256SUMS.txt} on GitHub) and SHA-512 (Modrinth).
 */
public enum HashAlgorithm {
    SHA1("SHA-1", 40, false),
    SHA256("SHA-256", 64, true),
    SHA512("SHA-512", 128, true);

    /** Name for {@link MessageDigest#getInstance(String)}. */
    final String javaName;

    /** Length of the hash in hex digits. */
    final int hexLength;

    /** Strong enough to install plugin jars and Bedrock files (SHA-1 is only used for the Java resource pack). */
    final boolean strong;

    HashAlgorithm(String javaName, int hexLength, boolean strong) {
        this.javaName = javaName;
        this.hexLength = hexLength;
        this.strong = strong;
    }

    public boolean isStrong() {
        return this.strong;
    }

    public int hexLength() {
        return this.hexLength;
    }

    MessageDigest digest() {
        try {
            return MessageDigest.getInstance(this.javaName);
        } catch (NoSuchAlgorithmException ex) {
            // Every Java runtime has to provide SHA-1, SHA-256 and SHA-512
            throw new IllegalStateException(this.javaName + " is not available", ex);
        }
    }

    @Override
    public String toString() {
        return this.javaName;
    }
}
