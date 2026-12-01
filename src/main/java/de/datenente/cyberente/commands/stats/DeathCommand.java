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
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.CommandSender;

/** {@code /death [spieler|top]}: how often a player died. */
public class DeathCommand extends PlayerStatsCommand {

    public DeathCommand(PlayerDatabase database, TaskScheduler scheduler, Messages messages) {
        super(
                "death",
                messages.raw("command.death.description"),
                messages.raw("command.death.usage"),
                List.of("tode", "deaths"),
                "cyberente.death",
                database,
                scheduler,
                messages);
    }

    @Override
    void show(CommandSender sender, SQLPlayer player) {
        long deaths = player.getDeaths();
        if (deaths == 0) {
            this.messages.send(sender, "death.never", player.getName());
            return;
        }
        this.messages.send(
                sender,
                "death.show",
                player.getName(),
                deaths);
    }

    @Override
    boolean hasTop() {
        return true;
    }

    @Override
    CompletableFuture<List<SQLPlayer>> loadTop() {
        return this.database.topByDeaths(TOP_LIMIT);
    }

    @Override
    void showTop(CommandSender sender, List<SQLPlayer> players) {
        this.messages.send(sender, "death.top-header");
        for (int i = 0; i < players.size(); i++) {
            SQLPlayer player = players.get(i);
            this.messages.send(
                    sender,
                    "stats.top-entry",
                    i + 1,
                    player.getName(),
                    player.getDeaths());
        }
    }
}
