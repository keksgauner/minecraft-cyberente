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

import java.math.BigInteger;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A semantic version like {@code 3.1.0} or {@code 3.1.0-SNAPSHOT}, parsed from a plugin version or a release
 * tag ({@code v3.1.0}). A suffix after {@code -} marks a pre-release, which sorts below the plain version
 * (SemVer); build metadata after {@code +} is ignored.
 */
public record Version(
        int major, int minor, int patch, @Nullable String preRelease) implements Comparable<Version> {

    /** {@code v} is optional, the patch number too ({@code 3.1} = {@code 3.1.0}). */
    static final Pattern PATTERN =
            Pattern.compile("[vV]?(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?");

    /** Separator of the pre-release identifiers ({@code rc.1}). */
    static final String IDENTIFIER_SEPARATOR = "\\.";

    /** Pre-release identifiers made of digits only compare as numbers. */
    static final Pattern NUMERIC = Pattern.compile("\\d+");

    public static Optional<Version> parse(@Nullable String text) {
        if (text == null) return Optional.empty();
        Matcher matcher = PATTERN.matcher(text.trim());
        if (!matcher.matches()) return Optional.empty();
        try {
            int major = Integer.parseInt(matcher.group(1));
            int minor = Integer.parseInt(matcher.group(2));
            String patchText = matcher.group(3);
            int patch = patchText == null ? 0 : Integer.parseInt(patchText);
            return Optional.of(new Version(major, minor, patch, matcher.group(4)));
        } catch (NumberFormatException ex) {
            // Digits only, so only numbers above Integer.MAX_VALUE end up here
            return Optional.empty();
        }
    }

    /** A version with a suffix ({@code -SNAPSHOT}, {@code -rc1}); such tags are pre-releases. */
    public boolean isPreRelease() {
        return this.preRelease != null;
    }

    public boolean sameMajor(Version other) {
        return this.major == other.major;
    }

    @Override
    public int compareTo(Version other) {
        int result = Integer.compare(this.major, other.major);
        if (result == 0) result = Integer.compare(this.minor, other.minor);
        if (result == 0) result = Integer.compare(this.patch, other.patch);
        if (result == 0) result = comparePreRelease(this.preRelease, other.preRelease);
        return result;
    }

    public boolean isNewerThan(Version other) {
        return compareTo(other) > 0;
    }

    /** SemVer: no suffix is newer than any suffix; identifiers compare one by one, numbers below words. */
    static int comparePreRelease(@Nullable String left, @Nullable String right) {
        if (left == null || right == null) {
            if (left == null && right == null) return 0;
            return left == null ? 1 : -1;
        }
        String[] leftParts = left.split(IDENTIFIER_SEPARATOR);
        String[] rightParts = right.split(IDENTIFIER_SEPARATOR);
        for (int i = 0; i < Math.min(leftParts.length, rightParts.length); i++) {
            int result = compareIdentifier(leftParts[i], rightParts[i]);
            if (result != 0) return result;
        }
        return Integer.compare(leftParts.length, rightParts.length);
    }

    static int compareIdentifier(String left, String right) {
        boolean leftNumeric = NUMERIC.matcher(left).matches();
        boolean rightNumeric = NUMERIC.matcher(right).matches();
        if (leftNumeric && rightNumeric) {
            return new BigInteger(left).compareTo(new BigInteger(right));
        }
        if (leftNumeric != rightNumeric) return leftNumeric ? -1 : 1;
        return left.compareTo(right);
    }

    @Override
    public String toString() {
        String version = this.major + "." + this.minor + "." + this.patch;
        return this.preRelease == null ? version : version + "-" + this.preRelease;
    }
}
