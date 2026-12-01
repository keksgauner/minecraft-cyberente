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
package de.datenente.cyberente.commands.stats;

import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.hibernate.mappings.SQLPlayer;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.special.AFKDetector;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.TimeFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

/** {@code /seen [spieler]}: online since when, or when last online. */
public class SeenCommand extends PlayerStatsCommand {

    final AFKDetector afkDetector;

    public SeenCommand(PlayerDatabase database, TaskScheduler scheduler, AFKDetector afkDetector) {
        super(
                "seen",
                "Zeigt, wann ein Spieler zuletzt online war",
                "/seen [spieler]",
                List.of("zuletzt"),
                "cyberente.seen",
                database,
                scheduler);
        this.afkDetector = afkDetector;
    }

    @Override
    void show(CommandSender sender, SQLPlayer player) {
        Instant now = Instant.now();
        UUID uuid = UUID.fromString(player.getUuid());
        Instant lastJoin = player.getLastJoin();
        Instant lastLeave = player.getLastLeave();

        if (Bukkit.getPlayer(uuid) != null) {
            String since = lastJoin == null ? "?" : TimeFormat.duration(Duration.between(lastJoin, now));
            Message.send(
                    sender,
                    "<green>{0}</green> <gray>ist gerade online (seit {1}){2}</gray>",
                    player.getName(),
                    since,
                    this.afkDetector.status(uuid) ? " \u2013 AFK" : "");
            return;
        }
        if (lastJoin == null && lastLeave == null) {
            Message.send(sender, "<gray>Für {0} ist kein Zeitpunkt gespeichert.</gray>", player.getName());
            return;
        }
        // Crash: the quit was not saved, the last known time is the join
        boolean unknown = lastLeave == null || (lastJoin != null && lastLeave.isBefore(lastJoin));
        Instant last = unknown ? lastJoin : lastLeave;
        Message.send(
                sender,
                "<yellow>{0}</yellow> <gray>war zuletzt {1} online{2}</gray>",
                player.getName(),
                TimeFormat.agoWithDate(last, now),
                unknown ? " (genauer Zeitpunkt unbekannt)" : "");
    }
}
