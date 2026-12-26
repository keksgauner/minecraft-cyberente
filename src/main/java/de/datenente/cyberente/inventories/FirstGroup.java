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

/**
 * Which group the items of a player belong to who has no group mark yet: a new player, or the first join since the
 * inventories moved to the database.
 */
final class FirstGroup {

    /** Items whose group is not known. Not a possible name of a real group, so nothing gets overwritten. */
    static final String UNKNOWN_GROUP = "?unknown";

    private FirstGroup() {}

    /**
     * Normally the group of the world the player is in. Not if that world replaced a missing one <b>and</b> the
     * player left this group last: then they went to another group and still carry its items.
     *
     * @param lastLeft see {@link Snapshot#lastLeft()}
     */
    static String decide(String joinGroup, boolean lastWorldMissing, @Nullable String lastLeft) {
        return lastWorldMissing && joinGroup.equals(lastLeft) ? UNKNOWN_GROUP : joinGroup;
    }
}
