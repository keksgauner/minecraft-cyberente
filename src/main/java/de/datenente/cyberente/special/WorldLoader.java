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

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.utils.worlds.CustomWorldCreator;
import de.datenente.cyberente.utils.worlds.WorldType;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.util.logging.Logger;

public class WorldLoader {

    final Logger logger;
    final ServerPlatform platform;
    final WorldsConfig worldsConfig;
    private final WorldTypes worldTypes;

    public WorldLoader(Logger logger, ServerPlatform platform, WorldsConfig worldsConfig, WorldTypes worldTypes) {
        this.logger = logger;
        this.platform = platform;
        this.worldsConfig = worldsConfig;
        this.worldTypes = worldTypes;
    }

    public void load() {
        if (!this.platform.supportsWorldManagement()) {
            this.logger.warning("Skipping custom world loading: " + this.platform.getName()
                    + " does not support creating worlds at runtime.");
            return;
        }
        this.worldsConfig.getWorlds().forEach((worldName, worldData) -> {
            WorldType type = this.worldTypes.find(worldData.getGenerator()).orElse(null);
            if (type == null) {
                // Without its generator new chunks would get vanilla terrain, for good
                this.logger.severe("World " + worldName + " is not loaded: its generator " + worldData.getGenerator()
                        + " is unknown. Is the plugin that brings it installed?");
                return;
            }
            this.logger.info("Loading world " + worldName + "!");
            CustomWorldCreator.createWorld(worldName, worldData.getEnvironment(), type.generator());
        });
    }
}
