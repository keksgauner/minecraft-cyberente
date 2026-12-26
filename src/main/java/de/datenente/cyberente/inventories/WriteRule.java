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

import org.jspecify.annotations.Nullable;

/** What to do with a write, given the version the database already has. */
public enum WriteRule {
    INSERT,
    UPDATE,
    /** This very write is already stored (crash between commit and deleting the journal file). */
    ALREADY_STORED,
    /** The row is newer than the write: the row stays. */
    OUTDATED,
    /** Someone else wrote in between: keep a copy of the row before replacing it. */
    CONFLICT;

    /** @param stored version of the row, null if there is none */
    public static WriteRule of(@Nullable Long stored, InventoryWrite write) {
        if (stored == null) return INSERT;
        if (stored == write.version()) return ALREADY_STORED;
        if (stored > write.version()) return OUTDATED;
        return stored <= write.base() ? UPDATE : CONFLICT;
    }
}
