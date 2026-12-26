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
import org.jspecify.annotations.Nullable;

/** The items a player carries, and the mark that says to which world group they belong. On the player's thread. */
interface Carrier {

    /** The mark, saved in the player's own data file together with the items; null if there is none yet. */
    @Nullable String group();

    void setGroup(String group);

    /** The items as they are now, including those on the cursor and in the crafting grid. */
    GroupItems read();

    /**
     * Decodes items without changing anything.
     *
     * @param items null for an empty inventory
     * @return replaces the carried items; if that throws, the old items are back
     * @throws IOException if the items cannot be read
     */
    Runnable prepare(@Nullable GroupItems items) throws IOException;

    /** Writes the player's data file now, so a crash does not bring back the items from before the switch. */
    void saveFile();
}
