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

import de.datenente.cyberente.CyberEnte;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.hibernate.mappings.SQLPlayer;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class PlayTime {
    public static void startPlayTimeTask() {
        CyberEnte.getInstance()
                .getTaskScheduler()
                .runAsyncTimer(
                        handle -> {
                            try {
                                PlayerDatabase playerDatabase =
                                        Databases.getInstance().getPlayerDatabase();
                                // Snapshot first, the database work below runs off the game threads
                                List<UUID> uuids = Bukkit.getOnlinePlayers().stream()
                                        .map(Player::getUniqueId)
                                        .toList();
                                for (UUID uuid : uuids) {
                                    SQLPlayer sqlPlayer = playerDatabase.getPlayer(uuid);
                                    if (sqlPlayer != null) {
                                        sqlPlayer.setPlaytime(sqlPlayer.getPlaytime() + 1);
                                        playerDatabase.savePlayer(sqlPlayer);
                                    }
                                }
                            } catch (Throwable t) {
                                CyberEnte.getInstance()
                                        .getLogger()
                                        .log(Level.WARNING, "Error in PlayTime task: " + t.getMessage(), t);
                            }
                        },
                        Duration.ZERO,
                        Duration.ofMinutes(1));
    }
}
