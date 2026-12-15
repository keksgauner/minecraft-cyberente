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

import java.net.URI;
import java.nio.file.FileSystems;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A GitHub release as far as the updater needs it.
 *
 * @param tag the tag, e.g. {@code v3.1.0}
 * @param draft drafts are never installed (and not visible without a token anyway)
 * @param prerelease set by the release workflow for tags with a suffix
 * @param pageUrl the release page, for manual installs
 * @param body the release description (Markdown); the release workflows write the SHA-1 of each file into it
 */
public record Release(String tag, boolean draft, boolean prerelease, URI pageUrl, String body, List<Asset> assets) {

    /** Prefix for {@link java.nio.file.FileSystem#getPathMatcher}. */
    static final String GLOB = "glob:";

    public Release {
        assets = List.copyOf(assets);
    }

    /**
     * A file attached to a release.
     *
     * @param downloadUrl public link (only works for public repositories)
     * @param apiUrl the file over the API; with a token and {@code Accept: application/octet-stream} also for private
     *     repositories
     */
    public record Asset(
            String name,
            URI downloadUrl,
            long size,
            @Nullable URI apiUrl) {

        public Asset(String name, URI downloadUrl, long size) {
            this(name, downloadUrl, size, null);
        }
    }

    public Optional<Version> version() {
        return Version.parse(this.tag);
    }

    public Optional<Asset> asset(String name) {
        return this.assets.stream().filter(asset -> asset.name().equals(name)).findFirst();
    }

    /** The first asset whose name matches the glob (e.g. {@code ViaVersion-*.jar}; without wildcards: the name). */
    public Optional<Asset> assetMatching(String glob) {
        PathMatcher matcher = FileSystems.getDefault().getPathMatcher(GLOB + glob);
        return this.assets.stream()
                .filter(asset -> matches(matcher, asset.name()))
                .findFirst();
    }

    static boolean matches(PathMatcher matcher, String name) {
        try {
            return matcher.matches(Path.of(name));
        } catch (InvalidPathException ex) {
            // An asset name that is no valid file name is never a match
            return false;
        }
    }

    /** A stable release: no draft, not marked as pre-release and no suffix in the tag. */
    public boolean isStable() {
        return !this.draft
                && !this.prerelease
                && version().filter(version -> !version.isPreRelease()).isPresent();
    }

    /**
     * True if the release may be offered: never a draft or a tag without a version; a pre-release (marked or with a
     * suffix like {@code -SNAPSHOT}) only if its kind is in {@code preReleases}.
     */
    public boolean isOffered(PreReleases preReleases) {
        if (isStable()) return true;
        Optional<Version> version = version();
        if (this.draft || version.isEmpty()) return false;
        return preReleases.allowsSuffix(version.get().preRelease());
    }
}
