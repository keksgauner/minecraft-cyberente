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
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;

/** BossBar with the time until night (or day) in the main world. */
public class DayNight {

    /** Ticks of a Minecraft day; the night starts half way (time 12000). */
    static final long DAY_LENGTH = 24_000L;

    static final long NIGHT_START = DAY_LENGTH / 2;
    static final long TICKS_PER_SECOND = 20L;
    /** The bar is updated once a second. */
    static final long UPDATE_TICKS = TICKS_PER_SECOND;

    volatile BossBar bossBar;
    TaskHandle cycleTask;

    final TaskScheduler scheduler;

    public DayNight(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    public void startDayNightCycleTask() {
        if (bossBar != null) return;

        bossBar = Bukkit.createBossBar("Tagesverlauf", BarColor.BLUE, BarStyle.SOLID);
        bossBar.setVisible(true);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        this.cycleTask = this.scheduler.runGlobalTimer(this::update, 1L, UPDATE_TICKS);
    }

    void update(TaskHandle handle) {
        BossBar bossBar = this.bossBar;
        if (bossBar == null) {
            handle.cancel();
            return;
        }
        World world = Bukkit.getWorlds().getFirst(); // main world
        long time = world.getTime(); // 0 .. DAY_LENGTH - 1
        bossBar.setProgress((double) time / DAY_LENGTH);

        boolean day = time < NIGHT_START;
        long remainingSeconds = ((day ? NIGHT_START : DAY_LENGTH) - time) / TICKS_PER_SECOND;
        bossBar.setTitle((day ? "Tag" : "Nacht") + ": noch " + remainingSeconds / 60 + " Minuten "
                + remainingSeconds % 60 + " Sekunden");
        bossBar.setColor(day ? BarColor.YELLOW : BarColor.PURPLE);
    }

    public void removeAll() {
        if (cycleTask != null) {
            cycleTask.cancel();
            cycleTask = null;
        }
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }
    }

    public void addPlayer(Player player) {
        if (bossBar != null) bossBar.addPlayer(player);
    }

    public void removePlayer(Player player) {
        if (bossBar != null) bossBar.removePlayer(player);
    }
}
