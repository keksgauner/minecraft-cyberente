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
package de.datenente.cyberente.listeners;

import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.special.AFKDetector;
import de.datenente.cyberente.special.DayNight;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Per player state on join and quit: database entry, home name cache, AFK team, DayNight bar. */
public class PlayerSessionListener implements Listener {

    final Databases databases;
    final AFKDetector afkDetector;
    final DayNight dayNight;

    public PlayerSessionListener(Databases databases, AFKDetector afkDetector, DayNight dayNight) {
        this.databases = databases;
        this.afkDetector = afkDetector;
        this.dayNight = dayNight;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent joinEvent) {
        Player player = joinEvent.getPlayer();

        // Async, failures are logged by the repository; nothing to tell the player
        this.databases.getPlayerDatabase().createOrUpdate(player.getUniqueId(), player.getName());
        this.databases.getHomeDatabase().refreshHomeNames(player.getUniqueId());

        this.afkDetector.updateTeam();
        this.dayNight.addPlayer(player);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent quitEvent) {
        Player player = quitEvent.getPlayer();

        // Async, failures are logged by the repository
        this.databases.getPlayerDatabase().updateLastLeave(player.getUniqueId());
        this.databases.getHomeDatabase().evictHomeNames(player.getUniqueId());

        this.afkDetector.cleanUp(player);
        this.dayNight.removePlayer(player);
    }
}
