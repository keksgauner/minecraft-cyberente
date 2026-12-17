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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class ContainerMergeTest {

    @Test
    void playerChangesGoToTheRealInventory() {
        String[] base = {"stone", null, "dirt"};
        List<ContainerMerge.Change<String>> changes = ContainerMerge.merge(
                new String[] {null, "stone", "dirt"}, base, new String[] {"stone", null, "dirt"}, Objects::equals);

        assertEquals(
                List.of(new ContainerMerge.Change<>(0, null, true), new ContainerMerge.Change<>(1, "stone", true)),
                changes);
        assertArrayEquals(new String[] {null, "stone", "dirt"}, base);
    }

    @Test
    void worldChangesGoToTheCopy() {
        String[] base = {"stone", null};
        List<ContainerMerge.Change<String>> changes = ContainerMerge.merge(
                new String[] {"stone", null}, base, new String[] {null, "hopper item"}, Objects::equals);

        assertEquals(
                List.of(
                        new ContainerMerge.Change<>(0, null, false),
                        new ContainerMerge.Change<>(1, "hopper item", false)),
                changes);
        assertArrayEquals(new String[] {null, "hopper item"}, base);
    }

    @Test
    void theWorldWinsWhenBothChangedASlot() {
        String[] base = {"stone"};
        List<ContainerMerge.Change<String>> changes =
                ContainerMerge.merge(new String[] {"dirt"}, base, new String[] {"sand"}, Objects::equals);

        assertEquals(List.of(new ContainerMerge.Change<>(0, "sand", false)), changes);
        assertArrayEquals(new String[] {"sand"}, base);
    }

    @Test
    void nothingChangedNothingToDo() {
        assertTrue(ContainerMerge.merge(new String[] {"a"}, new String[] {"a"}, new String[] {"a"}, Objects::equals)
                .isEmpty());
        // both made the same change
        String[] base = {"a"};
        assertTrue(ContainerMerge.merge(new String[] {"b"}, base, new String[] {"b"}, Objects::equals)
                .isEmpty());
        assertArrayEquals(new String[] {"b"}, base);
    }
}
