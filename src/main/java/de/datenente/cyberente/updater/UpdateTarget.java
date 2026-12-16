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

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Something the updater looks after: a plugin jar ({@link PluginTarget}) or the resource pack. All methods may
 * do blocking I/O and run on async threads only.
 */
public interface UpdateTarget {

    /** Name for messages and logs, e.g. {@code ViaVersion}. */
    String name();

    /** Name for {@code /cyberente update install <key>}: lower case, no spaces. */
    default String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** What is installed now (may read files). */
    Installed installed();

    UpdateSource source();

    /** True if {@code candidate} has the checksums this target needs to install it. */
    boolean verifiable(Candidate candidate);

    /** Downloads and puts {@code candidate} in place. */
    InstallOutcome install(Candidate candidate) throws IOException;

    /** True if the target is not installed yet and would be installed ({@code installMissing}). */
    default boolean missing() {
        return false;
    }

    /** True if updates are installed after a check without a command ({@code autoUpdate}, ADR-027). */
    default boolean autoUpdate() {
        return false;
    }

    /** Installs the parts {@code autoUpdate} covers; plugins install everything. */
    default InstallOutcome installAutomatically(Candidate candidate) throws IOException {
        return install(candidate);
    }

    /** What {@code autoUpdate} covers, for the overview (e.g. {@code ResourcePack (Java)}). */
    default String autoUpdateText() {
        return name();
    }

    /** Names of the files whose replaced copies go into the backup folder (for {@code /cyberente update info}). */
    default List<String> backupFiles() {
        return List.of();
    }

    /** Extra lines for the overview (e.g. the SHA-1 of the resource pack). */
    default List<MessageLine> details(UpdateCandidates candidates) {
        return List.of();
    }
}
