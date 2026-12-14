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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A version an update source offers.
 *
 * @param versionText the version as the source writes it (tag without {@code v}, Modrinth version number)
 * @param version the parsed version; {@code null} if it is not readable (then it is only reported)
 * @param page where an admin finds the version (release page, Modrinth page)
 * @param files the files of the version: one jar for plugins, several for the resource pack
 */
public record Candidate(String versionText, @Nullable Version version, URI page, List<Artifact> files) {

    public Candidate {
        files = List.copyOf(files);
    }

    /**
     * A file of a version.
     *
     * @param name file name at the source
     * @param checksums all expected hashes; every one has to match the download
     */
    /**
     * @param download public link (shown, sent to Java clients for the resource pack)
     * @param fetch how the updater downloads it (with a token: over the API of a private repository)
     */
    public record Artifact(String name, URI download, List<Checksum> checksums, UpdateRequest fetch) {

        public Artifact {
            checksums = List.copyOf(checksums);
        }

        /** Downloaded anonymously from {@code download}. */
        public Artifact(String name, URI download, List<Checksum> checksums) {
            this(name, download, checksums, UpdateRequest.of(download));
        }

        public Optional<Checksum> checksum(HashAlgorithm algorithm) {
            return this.checksums.stream()
                    .filter(checksum -> checksum.algorithm() == algorithm)
                    .findFirst();
        }

        /** True if a SHA-256 or SHA-512 is known; SHA-1 alone does not count for plugins (ADR-026). */
        public boolean hasStrongChecksum() {
            return this.checksums.stream()
                    .anyMatch(checksum -> checksum.algorithm().isStrong());
        }

        /** The same file with more expected hashes. */
        public Artifact with(List<Checksum> more) {
            List<Checksum> all = new ArrayList<>(this.checksums);
            all.addAll(more);
            return new Artifact(this.name, this.download, all, this.fetch);
        }
    }

    public Optional<Artifact> file(String name) {
        return this.files.stream().filter(file -> file.name().equals(name)).findFirst();
    }

    /** True if every file has a SHA-256 or SHA-512, so the version may be installed as a plugin. */
    public boolean hasStrongChecksums() {
        return !this.files.isEmpty() && this.files.stream().allMatch(Artifact::hasStrongChecksum);
    }

    /** The same version with other files (e.g. with checksums added). */
    public Candidate withFiles(List<Artifact> newFiles) {
        return new Candidate(this.versionText, this.version, this.page, newFiles);
    }
}
