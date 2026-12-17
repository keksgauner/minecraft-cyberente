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
package de.datenente.cyberente.staff;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Two-way sync of a silently opened container ({@link SilentContainers}): the player works on a copy, the world (other
 * players, hoppers) on the real inventory. {@code base} is the state both had at the last sync. A slot the player
 * changed goes to the real inventory, a slot the world changed goes to the copy; if both changed the same slot, the
 * world wins (the player's change of that slot is lost). Pure logic, generic so it can be tested without a server.
 */
final class ContainerMerge {

    private ContainerMerge() {}

    /**
     * One slot to write.
     *
     * @param slot index in the inventory
     * @param item new content (null = empty)
     * @param toReal true: write into the real inventory, false: into the copy
     */
    record Change<T>(int slot, T item, boolean toReal) {}

    /** The changes for one sync; {@code base} is updated to the merged state. All arrays have the same length. */
    static <T> List<Change<T>> merge(T[] copy, T[] base, T[] real, BiPredicate<T, T> same) {
        List<Change<T>> changes = new ArrayList<>();
        for (int slot = 0; slot < base.length; slot++) {
            boolean worldChanged = !same.test(real[slot], base[slot]);
            boolean playerChanged = !same.test(copy[slot], base[slot]);
            if (worldChanged) {
                base[slot] = real[slot];
                if (!same.test(copy[slot], real[slot])) changes.add(new Change<>(slot, real[slot], false));
            } else if (playerChanged) {
                base[slot] = copy[slot];
                changes.add(new Change<>(slot, copy[slot], true));
            }
        }
        return changes;
    }
}
