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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * A version made of numbers and an optional pre-release suffix.
 *
 * <p>{@link #parse} reads the strict form of the own plugins and their release tags ({@code 3.1.0},
 * {@code v3.2.0-SNAPSHOT}): a suffix after {@code -} marks a pre-release, which sorts below the plain version
 * (SemVer); build metadata after {@code +} is ignored.
 *
 * <p>{@link #parseLoose} reads versions of other plugins and of Modrinth, which follow no common scheme
 * ({@code 2026.1.5.0}, {@code 5.31-paper}, {@code 5.9 build 3904}, {@code 5.9+build.3904},
 * {@code 2.2.5-SNAPSHOT (b141-81b65cc)}): only the leading numbers count, plus a build number after the word
 * {@code build}. Missing numbers count as {@code 0}, so {@code 2026.1.5} equals {@code 2026.1.5.0}.
 *
 * @param numbers at least two numbers, the first is the major version
 * @param preRelease the suffix of a strict version, {@code null} for releases and loose versions
 */
public record Version(List<Integer> numbers, @Nullable String preRelease) implements Comparable<Version> {

    /** {@code v} is optional, the patch number too ({@code 3.1} = {@code 3.1.0}). */
    static final Pattern PATTERN =
            Pattern.compile("[vV]?(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:-([0-9A-Za-z.-]+))?(?:\\+[0-9A-Za-z.-]+)?");

    /** At least {@code major.minor} at the start of a loose version; everything after it is ignored. */
    static final Pattern LOOSE_NUMBERS = Pattern.compile("[vV]?(\\d+(?:\\.\\d+)+)");

    /** A build number later in a loose version ({@code build 3904}, {@code +build.3904}). */
    static final Pattern BUILD = Pattern.compile("(?i)build\\D{0,2}(\\d+)");

    /** Smallest number of numbers in a version ({@code major.minor}). */
    static final int MIN_NUMBERS = 2;

    /** Patch number of a strict version written as {@code major.minor}. */
    static final String MISSING_PATCH = "0";

    /** Separator of the numbers and of the pre-release identifiers. */
    static final String DOT = "\\.";

    /** Pre-release identifiers made of digits only compare as numbers. */
    static final Pattern NUMERIC = Pattern.compile("\\d+");

    public Version {
        numbers = List.copyOf(numbers);
        if (numbers.size() < MIN_NUMBERS) throw new IllegalArgumentException("Needs major and minor: " + numbers);
    }

    /** A release version from its numbers, e.g. {@code Version.of(3, 1, 0)}. */
    public static Version of(int... numbers) {
        List<Integer> list = new ArrayList<>();
        for (int number : numbers) list.add(number);
        return new Version(list, null);
    }

    /** The strict form of the own plugins and their tags; empty for anything else. */
    public static Optional<Version> parse(@Nullable String text) {
        if (text == null) return Optional.empty();
        Matcher matcher = PATTERN.matcher(text.trim());
        if (!matcher.matches()) return Optional.empty();
        String patch = matcher.group(3);
        List<String> parts = List.of(matcher.group(1), matcher.group(2), patch == null ? MISSING_PATCH : patch);
        String preRelease = matcher.group(4);
        return numbers(parts).map(numbers -> new Version(numbers, preRelease));
    }

    /**
     * The leading numbers of {@code text} and a build number, for other plugins and Modrinth. Empty if the text
     * does not start with {@code major.minor} (such a version is not comparable, updates are only reported).
     */
    public static Optional<Version> parseLoose(@Nullable String text) {
        if (text == null) return Optional.empty();
        String trimmed = text.trim();
        Matcher matcher = LOOSE_NUMBERS.matcher(trimmed);
        if (!matcher.lookingAt()) return Optional.empty();
        List<String> parts = new ArrayList<>(List.of(matcher.group(1).split(DOT)));
        Matcher build = BUILD.matcher(trimmed.substring(matcher.end()));
        if (build.find()) parts.add(build.group(1));
        return numbers(parts).map(numbers -> new Version(numbers, null));
    }

    static Optional<List<Integer>> numbers(List<String> parts) {
        List<Integer> numbers = new ArrayList<>();
        try {
            for (String part : parts) numbers.add(Integer.parseInt(part));
        } catch (NumberFormatException ex) {
            // Digits only, so only numbers above Integer.MAX_VALUE end up here: not a usable version
            return Optional.empty();
        }
        return Optional.of(numbers);
    }

    public int major() {
        return this.numbers.getFirst();
    }

    /** A version with a suffix ({@code -SNAPSHOT}, {@code -rc1}); such tags are pre-releases. */
    public boolean isPreRelease() {
        return this.preRelease != null;
    }

    public boolean isNewerThan(Version other) {
        return compareTo(other) > 0;
    }

    @Override
    public int compareTo(Version other) {
        int length = Math.max(this.numbers.size(), other.numbers.size());
        for (int i = 0; i < length; i++) {
            int result = Integer.compare(number(i), other.number(i));
            if (result != 0) return result;
        }
        return comparePreRelease(this.preRelease, other.preRelease);
    }

    /** Missing numbers count as {@code 0}. */
    int number(int index) {
        return index < this.numbers.size() ? this.numbers.get(index) : 0;
    }

    /** SemVer: no suffix is newer than any suffix; identifiers compare one by one, numbers below words. */
    static int comparePreRelease(@Nullable String left, @Nullable String right) {
        if (left == null || right == null) {
            if (left == null && right == null) return 0;
            return left == null ? 1 : -1;
        }
        String[] leftParts = left.split(DOT);
        String[] rightParts = right.split(DOT);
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

    /** Equal versions: same numbers (missing ones count as {@code 0}) and same suffix. */
    public boolean sameAs(Version other) {
        return compareTo(other) == 0;
    }

    @Override
    public String toString() {
        String version = this.numbers.stream().map(String::valueOf).collect(Collectors.joining("."));
        return this.preRelease == null ? version : version + "-" + this.preRelease;
    }
}
