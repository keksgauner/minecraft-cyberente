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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * Runs the jobs of one player one after the other, in the order they came; jobs of different players may run at the same
 * time. Works across rejoins.
 */
final class PlayerQueue {

    private final Executor executor;
    private final Map<UUID, CompletableFuture<?>> last = new ConcurrentHashMap<>();

    PlayerQueue(Executor executor) {
        this.executor = executor;
    }

    /** The future fails if the job throws or the executor is shut down; later jobs run anyway. */
    @SuppressWarnings("unchecked")
    <T> CompletableFuture<T> submit(UUID player, Supplier<T> job) {
        CompletableFuture<T> next = (CompletableFuture<T>) this.last.compute(player, (id, before) -> {
            CompletableFuture<?> previous = before == null ? CompletableFuture.completedFuture(null) : before;
            return previous.handleAsync((result, error) -> job.get(), this.executor);
        });
        next.whenComplete((result, error) -> this.last.remove(player, next));
        return next;
    }

    /** Players with unfinished jobs. */
    int size() {
        return this.last.size();
    }
}
