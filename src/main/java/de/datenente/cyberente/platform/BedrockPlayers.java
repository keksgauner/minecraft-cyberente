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

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Detects Bedrock players (joining through Geyser).
 *
 * <p>Uses the Floodgate API, otherwise the Geyser API, both via reflection so the plugin needs no
 * build dependency on them (see the Canvas world unloader for the same pattern). Without either
 * API, players with a Floodgate style UUID (most significant bits 0, used for Bedrock players
 * without a linked Java account) count as Bedrock players.
 *
 * <p>Resolved lazily on first use: Floodgate and Geyser load after this plugin ({@code load:
 * STARTUP}).
 */
public final class BedrockPlayers {

    static final String FLOODGATE_API = "org.geysermc.floodgate.api.FloodgateApi";
    static final String GEYSER_API = "org.geysermc.geyser.api.GeyserApi";

    final Logger logger;
    volatile @Nullable Predicate<UUID> check;

    public BedrockPlayers(Logger logger) {
        this.logger = logger;
    }

    public boolean isBedrock(Player player) {
        return this.isBedrock(player.getUniqueId());
    }

    public boolean isBedrock(UUID uuid) {
        Predicate<UUID> predicate = this.check;
        if (predicate == null) {
            predicate = resolve();
            this.check = predicate;
        }
        try {
            return predicate.test(uuid);
        } catch (RuntimeException ex) {
            this.logger.log(Level.FINE, "Bedrock check failed for " + uuid, ex);
            return floodgateUuid(uuid);
        }
    }

    Predicate<UUID> resolve() {
        Predicate<UUID> floodgate = api(FLOODGATE_API, "getInstance", "isFloodgatePlayer");
        if (floodgate != null) {
            this.logger.info("Bedrock players are detected via Floodgate.");
            return floodgate;
        }
        Predicate<UUID> geyser = api(GEYSER_API, "api", "isBedrockPlayer");
        if (geyser != null) {
            this.logger.info("Bedrock players are detected via Geyser.");
            return geyser;
        }
        this.logger.info("Neither Floodgate nor Geyser found, Bedrock players are detected by their UUID.");
        return BedrockPlayers::floodgateUuid;
    }

    /** {@code Api.instanceMethod().checkMethod(UUID)}, or null if the API is not available. */
    @Nullable Predicate<UUID> api(String className, String instanceMethod, String checkMethod) {
        try {
            Class<?> apiClass = Class.forName(className, true, BedrockPlayers.class.getClassLoader());
            Object api = apiClass.getMethod(instanceMethod).invoke(null);
            if (api == null) return null;
            Method check = apiClass.getMethod(checkMethod, UUID.class);
            return uuid -> {
                try {
                    return Boolean.TRUE.equals(check.invoke(api, uuid));
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException(ex);
                }
            };
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            return null;
        }
    }

    /** Floodgate gives Bedrock players without a linked Java account a UUID starting with zeros. */
    static boolean floodgateUuid(UUID uuid) {
        return uuid.getMostSignificantBits() == 0L;
    }
}
