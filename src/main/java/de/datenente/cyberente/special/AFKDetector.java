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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

@Getter
public class AFKDetector {
    // Accessed from the global region (check task) and from player regions (events) on Folia
    final Map<UUID, Long> lastMovement = new ConcurrentHashMap<>();
    final Map<UUID, Boolean> status = new ConcurrentHashMap<>();

    static final String TEAM_NAME = "afk";
    /** The AFK check runs once a second. */
    static final long CHECK_INTERVAL_TICKS = 20L;

    final TaskScheduler scheduler;
    final ServerPlatform platform;

    TaskHandle checkTask;

    /** Seconds without moving until a player is AFK (config.json afk.timeoutSeconds). */
    final long afkTimeSeconds;

    final Messages messages;

    public AFKDetector(TaskScheduler scheduler, ServerPlatform platform, Messages messages, long afkTimeSeconds) {
        this.afkTimeSeconds = afkTimeSeconds;
        this.scheduler = scheduler;
        this.platform = platform;
        this.messages = messages;
    }

    /**
     * Cleans up the AFK status of a player. Only removes the player from the shared "afk" team,
     * the team itself stays registered for the other players.
     * @param player The player to clean up.
     */
    public void cleanUp(Player player) {
        UUID uuid = player.getUniqueId();
        this.getLastMovement().remove(uuid);
        this.getStatus().remove(uuid);

        if (!this.platform.supportsScoreboards()) return;
        for (Scoreboard scoreboard : scoreboards(player)) {
            Team team = scoreboard.getTeam(TEAM_NAME);
            if (team != null) team.removePlayer(player);
        }
    }

    /**
     * Updates players last movement time.
     * @param player The player who moved.
     */
    public void detectedMovement(Player player) {
        UUID uuid = player.getUniqueId();
        this.getLastMovement().put(uuid, System.currentTimeMillis());
        status(player, false);
    }

    /**
     * Returns the last movement time of a player.
     * If the player has not moved, it sets the last movement time to now.
     * @param player The player to check.
     * @return The last movement time of the player.
     */
    public long lastMovement(Player player) {
        UUID uuid = player.getUniqueId();
        long last = this.getLastMovement().getOrDefault(uuid, 0L);
        // Set last movement to now if not set
        if (last == 0L) {
            detectedMovement(player);
            return System.currentTimeMillis();
        }
        return last;
    }
    /**
     * Checks if a player is AFK.
     * @param uuid The UUID of the player to check.
     * @return True if the player is AFK, false otherwise.
     */
    public boolean status(UUID uuid) {
        return this.getStatus().getOrDefault(uuid, false);
    }

    /**
     * Sets the AFK status of a player.
     * @param player The player to set the status for.
     * @param status The AFK status to set.
     */
    public void status(Player player, boolean status) {
        UUID uuid = player.getUniqueId();
        // Atomic swap, the status can be changed from several region threads
        boolean oldStatus = Boolean.TRUE.equals(this.getStatus().put(uuid, status));
        if (oldStatus == status) {
            return;
        }

        // AFK Message & Info
        if (status) {
            announce(player, "afk.on");

            updateTeam(player);
            return;
        }
        announce(player, "afk.off");

        updateTeam(player);
    }

    /** The AFK message only to players who can see the player, so it does not give away a vanished one. */
    void announce(Player player, String key) {
        Component message = this.messages.text(key, player.getName());
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(player) || other.canSee(player)) other.sendMessage(message);
        }
    }

    public Team getTeam(Player player) {
        return getTeam(player.getScoreboard());
    }

    Team getTeam(Scoreboard scoreboard) {
        Team team = scoreboard.getTeam(TEAM_NAME);
        if (team == null) {
            team = scoreboard.registerNewTeam(TEAM_NAME);
            team.prefix(this.messages.text("afk.prefix"));
            team.color(NamedTextColor.GRAY);
        }
        return team;
    }

    /**
     * Distinct scoreboards of all online players (usually just the main scoreboard) plus the one of
     * the given player, so every team is touched only once.
     */
    Set<Scoreboard> scoreboards(Player player) {
        Set<Scoreboard> scoreboards = Collections.newSetFromMap(new IdentityHashMap<>());
        scoreboards.add(player.getScoreboard());
        for (Player other : Bukkit.getOnlinePlayers()) {
            scoreboards.add(other.getScoreboard());
        }
        return scoreboards;
    }

    public void updateTeam(Player player) {
        if (!this.platform.supportsScoreboards()) return;
        boolean afk = status(player.getUniqueId());
        for (Scoreboard scoreboard : scoreboards(player)) {
            Team team = getTeam(scoreboard);
            if (afk) {
                team.addPlayer(player);
            } else {
                team.removePlayer(player);
            }
        }
    }

    public void updateTeam() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateTeam(player);
        }
    }

    public void checkStatus(Player player) {
        long now = System.currentTimeMillis();
        long last = lastMovement(player);
        long idleSeconds = TimeUnit.MILLISECONDS.toSeconds(now - last);

        if (idleSeconds >= this.afkTimeSeconds) {
            status(player, true);
        }
    }

    public void startAFKCheckTask() {
        this.checkTask = this.scheduler.runGlobalTimer(
                handle -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        // Player state must be read on the player's owning region
                        this.scheduler.runOn(player, () -> checkStatus(player), null);
                    }
                },
                1L,
                CHECK_INTERVAL_TICKS);
    }

    public void removeAll() {
        if (this.checkTask != null) {
            this.checkTask.cancel();
            this.checkTask = null;
        }
        Set<Scoreboard> scoreboards = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Player player : Bukkit.getOnlinePlayers()) {
            cleanUp(player);
            scoreboards.add(player.getScoreboard());
        }
        // Plugin shutdown: the team (persisted with the scoreboard) is not needed anymore
        if (this.platform.supportsScoreboards()) {
            for (Scoreboard scoreboard : scoreboards) {
                Team team = scoreboard.getTeam(TEAM_NAME);
                if (team != null) team.unregister();
            }
        }
        this.getLastMovement().clear();
        this.getStatus().clear();
    }
}
