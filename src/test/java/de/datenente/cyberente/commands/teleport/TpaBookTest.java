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
package de.datenente.cyberente.commands.teleport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class TpaBookTest {

    static final long SECOND = TimeUnit.SECONDS.toNanos(1);
    static final UUID ALICE = UUID.randomUUID();
    static final UUID BOB = UUID.randomUUID();
    static final UUID CAROL = UUID.randomUUID();

    final TpaBook book = new TpaBook(60 * SECOND, 10 * SECOND);

    @Test
    void latestRequestIsTakenWithoutName() {
        this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.TO_TARGET, 0);
        this.book.add(BOB, "Bob", CAROL, TpaBook.Direction.HERE, SECOND);

        TpaBook.Request latest = this.book.take(CAROL, null, 2 * SECOND).orElseThrow();
        assertEquals(BOB, latest.requester());
        assertEquals(CAROL, latest.mover());
        assertEquals(BOB, latest.destination());
        assertEquals(
                ALICE, this.book.take(CAROL, null, 2 * SECOND).orElseThrow().requester());
        assertTrue(this.book.take(CAROL, null, 2 * SECOND).isEmpty());
    }

    @Test
    void namedRequestAndTpaDirection() {
        this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.TO_TARGET, 0);
        this.book.add(BOB, "Bob", CAROL, TpaBook.Direction.TO_TARGET, 0);

        TpaBook.Request fromAlice = this.book.take(CAROL, ALICE, SECOND).orElseThrow();
        assertEquals(ALICE, fromAlice.mover());
        assertEquals(CAROL, fromAlice.destination());
        assertTrue(this.book.take(CAROL, ALICE, SECOND).isEmpty());
    }

    @Test
    void buttonOfAReplacedRequestDoesNotAcceptTheNewOne() {
        // Alice asks /tpa, then replaces it with /tpahere: the old button must not take the new request
        TpaBook.Request tpa = this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.TO_TARGET, 0);
        TpaBook.Request tpahere = this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.HERE, SECOND);

        assertTrue(this.book.take(CAROL, ALICE, tpa.number(), 2 * SECOND).isEmpty());
        assertTrue(this.book.has(CAROL, ALICE, 2 * SECOND));
        TpaBook.Request taken =
                this.book.take(CAROL, ALICE, tpahere.number(), 2 * SECOND).orElseThrow();
        assertEquals(TpaBook.Direction.HERE, taken.direction());
        assertFalse(this.book.has(CAROL, ALICE, 2 * SECOND));
    }

    @Test
    void typedAnswerWithoutNumberTakesTheCurrentRequest() {
        this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.TO_TARGET, 0);
        this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.HERE, SECOND);

        assertEquals(
                TpaBook.Direction.HERE,
                this.book.take(CAROL, ALICE, 2 * SECOND).orElseThrow().direction());
    }

    @Test
    void numberedTakeIgnoresExpiredRequests() {
        TpaBook.Request request = this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.TO_TARGET, 0);

        assertFalse(this.book.has(CAROL, ALICE, 60 * SECOND));
        assertTrue(this.book.take(CAROL, ALICE, request.number(), 60 * SECOND).isEmpty());
    }

    @Test
    void requestsExpire() {
        TpaBook.Request request = this.book.add(ALICE, "Alice", BOB, TpaBook.Direction.TO_TARGET, 0);

        assertFalse(this.book.expire(request, 59 * SECOND));
        assertTrue(this.book.expire(request, 60 * SECOND));
        assertFalse(this.book.expire(request, 61 * SECOND));

        this.book.add(ALICE, "Alice", CAROL, TpaBook.Direction.TO_TARGET, 0);
        assertTrue(this.book.take(CAROL, null, 60 * SECOND).isEmpty());
    }

    @Test
    void aNewRequestReplacesTheOldOne() {
        TpaBook.Request old = this.book.add(ALICE, "Alice", BOB, TpaBook.Direction.TO_TARGET, 0);
        this.book.add(ALICE, "Alice", BOB, TpaBook.Direction.HERE, 20 * SECOND);

        assertFalse(this.book.expire(old, 60 * SECOND));
        assertEquals(
                TpaBook.Direction.HERE,
                this.book.take(BOB, ALICE, 60 * SECOND).orElseThrow().direction());
    }

    @Test
    void cooldown() {
        assertEquals(0, this.book.cooldownLeft(ALICE, 0));
        this.book.add(ALICE, "Alice", BOB, TpaBook.Direction.TO_TARGET, 0);
        assertEquals(7 * SECOND, this.book.cooldownLeft(ALICE, 3 * SECOND));
        assertEquals(0, this.book.cooldownLeft(ALICE, 10 * SECOND));
    }

    @Test
    void quitRemovesRequestsFromAndToThePlayer() {
        this.book.add(ALICE, "Alice", BOB, TpaBook.Direction.TO_TARGET, 0);
        this.book.add(BOB, "Bob", CAROL, TpaBook.Direction.TO_TARGET, 0);
        this.book.add(CAROL, "Carol", ALICE, TpaBook.Direction.TO_TARGET, 0);

        assertEquals(2, this.book.removeAll(ALICE).size());
        assertTrue(this.book.take(BOB, null, SECOND).isEmpty());
        assertTrue(this.book.take(CAROL, BOB, SECOND).isPresent());
    }
}
