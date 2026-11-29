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
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * {@link TaskScheduler} backed by the Paper/Folia region schedulers. Paper implements the same
 * API on its main thread, so this single implementation works on both platforms.
 */
public final class PaperFoliaTaskScheduler implements TaskScheduler {

    final Plugin plugin;
    final Server server;
    final Set<ScheduledTask> tracked = ConcurrentHashMap.newKeySet();
    volatile boolean shutdown;

    public PaperFoliaTaskScheduler(Plugin plugin) {
        this.plugin = plugin;
        this.server = plugin.getServer();
    }

    static long ticks(long ticks) {
        return Math.max(1L, ticks);
    }

    static long millis(Duration duration) {
        return Math.max(0L, duration.toMillis());
    }

    Consumer<ScheduledTask> once(Runnable task) {
        return scheduledTask -> {
            try {
                task.run();
            } finally {
                this.tracked.remove(scheduledTask);
            }
        };
    }

    static Consumer<ScheduledTask> repeating(Consumer<TaskHandle> task) {
        return scheduledTask -> task.accept(TaskHandle.of(scheduledTask));
    }

    @Nullable TaskHandle track(Supplier<@Nullable ScheduledTask> scheduling) {
        if (this.shutdown) {
            this.plugin.getLogger().fine("Task rejected, scheduler is shut down.");
            return TaskHandle.NONE;
        }
        // Drop finished/cancelled tasks (e.g. timers cancelled from inside or retired entity tasks)
        this.tracked.removeIf(
                task -> task.isCancelled() || task.getExecutionState() == ScheduledTask.ExecutionState.FINISHED);

        ScheduledTask task = scheduling.get();
        if (task == null) return null;
        this.tracked.add(task);
        return TaskHandle.of(task);
    }

    TaskHandle trackNonNull(Supplier<ScheduledTask> scheduling) {
        TaskHandle handle = this.track(scheduling);
        return handle == null ? TaskHandle.NONE : handle;
    }

    @Override
    public TaskHandle runGlobal(Runnable task) {
        return this.trackNonNull(() -> this.server.getGlobalRegionScheduler().run(this.plugin, this.once(task)));
    }

    @Override
    public TaskHandle runGlobalLater(Runnable task, long delayTicks) {
        return this.trackNonNull(() ->
                this.server.getGlobalRegionScheduler().runDelayed(this.plugin, this.once(task), ticks(delayTicks)));
    }

    @Override
    public TaskHandle runGlobalTimer(Consumer<TaskHandle> task, long delayTicks, long periodTicks) {
        return this.trackNonNull(() -> this.server
                .getGlobalRegionScheduler()
                .runAtFixedRate(this.plugin, repeating(task), ticks(delayTicks), ticks(periodTicks)));
    }

    @Override
    public TaskHandle runAt(Location location, Runnable task) {
        return this.trackNonNull(() -> this.server.getRegionScheduler().run(this.plugin, location, this.once(task)));
    }

    @Override
    public TaskHandle runAtLater(Location location, Runnable task, long delayTicks) {
        return this.trackNonNull(() ->
                this.server.getRegionScheduler().runDelayed(this.plugin, location, this.once(task), ticks(delayTicks)));
    }

    @Override
    public @Nullable TaskHandle runOn(Entity entity, Runnable task, @Nullable Runnable retired) {
        return this.track(() -> entity.getScheduler().run(this.plugin, this.once(task), retired));
    }

    @Override
    public @Nullable TaskHandle runOnLater(Entity entity, Runnable task, @Nullable Runnable retired, long delayTicks) {
        return this.track(
                () -> entity.getScheduler().runDelayed(this.plugin, this.once(task), retired, ticks(delayTicks)));
    }

    @Override
    public @Nullable TaskHandle runOnTimer(
            Entity entity, Consumer<TaskHandle> task, @Nullable Runnable retired, long delayTicks, long periodTicks) {
        return this.track(() -> entity.getScheduler()
                .runAtFixedRate(this.plugin, repeating(task), retired, ticks(delayTicks), ticks(periodTicks)));
    }

    @Override
    public TaskHandle runAsync(Runnable task) {
        return this.trackNonNull(() -> this.server.getAsyncScheduler().runNow(this.plugin, this.once(task)));
    }

    @Override
    public TaskHandle runAsyncLater(Runnable task, Duration delay) {
        return this.trackNonNull(() -> this.server
                .getAsyncScheduler()
                .runDelayed(this.plugin, this.once(task), millis(delay), TimeUnit.MILLISECONDS));
    }

    @Override
    public TaskHandle runAsyncTimer(Consumer<TaskHandle> task, Duration delay, Duration period) {
        return this.trackNonNull(() -> this.server
                .getAsyncScheduler()
                .runAtFixedRate(
                        this.plugin,
                        repeating(task),
                        millis(delay),
                        Math.max(1L, period.toMillis()),
                        TimeUnit.MILLISECONDS));
    }

    @Override
    public void shutdown() {
        this.shutdown = true;
        for (ScheduledTask task : this.tracked) {
            task.cancel();
        }
        this.tracked.clear();
        // Region and entity schedulers have no bulk cancel; their tracked tasks were cancelled above
        this.server.getGlobalRegionScheduler().cancelTasks(this.plugin);
        this.server.getAsyncScheduler().cancelTasks(this.plugin);
    }
}
