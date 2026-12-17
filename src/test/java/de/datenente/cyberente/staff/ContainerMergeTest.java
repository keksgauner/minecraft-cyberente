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

    /** A stack for the tests: item name and amount, max 64; "shulker" is not allowed. */
    record Stack(String item, int amount) {}

    static final ContainerMerge.Items<Stack> ITEMS = new ContainerMerge.Items<>() {
        @Override
        public boolean same(Stack first, Stack second) {
            return Objects.equals(first, second);
        }

        @Override
        public boolean similar(Stack first, Stack second) {
            return first.item().equals(second.item());
        }

        @Override
        public int amount(Stack item) {
            return item == null ? 0 : item.amount();
        }

        @Override
        public int maxStack(Stack item) {
            return 64;
        }

        @Override
        public Stack withAmount(Stack item, int amount) {
            return amount <= 0 ? null : new Stack(item.item(), amount);
        }

        @Override
        public boolean allowed(Stack item) {
            return !item.item().equals("shulker");
        }
    };

    static Stack stone(int amount) {
        return new Stack("stone", amount);
    }

    static Stack dirt(int amount) {
        return new Stack("dirt", amount);
    }

    static Stack[] slots(Stack... stacks) {
        return stacks;
    }

    static ContainerMerge.Change<Stack> toReal(int slot, Stack item) {
        return new ContainerMerge.Change<>(slot, item, true);
    }

    static ContainerMerge.Change<Stack> toCopy(int slot, Stack item) {
        return new ContainerMerge.Change<>(slot, item, false);
    }

    @Test
    void playerChangesGoToTheRealInventory() {
        Stack[] base = slots(stone(64), null, dirt(1));
        ContainerMerge.Result<Stack> result =
                ContainerMerge.merge(slots(null, stone(64), dirt(1)), base, slots(stone(64), null, dirt(1)), ITEMS);

        assertEquals(List.of(toReal(0, null), toReal(1, stone(64))), result.changes());
        assertTrue(result.giveBack().isEmpty() && result.takeBack().isEmpty());
        assertArrayEquals(slots(null, stone(64), dirt(1)), base);
    }

    @Test
    void worldChangesGoToTheCopy() {
        Stack[] base = slots(stone(64), null);
        ContainerMerge.Result<Stack> result =
                ContainerMerge.merge(slots(stone(64), null), base, slots(null, dirt(1)), ITEMS);

        assertEquals(List.of(toCopy(0, null), toCopy(1, dirt(1))), result.changes());
        assertArrayEquals(slots(null, dirt(1)), base);
    }

    @Test
    void nothingChangedNothingToDo() {
        Stack[] base = slots(stone(5), null);
        assertTrue(ContainerMerge.merge(slots(stone(5), null), base, slots(stone(5), null), ITEMS)
                .isEmpty());
        assertArrayEquals(slots(stone(5), null), base);
    }

    @Test
    void hopperPullsWhilePlayerTakesTheStack() {
        // staff takes all 64, a hopper below pulls 1 in the same tick: only 63 were there for the player
        Stack[] base = slots(stone(64));
        ContainerMerge.Result<Stack> result = ContainerMerge.merge(slots((Stack) null), base, slots(stone(63)), ITEMS);

        assertEquals(List.of(toReal(0, null)), result.changes());
        assertEquals(List.of(stone(1)), result.takeBack());
        assertTrue(result.giveBack().isEmpty());
        assertArrayEquals(slots((Stack) null), base);
    }

    @Test
    void hopperPushesWhilePlayerPutsIn() {
        // player adds 40 to 10, a hopper adds 1: 51 in the chest, nothing lost
        Stack[] base = slots(stone(10));
        ContainerMerge.Result<Stack> result = ContainerMerge.merge(slots(stone(50)), base, slots(stone(11)), ITEMS);

        assertEquals(List.of(toReal(0, stone(51)), toCopy(0, stone(51))), result.changes());
        assertTrue(result.giveBack().isEmpty() && result.takeBack().isEmpty());
        assertArrayEquals(slots(stone(51)), base);
    }

    @Test
    void overflowIsGivenBack() {
        // player fills 10 up to 64, a hopper adds 5 at the same time: 5 do not fit
        Stack[] base = slots(stone(10));
        ContainerMerge.Result<Stack> result = ContainerMerge.merge(slots(stone(64)), base, slots(stone(15)), ITEMS);

        assertEquals(List.of(toReal(0, stone(64))), result.changes());
        assertEquals(List.of(stone(5)), result.giveBack());
        assertArrayEquals(slots(stone(64)), base);
    }

    @Test
    void twoPlayersTakeTheSameStack() {
        // the other player already took the stack: this player's take is undone
        Stack[] base = slots(stone(64));
        ContainerMerge.Result<Stack> result =
                ContainerMerge.merge(slots((Stack) null), base, slots((Stack) null), ITEMS);

        assertTrue(result.changes().isEmpty());
        assertEquals(List.of(stone(64)), result.takeBack());
        assertArrayEquals(slots((Stack) null), base);
    }

    @Test
    void differentItemsInTheSameSlotUndoThePlayersChange() {
        // player swapped stone for dirt, the other player put sand there: the world wins, player gets dirt back,
        // loses the stone again
        Stack[] base = slots(stone(3));
        Stack sand = new Stack("sand", 2);
        ContainerMerge.Result<Stack> result = ContainerMerge.merge(slots(dirt(4)), base, slots(sand), ITEMS);

        assertEquals(List.of(toCopy(0, sand)), result.changes());
        assertEquals(List.of(dirt(4)), result.giveBack());
        assertEquals(List.of(stone(3)), result.takeBack());
        assertArrayEquals(slots(sand), base);
    }

    @Test
    void puttingInWhileAnotherPlayerFillsTheSlotGivesBack() {
        Stack[] base = slots((Stack) null);
        ContainerMerge.Result<Stack> result = ContainerMerge.merge(slots(dirt(10)), base, slots(stone(1)), ITEMS);

        assertEquals(List.of(toCopy(0, stone(1))), result.changes());
        assertEquals(List.of(dirt(10)), result.giveBack());
        assertTrue(result.takeBack().isEmpty());
    }

    @Test
    void forbiddenItemsAreGivenBack() {
        Stack shulker = new Stack("shulker", 1);
        Stack[] base = slots((Stack) null);
        ContainerMerge.Result<Stack> result = ContainerMerge.merge(slots(shulker), base, slots((Stack) null), ITEMS);

        assertEquals(List.of(toCopy(0, null)), result.changes());
        assertEquals(List.of(shulker), result.giveBack());
        assertArrayEquals(slots((Stack) null), base);
    }

    @Test
    void revertUndoesThePlayersChanges() {
        // container broken: what the player took is taken back, what they put in is given back
        ContainerMerge.Result<Stack> result = ContainerMerge.revert(
                slots(null, stone(20), dirt(5), stone(1)), slots(stone(64), stone(10), dirt(5), dirt(2)), ITEMS);

        assertTrue(result.changes().isEmpty());
        assertEquals(List.of(stone(10), stone(1)), result.giveBack());
        assertEquals(List.of(stone(64), dirt(2)), result.takeBack());
    }
}
