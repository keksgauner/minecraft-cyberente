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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PlayerQueueTest {

    static final UUID ALEX = new UUID(0, 1);
    static final UUID SAM = new UUID(0, 2);

    final ExecutorService executor = Executors.newFixedThreadPool(2);
    final PlayerQueue queue = new PlayerQueue(this.executor);

    @AfterEach
    void tearDown() {
        this.executor.shutdownNow();
    }

    /** Two threads, but the slow first job must not be overtaken. */
    @Test
    void jobsOfOnePlayerKeepTheirOrder() throws Exception {
        CountDownLatch slow = new CountDownLatch(1);
        List<Integer> order = new ArrayList<>();
        this.queue.submit(ALEX, () -> {
            await(slow);
            return order.add(0);
        });
        CompletableFuture<Boolean> last = null;
        for (int i = 1; i <= 50; i++) {
            int number = i;
            last = this.queue.submit(ALEX, () -> order.add(number));
        }
        // Another player does not wait
        assertEquals("sam", this.queue.submit(SAM, () -> "sam").get(5, TimeUnit.SECONDS));
        assertFalse(last.isDone());

        slow.countDown();
        last.get(5, TimeUnit.SECONDS);
        for (int i = 0; i <= 50; i++) assertEquals(i, order.get(i));
    }

    @Test
    void failedJobDoesNotStopTheNext() throws Exception {
        CompletableFuture<Object> failed = this.queue.submit(ALEX, () -> {
            throw new IllegalStateException("database");
        });
        assertEquals("next", this.queue.submit(ALEX, () -> "next").get(5, TimeUnit.SECONDS));
        assertTrue(failed.isCompletedExceptionally());
    }

    @Test
    void finishedPlayersAreForgotten() {
        PlayerQueue direct = new PlayerQueue(Runnable::run);
        direct.submit(ALEX, () -> 1);
        assertEquals(0, direct.size());
    }

    /** Server stop: the journal keeps the items, nothing may throw on the player's thread. */
    @Test
    void closedExecutorFailsTheFutureOnly() {
        this.executor.shutdown();
        assertTrue(this.queue.submit(ALEX, () -> 1).isCompletedExceptionally());
        assertEquals(0, this.queue.size());
    }

    static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
