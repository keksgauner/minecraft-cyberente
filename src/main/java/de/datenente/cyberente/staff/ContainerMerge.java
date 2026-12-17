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
import org.jspecify.annotations.Nullable;

/**
 * Two-way sync of a silently opened container ({@link SilentContainers}): the player works on a copy, the world (other
 * players, hoppers) on the real inventory. {@code base} is the state both had at the last sync. A slot only the player
 * changed goes to the real inventory, a slot only the world changed goes to the copy. If both changed the same slot,
 * the amounts are merged when all stacks are the same item ({@code real + (copy - base)}); otherwise the world wins and
 * the player's change of that slot is undone: what the player took is taken back from them, what they put in is given
 * back. Items are never duplicated or lost. Pure logic, generic so it can be tested without a server.
 */
final class ContainerMerge {

    private ContainerMerge() {}

    /** Item operations; {@code null} or an amount of 0 is an empty slot. */
    interface Items<T> {

        /** Same item and amount; both empty counts as same. */
        boolean same(@Nullable T first, @Nullable T second);

        /** Same item ignoring the amount; both are not empty. */
        boolean similar(T first, T second);

        int amount(@Nullable T item);

        int maxStack(T item);

        /** A copy of the item with the amount; {@code null} for 0. */
        @Nullable T withAmount(T item, int amount);

        /** Whether the player may put the item into this container. */
        boolean allowed(T item);
    }

    /**
     * One slot to write.
     *
     * @param slot index in the inventory
     * @param item new content (null = empty)
     * @param toReal true: write into the real inventory, false: into the copy
     */
    record Change<T>(int slot, @Nullable T item, boolean toReal) {}

    /**
     * The outcome of a sync.
     *
     * @param changes slots to write
     * @param giveBack items the player put in that could not be kept; return them to the player
     * @param takeBack items the player took that the world had taken as well; remove them from the player
     */
    record Result<T>(List<Change<T>> changes, List<T> giveBack, List<T> takeBack) {

        boolean isEmpty() {
            return this.changes.isEmpty() && this.giveBack.isEmpty() && this.takeBack.isEmpty();
        }
    }

    /** The changes for one sync; {@code base} is updated to the merged state. All arrays have the same length. */
    static <T> Result<T> merge(@Nullable T[] copy, @Nullable T[] base, @Nullable T[] real, Items<T> items) {
        Result<T> result = new Result<>(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (int slot = 0; slot < base.length; slot++) {
            mergeSlot(slot, copy[slot], base, real[slot], items, result);
        }
        return result;
    }

    /**
     * Undoes the player's changes since the last sync when the copy can no longer be synced (container gone, out of
     * reach, other size): what the player took is taken back, what they put in is given back.
     */
    static <T> Result<T> revert(@Nullable T[] copy, @Nullable T[] base, Items<T> items) {
        Result<T> result = new Result<>(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (int slot = 0; slot < base.length; slot++) {
            if (!items.same(copy[slot], base[slot])) undo(base[slot], copy[slot], items, result);
        }
        return result;
    }

    private static <T> void mergeSlot(
            int slot, @Nullable T copy, @Nullable T[] base, @Nullable T real, Items<T> items, Result<T> result) {
        @Nullable T before = base[slot];
        boolean worldChanged = !items.same(real, before);
        boolean playerChanged = !items.same(copy, before);
        if (!playerChanged) {
            if (!worldChanged) return;
            base[slot] = real;
            if (!items.same(copy, real)) result.changes.add(new Change<>(slot, real, false));
            return;
        }
        if (isEmpty(copy, items) || items.allowed(copy)) {
            if (!worldChanged) {
                base[slot] = copy;
                result.changes.add(new Change<>(slot, copy, true));
                return;
            }
            @Nullable T kind = commonKind(before, copy, real, items);
            if (kind != null) {
                mergeAmounts(slot, kind, copy, before, real, base, items, result);
                return;
            }
        }
        // not mergeable: the world's state stays, the player's change is undone
        base[slot] = real;
        result.changes.add(new Change<>(slot, real, false));
        undo(before, copy, items, result);
    }

    private static <T> void mergeAmounts(
            int slot,
            T kind,
            @Nullable T copy,
            @Nullable T before,
            @Nullable T real,
            @Nullable T[] base,
            Items<T> items,
            Result<T> result) {
        int merged = items.amount(real) + items.amount(copy) - items.amount(before);
        int stored = Math.clamp(merged, 0, items.maxStack(kind));
        @Nullable T item = items.withAmount(kind, stored);
        if (merged > stored) result.giveBack.add(items.withAmount(kind, merged - stored));
        if (merged < 0) result.takeBack.add(items.withAmount(kind, -merged));
        base[slot] = item;
        if (!items.same(real, item)) result.changes.add(new Change<>(slot, item, true));
        if (!items.same(copy, item)) result.changes.add(new Change<>(slot, item, false));
    }

    /** The player went from {@code before} to {@code copy}; undo it outside the container. */
    private static <T> void undo(@Nullable T before, @Nullable T copy, Items<T> items, Result<T> result) {
        boolean hadBefore = !isEmpty(before, items);
        boolean hasCopy = !isEmpty(copy, items);
        if (hadBefore && hasCopy && items.similar(before, copy)) {
            int difference = items.amount(copy) - items.amount(before);
            if (difference > 0) result.giveBack.add(items.withAmount(copy, difference));
            if (difference < 0) result.takeBack.add(items.withAmount(before, -difference));
            return;
        }
        if (hadBefore) result.takeBack.add(before);
        if (hasCopy) result.giveBack.add(copy);
    }

    /** The item all non-empty stacks share, preferring the real one; null if they differ or all are empty. */
    private static <T> @Nullable T commonKind(@Nullable T before, @Nullable T copy, @Nullable T real, Items<T> items) {
        @Nullable T kind = null;
        for (T item : nonEmpty(items, real, copy, before)) {
            if (kind == null) {
                kind = item;
            } else if (!items.similar(kind, item)) {
                return null;
            }
        }
        return kind;
    }

    @SafeVarargs
    private static <T> List<T> nonEmpty(Items<T> items, @Nullable T... stacks) {
        List<T> list = new ArrayList<>();
        for (T stack : stacks) {
            if (!isEmpty(stack, items)) list.add(stack);
        }
        return list;
    }

    private static <T> boolean isEmpty(@Nullable T item, Items<T> items) {
        return item == null || items.amount(item) <= 0;
    }
}
