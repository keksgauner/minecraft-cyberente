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

import java.time.Duration;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Scheduling strategy used by the whole plugin. Implementations pick the right thread for the
 * job: the global region (world independent game state), a region (blocks at a location), an
 * entity's owning region, or an async worker (I/O, database).
 *
 * <p>Tick delays below one tick are clamped to one tick. Timers receive their own
 * {@link TaskHandle} so they can cancel themselves.
 */
public interface TaskScheduler {

    // Global region (on Paper: main thread)
    TaskHandle runGlobal(Runnable task);

    TaskHandle runGlobalLater(Runnable task, long delayTicks);

    TaskHandle runGlobalTimer(Consumer<TaskHandle> task, long delayTicks, long periodTicks);

    // Region owning the given location
    TaskHandle runAt(Location location, Runnable task);

    TaskHandle runAtLater(Location location, Runnable task, long delayTicks);

    // Region owning the given entity, follows the entity across regions.
    // Returns null if the entity is already removed; retired runs if the entity is removed before execution.
    @Nullable TaskHandle runOn(Entity entity, Runnable task, @Nullable Runnable retired);

    @Nullable TaskHandle runOnLater(Entity entity, Runnable task, @Nullable Runnable retired, long delayTicks);

    @Nullable TaskHandle runOnTimer(
            Entity entity, Consumer<TaskHandle> task, @Nullable Runnable retired, long delayTicks, long periodTicks);

    // Async (never touch world state here)
    TaskHandle runAsync(Runnable task);

    TaskHandle runAsyncLater(Runnable task, Duration delay);

    TaskHandle runAsyncTimer(Consumer<TaskHandle> task, Duration delay, Duration period);

    /** Cancels all tasks of the plugin. Afterwards no new tasks are accepted. */
    void shutdown();
}
