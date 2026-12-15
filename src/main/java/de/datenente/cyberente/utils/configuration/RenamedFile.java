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
package de.datenente.cyberente.utils.configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.logging.Logger;

/** Renames configuration files whose name changed, before they are loaded. */
public final class RenamedFile {

    private RenamedFile() {}

    /**
     * Renames {@code oldName} to {@code newName} in {@code folder} (content and permissions stay). If both exist, the
     * new one wins and the old one stays with a warning. Blocking I/O, cheap if there is nothing to do.
     *
     * @return {@code folder}, so it can be used in a constructor call
     */
    public static Path rename(Logger logger, Path folder, String oldName, String newName) {
        Path old = folder.resolve(oldName);
        Path renamed = folder.resolve(newName);
        if (!Files.isRegularFile(old)) return folder;
        if (Files.exists(renamed)) {
            logger.warning(
                    oldName + " and " + newName + " both exist: using " + newName + ", please delete " + oldName);
            return folder;
        }
        try {
            Files.move(old, renamed, StandardCopyOption.ATOMIC_MOVE);
            logger.info("Renamed " + oldName + " to " + newName);
        } catch (IOException ex) {
            logger.warning("Could not rename " + oldName + " to " + newName + ": " + ex.getMessage());
        }
        return folder;
    }
}
