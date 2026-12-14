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
import java.util.List;

/** Test data: candidates and targets without network. */
final class Candidates {

    static final String SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    static final String SHA1 = "a9993e364706816aba3e25717850c26c9cd0d89d";

    private Candidates() {}

    static Candidate strict(String version, Checksum... checksums) {
        return candidate(version, Version.parse(version).orElseThrow(), checksums);
    }

    static Candidate loose(String version, Checksum... checksums) {
        return candidate(version, Version.parseLoose(version).orElse(null), checksums);
    }

    static Candidate candidate(String text, Version version, Checksum... checksums) {
        URI download = URI.create("https://example.org/" + text + "/plugin.jar");
        Candidate.Artifact file = new Candidate.Artifact("plugin.jar", download, List.of(checksums));
        return new Candidate(text, version, URI.create("https://example.org/" + text), List.of(file));
    }

    static Checksum sha256() {
        return new Checksum(HashAlgorithm.SHA256, SHA256);
    }

    static Checksum sha1() {
        return new Checksum(HashAlgorithm.SHA1, SHA1);
    }

    /** A target that only answers the questions of {@link UpdateStatus}. */
    record Target(UpdateSource source, boolean installable) implements UpdateTarget {

        @Override
        public String name() {
            return "Test";
        }

        @Override
        public Installed installed() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean verifiable(Candidate candidate) {
            return candidate.hasStrongChecksums();
        }

        @Override
        public InstallOutcome install(Candidate candidate) {
            throw new UnsupportedOperationException();
        }
    }

    /** A source that returns fixed candidates. */
    record Fixed(UpdateCandidates candidates) implements UpdateSource {

        @Override
        public UpdateCandidates check(Installed installed) {
            return this.candidates;
        }

        @Override
        public String describe() {
            return "Test";
        }
    }
}
