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
package de.datenente.cyberente.moon.meteor;

import de.datenente.cyberente.moon.MoonRules;
import de.datenente.cyberente.moon.laser.LaserPos;
import de.datenente.cyberente.moon.laser.MoonLasers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Now and then a meteoroid falls near a player on the moon. It never comes down near buildings, unless a laser protects
 * them: that one shoots it down.
 */
public final class Meteoroids {

    static final long PERIOD_TICKS = 60 * 20L;

    /** One of this many minutes brings a meteoroid to a player: about every ten minutes. */
    static final int CHANCE = 10;

    static final double MIN_DISTANCE = 16;
    static final double MAX_DISTANCE = 48;

    private final TaskScheduler scheduler;
    private final MoonLasers lasers;

    public Meteoroids(TaskScheduler scheduler, MoonLasers lasers) {
        this.scheduler = scheduler;
        this.lasers = lasers;
    }

    public void start() {
        this.scheduler.runGlobalTimer(
                task -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        this.scheduler.runOn(player, () -> tryNear(player), null);
                    }
                },
                PERIOD_TICKS,
                PERIOD_TICKS);
    }

    private void tryNear(Player player) {
        if (!MoonRules.isMoon(player.getWorld())) return;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(CHANCE) != 0) return;
        double angle = random.nextDouble(2 * Math.PI);
        double distance = random.nextDouble(MIN_DISTANCE, MAX_DISTANCE);
        Location place = player.getLocation().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
        this.scheduler.runAt(place, () -> approach(place));
    }

    /** On the region of the impact. */
    private void approach(Location place) {
        ImpactSite site = new ImpactSite(place.getWorld(), place.getBlockX(), place.getBlockZ());
        if (!site.isLoaded()) return;
        boolean natural = site.isNatural();
        Optional<LaserPos> laser = this.lasers.near(place);
        if (laser.isEmpty()) {
            if (natural) launch(site, null);
            return;
        }
        this.lasers.whenChecked(
                laser.get(),
                ready -> this.scheduler.runAt(place, () -> {
                    if (!site.isLoaded() || !ready && !natural) return;
                    launch(site, ready ? laser.get() : null);
                }));
    }

    private void launch(ImpactSite site, @Nullable LaserPos laser) {
        FallPath path = FallPath.random(ThreadLocalRandom.current());
        new MeteoroidFall(site, path, this.scheduler, this.lasers, laser).start();
    }
}
