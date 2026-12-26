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

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The database table of the inventories. Blocking: call it on the database executor only. */
public interface InventoryStore {

    /**
     * @param rule what happened; {@link WriteRule#OUTDATED} and {@link WriteRule#CONFLICT} changed nothing
     * @param row the row that was there before, null if there was none
     */
    record Result(WriteRule rule, @Nullable StoredInventory row) {}

    /**
     * All rows of a player.
     *
     * @throws RuntimeException if the database cannot be read; never an empty list then
     */
    List<StoredInventory> load(UUID player);

    /**
     * Stores the write in one transaction, as {@link WriteRule} says.
     *
     * @throws RuntimeException if it was not committed
     */
    Result save(InventoryWrite write);
}
