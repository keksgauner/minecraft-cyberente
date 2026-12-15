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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * {@code preReleases} of an entry: the kinds of pre-releases that may be offered besides stable releases (ADR-030).
 * Empty = only stable releases. GitHub: the kind comes from the tag suffix ({@code -alpha.1}, {@code -beta},
 * {@code -rc.2}, {@code -SNAPSHOT}); another suffix or a release only marked as pre-release needs {@link Kind#ANY}.
 * Modrinth: {@code alpha} and {@code beta} add those version types ({@code any} both), {@code rc} and
 * {@code snapshot} have no type there.
 */
public record PreReleases(Set<Kind> kinds) {

    /** A kind of pre-release; the name in {@code updater.json} is {@link #key()}. */
    public enum Kind {
        ALPHA,
        BETA,
        RC,
        SNAPSHOT,
        /** Any pre-release, also unknown suffixes and releases only marked as pre-release. */
        ANY;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Optional<Kind> of(String key) {
            for (Kind kind : values()) {
                if (kind.key().equals(key.trim().toLowerCase(Locale.ROOT))) return Optional.of(kind);
            }
            return Optional.empty();
        }
    }

    /** Only stable releases (the default). */
    public static final PreReleases NONE = new PreReleases(Set.of());

    /** What {@code "preReleases": true} up to configVersion 5 meant. */
    public static final List<String> ALL_KNOWN = List.of("alpha", "beta", "rc", "snapshot");

    /** Word for "no pre-releases" in commands. */
    public static final String NONE_WORD = "none";

    public PreReleases {
        kinds = kinds.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(kinds));
    }

    /**
     * Reads the names from the file; {@code null} = none.
     *
     * @throws IllegalArgumentException for an unknown kind
     */
    public static PreReleases of(@Nullable List<String> names) {
        if (names == null || names.isEmpty()) return NONE;
        Set<Kind> kinds = EnumSet.noneOf(Kind.class);
        for (String name : names) {
            if (name == null) continue;
            kinds.add(Kind.of(name)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "unknown pre-release kind '" + name + "' (alpha, beta, rc, snapshot, any)")));
        }
        return new PreReleases(kinds);
    }

    public static PreReleases of(Kind... kinds) {
        return new PreReleases(Set.of(kinds));
    }

    public boolean isEmpty() {
        return this.kinds.isEmpty();
    }

    /** The names for the file and messages, in a fixed order. */
    public List<String> names() {
        List<String> names = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            if (this.kinds.contains(kind)) names.add(kind.key());
        }
        return names;
    }

    /**
     * True if a pre-release with this tag suffix may be offered. {@code null} = only marked as pre-release on GitHub
     * (no suffix): only with {@link Kind#ANY}.
     */
    public boolean allowsSuffix(@Nullable String suffix) {
        if (this.kinds.contains(Kind.ANY)) return true;
        Optional<Kind> kind = kindOfSuffix(suffix);
        return kind.isPresent() && this.kinds.contains(kind.get());
    }

    /** The kind of a tag suffix: {@code alpha.1} = alpha, {@code SNAPSHOT} = snapshot; empty if unknown. */
    static Optional<Kind> kindOfSuffix(@Nullable String suffix) {
        if (suffix == null) return Optional.empty();
        String lower = suffix.toLowerCase(Locale.ROOT);
        for (Kind kind : List.of(Kind.ALPHA, Kind.BETA, Kind.RC, Kind.SNAPSHOT)) {
            if (lower.startsWith(kind.key())) return Optional.of(kind);
        }
        return Optional.empty();
    }

    /** Modrinth version types to add to the configured ones. */
    public List<String> modrinthTypes() {
        List<String> types = new ArrayList<>();
        boolean any = this.kinds.contains(Kind.ANY);
        if (any || this.kinds.contains(Kind.BETA)) types.add("beta");
        if (any || this.kinds.contains(Kind.ALPHA)) types.add("alpha");
        return types;
    }

    @Override
    public String toString() {
        return isEmpty() ? NONE_WORD : String.join(",", names());
    }
}
