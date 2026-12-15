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
package de.datenente.cyberente.restart;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Work during which the server must not restart (installations of the updater, creating, unloading or deleting
 * worlds). {@link ServerRestart} waits at the end of a countdown until nothing is running any more. Thread-safe.
 */
public final class CriticalWork {

    /** Running work by name (for the log), counted because the same kind may run twice. */
    final Map<String, Integer> running = new ConcurrentHashMap<>();

    /** Marks the end of one piece of work; closing twice does nothing. */
    public interface Ticket extends AutoCloseable {
        @Override
        void close();
    }

    /** Marks {@code what} (English, for the log) as running until the ticket is closed. */
    public Ticket begin(String what) {
        this.running.merge(what, 1, Integer::sum);
        boolean[] closed = {false};
        return () -> {
            synchronized (closed) {
                if (closed[0]) return;
                closed[0] = true;
            }
            this.running.computeIfPresent(what, (key, count) -> count <= 1 ? null : count - 1);
        };
    }

    public boolean isBusy() {
        return !this.running.isEmpty();
    }

    /** What is running now, sorted, for the log. */
    public List<String> names() {
        return this.running.keySet().stream().sorted().toList();
    }
}
