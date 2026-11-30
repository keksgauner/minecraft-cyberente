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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * Detects Bedrock players (joining through Geyser).
 *
 * <p>All available signals count, any one of them is enough:
 *
 * <ul>
 *   <li>the client brand {@code Geyser} (works without any API on this server, e.g. when Geyser
 *       runs on the proxy),
 *   <li>the Floodgate API, the Geyser API (via reflection, so the plugin needs no build dependency
 *       on them; see the Canvas world unloader for the same pattern),
 *   <li>a Floodgate style UUID (most significant bits 0, Bedrock players without a linked Java
 *       account).
 * </ul>
 *
 * <p>Linked accounts and Geyser with {@code auth-type: online} have normal Java UUIDs, so the UUID
 * alone is not enough. The APIs are resolved lazily on first use (Floodgate and Geyser load after
 * this plugin, {@code load: STARTUP}); if none is found, the lookup is retried after a while.
 */
public final class BedrockPlayers {

    static final String FLOODGATE_API = "org.geysermc.floodgate.api.FloodgateApi";
    static final String GEYSER_API = "org.geysermc.geyser.api.GeyserApi";
    static final String GEYSER_BRAND = "Geyser";
    /** Without any API found, look again after this time (an API may still be loading). */
    static final long RETRY_NANOS = TimeUnit.MINUTES.toNanos(1);

    final Logger logger;
    volatile @Nullable List<Predicate<UUID>> apis;
    volatile long resolvedAt;

    public BedrockPlayers(Logger logger) {
        this.logger = logger;
    }

    public boolean isBedrock(Player player) {
        String brand = player.getClientBrandName();
        if (brand != null && brand.toLowerCase(Locale.ROOT).contains(GEYSER_BRAND.toLowerCase(Locale.ROOT))) {
            return true;
        }
        return this.isBedrock(player.getUniqueId());
    }

    public boolean isBedrock(UUID uuid) {
        if (floodgateUuid(uuid)) return true;
        for (Predicate<UUID> api : apis()) {
            try {
                if (api.test(uuid)) return true;
            } catch (RuntimeException ex) {
                this.logger.log(Level.FINE, "Bedrock check failed for " + uuid, ex);
            }
        }
        return false;
    }

    /** A short text for logs and /info: how the player was detected. */
    public String describe(Player player) {
        return "brand=" + player.getClientBrandName() + ", uuid=" + player.getUniqueId() + ", apis=" + apis().size()
                + ", bedrock=" + isBedrock(player);
    }

    List<Predicate<UUID>> apis() {
        List<Predicate<UUID>> current = this.apis;
        if (current != null && (!current.isEmpty() || System.nanoTime() - this.resolvedAt < RETRY_NANOS)) {
            return current;
        }
        current = resolve();
        this.resolvedAt = System.nanoTime();
        this.apis = current;
        return current;
    }

    List<Predicate<UUID>> resolve() {
        List<Predicate<UUID>> found = new ArrayList<>(2);
        Predicate<UUID> floodgate = api(FLOODGATE_API, "getInstance", "isFloodgatePlayer");
        if (floodgate != null) found.add(floodgate);
        Predicate<UUID> geyser = api(GEYSER_API, "api", "isBedrockPlayer");
        if (geyser != null) found.add(geyser);
        this.logger.info("Bedrock players are detected via client brand, UUID"
                + (floodgate != null ? ", Floodgate API" : "")
                + (geyser != null ? ", Geyser API" : "")
                + (found.isEmpty() ? " (no Floodgate or Geyser API on this server)" : "")
                + ".");
        return List.copyOf(found);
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
        } catch (ClassNotFoundException ex) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            this.logger.log(Level.WARNING, "Could not use " + className + ": " + ex, ex);
            return null;
        }
    }

    /** Floodgate gives Bedrock players without a linked Java account a UUID starting with zeros. */
    static boolean floodgateUuid(UUID uuid) {
        return uuid.getMostSignificantBits() == 0L;
    }
}
