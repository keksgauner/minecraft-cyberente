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
package de.datenente.cyberente.updater.pack;

import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.utils.Message;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Sends the active Java pack on join ({@code resourcePack.java = "join"}). The pack always has the same ID, so a
 * new version replaces the old one on the client; a new SHA-1 makes the client download it again. Bedrock
 * players are skipped, Geyser gives them the Bedrock pack.
 */
public final class ResourcePackSender {

    /** Fixed ID of the CyberEnte pack on the client. */
    public static final UUID PACK_ID = UUID.fromString("2a3df259-986b-42fb-b687-09800e8c5777");

    final ResourcePackSettings settings;
    final ActivePackStore store;
    final BedrockPlayers bedrockPlayers;
    /** {@code resourcePack.java.prompt} from {@code updater.json}, parsed once. */
    final Component prompt;

    public ResourcePackSender(ResourcePackSettings settings, ActivePackStore store, BedrockPlayers bedrockPlayers) {
        this.settings = settings;
        this.store = store;
        this.bedrockPlayers = bedrockPlayers;
        this.prompt = Message.text(String.join("\n", settings.java().prompt()));
    }

    /** Logs a warning if {@code server.properties} sends a pack as well (players would get two). */
    public void warnAboutServerPack(String serverPack, Logger logger) {
        if (this.settings.sendsJava() && !serverPack.isBlank()) {
            logger.warning("resource-pack is set in server.properties and updater.json sends the CyberEnte pack on "
                    + "join: players get two packs. Clear resource-pack or set resourcePack.java.enabled to false.");
        }
    }

    /** In the player's thread (join event). */
    public void send(Player player) {
        if (!this.settings.sendsJava() || this.bedrockPlayers.isBedrock(player)) return;
        Optional<ActivePack> pack = this.store.activePack();
        if (pack.isEmpty()) return;
        ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(
                PACK_ID, pack.get().url(), pack.get().sha1());
        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                .packs(info)
                .required(this.settings.java().required())
                .prompt(this.prompt)
                .replace(false)
                .build());
    }
}
