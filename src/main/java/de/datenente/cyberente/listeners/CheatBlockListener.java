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

import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.event.world.WorldGameRuleChangeEvent;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public class CheatBlockListener implements Listener {

    final Messages messages;

    public CheatBlockListener(Messages messages) {
        this.messages = messages;
    }

    @EventHandler
    public void onGameModeChange(PlayerGameModeChangeEvent gameModeChangeEvent) {
        if (gameModeChangeEvent.getNewGameMode() == GameMode.SURVIVAL) {
            return;
        }
        gameModeChangeEvent.setCancelled(true);
        Player player = gameModeChangeEvent.getPlayer();
        this.messages.broadcast(
                "cheatblock.gamemode",
                player.getName(), gameModeChangeEvent.getNewGameMode().name());
        player.setGameMode(GameMode.SURVIVAL);
    }

    @EventHandler
    public void onGameRuleChange(WorldGameRuleChangeEvent gameRuleChangeEvent) {
        gameRuleChangeEvent.setCancelled(true);
        this.messages.broadcast("cheatblock.gamerule");
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent teleportEvent) {
        if (teleportEvent.getCause() == PlayerTeleportEvent.TeleportCause.COMMAND) {
            teleportEvent.setCancelled(true);
            this.messages.broadcast(
                    "cheatblock.teleport",
                    teleportEvent.getPlayer().getName());
        }
    }
}
