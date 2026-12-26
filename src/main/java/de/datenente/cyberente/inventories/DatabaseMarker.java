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
package de.datenente.cyberente.inventories;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Remembers in a small file that inventories were stored in the database. Without it the local files are all there is,
 * so a server without a database can keep switching inventories; with it, a silent database means "unknown".
 */
final class DatabaseMarker {

    static final String FILE_NAME = "database-used";

    private final Path file;

    DatabaseMarker(Path inventoryFolder) {
        this.file = inventoryFolder.resolve(FILE_NAME);
    }

    boolean isSet() {
        // In doubt (no access) it counts as set
        return !Files.notExists(this.file);
    }

    /** @throws UncheckedIOException if it cannot be written; the database must not be used then */
    void set() {
        if (Files.exists(this.file)) return;
        try {
            Files.createDirectories(this.file.getParent());
            Files.writeString(this.file, "CyberEnte stores inventories in the database. Do not delete this file.\n");
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not write " + this.file, ex);
        }
    }
}
