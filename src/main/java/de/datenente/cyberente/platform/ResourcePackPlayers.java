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
package de.datenente.cyberente.platform;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/**
 * Knows which players have the CyberEnte resource pack, for its own sounds (car horns). Bedrock players always count
 * (Geyser sends them the Bedrock pack). Java players count once a pack the server sent has loaded (updater on join
 * or {@code resource-pack} in {@code server.properties}); a pack installed by hand cannot be seen, those players get
 * the note block version. Events come from different region threads (Folia), hence the concurrent set.
 */
public final class ResourcePackPlayers implements Listener {

    final BedrockPlayers bedrockPlayers;
    final Set<UUID> loaded = ConcurrentHashMap.newKeySet();

    public ResourcePackPlayers(BedrockPlayers bedrockPlayers) {
        this.bedrockPlayers = bedrockPlayers;
    }

    public boolean hasPack(Player player) {
        return this.loaded.contains(player.getUniqueId()) || this.bedrockPlayers.isBedrock(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent statusEvent) {
        UUID uuid = statusEvent.getPlayer().getUniqueId();
        switch (statusEvent.getStatus()) {
            case SUCCESSFULLY_LOADED -> this.loaded.add(uuid);
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> this.loaded.remove(uuid);
            default -> {
                // ACCEPTED, DOWNLOADED: still loading
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent quitEvent) {
        this.loaded.remove(quitEvent.getPlayer().getUniqueId());
    }
}
