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

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The releases newer than the running version, picked from a release list.
 *
 * @param compatible the newest stable release with the same major version and the jar asset; may be installed
 * @param major the newest stable release with a higher major version; only reported, installed by hand
 */
public record UpdateCandidates(
        @Nullable Release compatible, @Nullable Release major) {

    public static final UpdateCandidates NONE = new UpdateCandidates(null, null);

    /**
     * Picks the candidates. Drafts, pre-releases (flag or suffix in the tag) and tags that are no version are
     * skipped; a compatible release also needs the asset {@code assetName}.
     */
    public static UpdateCandidates select(Version current, List<Release> releases, String assetName) {
        Comparator<Release> byVersion =
                Comparator.comparing(release -> release.version().orElseThrow());
        List<Release> newer = releases.stream()
                .filter(Release::isStable)
                .filter(release -> release.version().orElseThrow().isNewerThan(current))
                .toList();
        Release compatible = newer.stream()
                .filter(release -> release.version().orElseThrow().sameMajor(current))
                .filter(release -> release.asset(assetName).isPresent())
                .max(byVersion)
                .orElse(null);
        Release major = newer.stream()
                .filter(release -> release.version().orElseThrow().major() > current.major())
                .max(byVersion)
                .orElse(null);
        return new UpdateCandidates(compatible, major);
    }

    public Optional<Version> compatibleVersion() {
        return this.compatible == null ? Optional.empty() : this.compatible.version();
    }

    public Optional<Version> majorVersion() {
        return this.major == null ? Optional.empty() : this.major.version();
    }
}
