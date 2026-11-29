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
package de.datenente.cyberente.utils.hibernate;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.hibernate.Session;

/**
 * A repository. All public methods are asynchronous: they run on the database executor and
 * return a {@link CompletableFuture}. Never touch the Bukkit API in their callbacks without
 * hopping back to the right thread (e.g. {@code TaskScheduler#runOn(player, ...)}).
 */
public interface HibernateDatabase {
    HibernateConnection getHibernateConnection();

    Executor getExecutor();

    /**
     * Runs {@code work} in a transaction on the database executor. Failures are logged here (so
     * fire-and-forget callers need no extra handling) and complete the future exceptionally,
     * usually with a {@link DatabaseUnavailableException} when the database is down.
     */
    default <T> CompletableFuture<T> supplyAsync(final String action, final Function<Session, T> work) {
        final Logger logger = this.getHibernateConnection().getLogger();
        final CompletableFuture<T> future;
        try {
            future = CompletableFuture.supplyAsync(
                    () -> this.getHibernateConnection().fromTransaction(work), this.getExecutor());
        } catch (RejectedExecutionException ex) {
            logger.warning("Could not " + action + ": database executor is shut down.");
            return CompletableFuture.failedFuture(new DatabaseUnavailableException("Database is closed.", ex));
        }
        return future.whenComplete((result, throwable) -> {
            if (throwable == null) return;
            final Throwable cause = unwrap(throwable);
            if (cause instanceof DatabaseUnavailableException) {
                logger.warning("Could not " + action + ": " + cause.getMessage());
            } else {
                logger.log(Level.SEVERE, "Could not " + action + "!", cause);
            }
        });
    }

    static Throwable unwrap(final Throwable throwable) {
        Throwable current = throwable;
        while (current instanceof CompletionException && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
