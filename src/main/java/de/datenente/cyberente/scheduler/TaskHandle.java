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
package de.datenente.cyberente.scheduler;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.jspecify.annotations.Nullable;

/**
 * Platform neutral handle of a scheduled task. Wraps a Paper/Folia {@link ScheduledTask}.
 */
public final class TaskHandle {

    /** Handle for a task that was never scheduled (e.g. after {@link TaskScheduler#shutdown()}). */
    public static final TaskHandle NONE = new TaskHandle(null);

    final @Nullable ScheduledTask task;

    TaskHandle(@Nullable ScheduledTask task) {
        this.task = task;
    }

    static TaskHandle of(@Nullable ScheduledTask task) {
        return task == null ? NONE : new TaskHandle(task);
    }

    /** Cancels the task. Running executions finish, further executions are prevented. */
    public void cancel() {
        if (this.task != null) {
            this.task.cancel();
        }
    }

    /** @return true if the task was cancelled or never scheduled. */
    public boolean isCancelled() {
        return this.task == null || this.task.isCancelled();
    }
}
