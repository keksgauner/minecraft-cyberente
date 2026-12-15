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
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * What a source offers compared to the installed version.
 *
 * @param compatible the newest newer version with the compatible major version; may be installed
 * @param major the newest version with a higher major version; only reported, installed by hand
 * @param newest the newest version at all, for the overview (also when the installed version is not readable)
 */
public record UpdateCandidates(
        @Nullable Candidate compatible,
        @Nullable Candidate major,
        @Nullable Candidate newest) {

    public static final UpdateCandidates NONE = new UpdateCandidates(null, null, null);

    static final Comparator<Candidate> BY_VERSION = Comparator.comparing(UpdateCandidates::versionOf);

    /**
     * Selection by version number. A version is newer if it is above the installed one; without an installed
     * version every version is newer. Only the compatible major version may be installed, a higher one is only
     * reported – unless {@link Installed#majorUpdates()}: then the newest newer version of any higher major is
     * installable as well. Without a compatible major (unreadable plugin version) nothing is installable.
     *
     * @param available versions in any order; those without a readable version are ignored
     */
    public static UpdateCandidates select(Installed installed, List<Candidate> available) {
        List<Candidate> readable = available.stream()
                .filter(candidate -> candidate.version() != null)
                .toList();
        Candidate newest = readable.stream().max(BY_VERSION).orElse(null);
        Integer compatibleMajor = installed.compatibleMajor();
        if (compatibleMajor == null) return new UpdateCandidates(null, null, newest);
        Version current = installed.version();
        List<Candidate> newer = readable.stream()
                .filter(candidate -> current == null || versionOf(candidate).isNewerThan(current))
                .toList();
        if (installed.majorUpdates()) {
            Candidate any = newer.stream()
                    .filter(candidate -> versionOf(candidate).major() >= compatibleMajor)
                    .max(BY_VERSION)
                    .orElse(null);
            return new UpdateCandidates(any, null, newest);
        }
        Candidate compatible = newer.stream()
                .filter(candidate -> versionOf(candidate).major() == compatibleMajor)
                .max(BY_VERSION)
                .orElse(null);
        Candidate major = newer.stream()
                .filter(candidate -> versionOf(candidate).major() > compatibleMajor)
                .max(BY_VERSION)
                .orElse(null);
        return new UpdateCandidates(compatible, major, newest);
    }

    static Version versionOf(Candidate candidate) {
        return Objects.requireNonNull(candidate.version());
    }

    /** The candidates with {@code verified} in place of the version with the same text (checksums added). */
    public UpdateCandidates replace(Candidate verified) {
        return new UpdateCandidates(
                same(this.compatible, verified), same(this.major, verified), same(this.newest, verified));
    }

    static @Nullable Candidate same(@Nullable Candidate candidate, Candidate verified) {
        return candidate != null && candidate.versionText().equals(verified.versionText()) ? verified : candidate;
    }
}
