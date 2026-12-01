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
package de.datenente.cyberente.special;

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import java.util.Locale;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * BossBar with the time of the main world: the in-game clock and how long until night (or day).
 * The bar empties towards the next change.
 *
 * <pre>
 * ☀ 14:30 Uhr · Nacht in 4:12
 * ☾ 21:15 Uhr · Tag in 3:05
 * </pre>
 */
public class DayNight {

    /** Ticks of a Minecraft day; the night starts half way (time 12000). */
    static final long DAY_LENGTH = 24_000L;

    static final long NIGHT_START = DAY_LENGTH / 2;
    static final long TICKS_PER_SECOND = 20L;
    /** Time 0 is 6:00 in the morning; one in-game hour has 1000 ticks. */
    static final long TICKS_PER_HOUR = 1_000L;

    static final int CLOCK_OFFSET_HOURS = 6;
    /** The bar is updated once a second. */
    static final long UPDATE_TICKS = TICKS_PER_SECOND;

    static final String DAY_TITLE =
            "<gold>\u2600</gold> <yellow>{0} Uhr</yellow> <dark_gray>\u00B7</dark_gray> <gray>Nacht in</gray> <white>{1}</white>";
    static final String NIGHT_TITLE =
            "<aqua>\u263E</aqua> <light_purple>{0} Uhr</light_purple> <dark_gray>\u00B7</dark_gray> <gray>Tag in</gray> <white>{1}</white>";

    volatile BossBar bossBar;
    TaskHandle cycleTask;

    final TaskScheduler scheduler;

    public DayNight(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    public void startDayNightCycleTask() {
        if (this.bossBar != null) return;

        BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
        this.bossBar = bar;
        Bukkit.getOnlinePlayers().forEach(player -> player.showBossBar(bar));

        this.cycleTask = this.scheduler.runGlobalTimer(this::update, 1L, UPDATE_TICKS);
    }

    void update(TaskHandle handle) {
        BossBar bar = this.bossBar;
        if (bar == null) {
            handle.cancel();
            return;
        }
        World world = Bukkit.getWorlds().getFirst(); // main world
        long time = world.getTime(); // 0 .. DAY_LENGTH - 1

        boolean day = time < NIGHT_START;
        long phaseEnd = day ? NIGHT_START : DAY_LENGTH;
        long remainingTicks = phaseEnd - time;

        bar.name(Message.text(day ? DAY_TITLE : NIGHT_TITLE, clock(time), countdown(remainingTicks)));
        bar.progress(Math.clamp((float) remainingTicks / NIGHT_START, 0f, 1f));
        bar.color(day ? BossBar.Color.YELLOW : BossBar.Color.PURPLE);
    }

    /** In-game clock for a world time: 0 → {@code 06:00}, 18000 → {@code 00:00}. */
    public static String clock(long time) {
        long ticks = Math.floorMod(time, DAY_LENGTH);
        long hours = (ticks / TICKS_PER_HOUR + CLOCK_OFFSET_HOURS) % 24;
        long minutes = (ticks % TICKS_PER_HOUR) * 60 / TICKS_PER_HOUR;
        return String.format(Locale.ROOT, "%02d:%02d", hours, minutes);
    }

    /** Real time for a number of ticks: {@code 4:12}. */
    static String countdown(long ticks) {
        long seconds = Math.max(0, ticks) / TICKS_PER_SECOND;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    public void removeAll() {
        if (this.cycleTask != null) {
            this.cycleTask.cancel();
            this.cycleTask = null;
        }
        BossBar bar = this.bossBar;
        if (bar != null) {
            Bukkit.getOnlinePlayers().forEach(player -> player.hideBossBar(bar));
            this.bossBar = null;
        }
    }

    public void addPlayer(Player player) {
        BossBar bar = this.bossBar;
        if (bar != null) player.showBossBar(bar);
    }

    public void removePlayer(Player player) {
        BossBar bar = this.bossBar;
        if (bar != null) player.hideBossBar(bar);
    }
}
