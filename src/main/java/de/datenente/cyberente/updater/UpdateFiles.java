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

import java.nio.file.Path;

/**
 * Where the updater puts its files. Paper replaces a plugin jar on the next start with the file of the same
 * name in the update folder ({@code plugins/update/}), so the download gets the name of the running jar, not
 * the one of the release asset. Downloads first go to a temporary file next to the target, so the final move
 * stays in one folder and is atomic.
 */
public final class UpdateFiles {

    /** Suffix of the file being downloaded; it gets its real name only after the checksum matched. */
    static final String DOWNLOAD_SUFFIX = ".download";

    /** Characters allowed in the version part of a backup file name; others become {@code _}. */
    static final String UNSAFE_CHARACTERS = "[^0-9A-Za-z.-]";

    static final String REPLACEMENT = "_";

    static final char EXTENSION_SEPARATOR = '.';

    private UpdateFiles() {}

    /** The new jar in the update folder, named like the running jar. */
    public static Path target(Path updateFolder, Path runningJar) {
        return updateFolder.resolve(runningJar.getFileName().toString());
    }

    /** The download in progress, next to the target (same folder, so the final move is atomic). */
    public static Path temporary(Path target) {
        return target.resolveSibling(target.getFileName() + DOWNLOAD_SUFFIX);
    }

    /** Copy of a replaced file with its version, e.g. {@code backup/CyberEnte-paper-3.1.0.jar}. */
    public static Path backup(Path backupFolder, Path file, String version) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf(EXTENSION_SEPARATOR);
        String base = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        String safeVersion = version.replaceAll(UNSAFE_CHARACTERS, REPLACEMENT);
        return backupFolder.resolve(base + "-" + safeVersion + extension);
    }
}
