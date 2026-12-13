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
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * What the updater knows about one plugin after its last check, and which messages follow from it.
 *
 * @param candidates the releases found by the last successful check
 * @param downloaded the version waiting in the update folder, if any
 * @param problem what went wrong in the last run, if anything
 */
public record UpdateStatus(
        UpdateTarget target,
        UpdateCandidates candidates,
        @Nullable Version downloaded,
        @Nullable Problem problem) {

    /** Problems of the last run, each with its message key. */
    public enum Problem {
        CHECK_FAILED("updater.check-failed"),
        NO_CHECKSUM("updater.no-checksum"),
        CHECKSUM_MISMATCH("updater.checksum-mismatch"),
        DOWNLOAD_FAILED("updater.download-failed");

        final String key;

        Problem(String key) {
            this.key = key;
        }
    }

    /** A message: key in messages.json and its values. */
    public record Line(String key, List<Object> values) {

        public Line {
            values = List.copyOf(values);
        }

        static Line of(String key, Object... values) {
            return new Line(key, List.of(values));
        }
    }

    public static UpdateStatus initial(UpdateTarget target) {
        return new UpdateStatus(target, UpdateCandidates.NONE, null, null);
    }

    /** True if the compatible update is already in the update folder. */
    public boolean isDownloaded() {
        return this.downloaded != null
                && this.candidates
                        .compatibleVersion()
                        .filter(this.downloaded::equals)
                        .isPresent();
    }

    /** The answer to {@code /cyberente update}: everything, including "up to date" and problems. */
    public List<Line> report() {
        List<Line> lines = new ArrayList<>();
        String name = this.target.name();
        if (this.problem == Problem.CHECK_FAILED) lines.add(Line.of(this.problem.key, name));
        Version compatible = this.candidates.compatibleVersion().orElse(null);
        if (compatible == null) {
            lines.add(Line.of("updater.up-to-date", name, this.target.current()));
        } else if (isDownloaded()) {
            lines.add(ready(compatible));
        } else {
            lines.add(available(compatible));
            if (this.problem != null && this.problem != Problem.CHECK_FAILED) {
                lines.add(Line.of(this.problem.key, name, compatible));
            }
        }
        major().ifPresent(lines::add);
        return List.copyOf(lines);
    }

    /** Messages for OPs (join, after a check): only pending updates. */
    public List<Line> notices() {
        List<Line> lines = new ArrayList<>();
        this.candidates
                .compatibleVersion()
                .ifPresent(version -> lines.add(isDownloaded() ? ready(version) : available(version)));
        major().ifPresent(lines::add);
        return List.copyOf(lines);
    }

    Line ready(Version version) {
        return Line.of("updater.ready", this.target.name(), version);
    }

    Line available(Version version) {
        return Line.of("updater.available", this.target.name(), version, this.target.current());
    }

    Optional<Line> major() {
        Release release = this.candidates.major();
        if (release == null) return Optional.empty();
        return release.version()
                .map(version -> Line.of("updater.major", this.target.name(), version, release.pageUrl()));
    }
}
