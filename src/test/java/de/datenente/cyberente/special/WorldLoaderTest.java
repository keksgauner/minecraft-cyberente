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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.utils.worlds.CustomWorldCreator;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class WorldLoaderTest {

    static final Logger LOGGER = Logger.getLogger(WorldLoaderTest.class.getName());

    /** Loading it with the vanilla terrain would spoil it for good. */
    @Test
    void aWorldWithoutItsGeneratorIsNotLoaded(@TempDir Path folder) {
        WorldTypes types = WorldTypes.bundled();
        WorldsConfig worlds = new WorldsConfig(LOGGER, folder, types);
        worlds.setWorld("titan", World.Environment.NORMAL, "TITAN");
        worlds.setWorld("flat", World.Environment.NORMAL, "NONE");
        ServerPlatform platform = mock(ServerPlatform.class);
        when(platform.supportsWorldManagement()).thenReturn(true);

        try (MockedStatic<CustomWorldCreator> creator = mockStatic(CustomWorldCreator.class)) {
            new WorldLoader(LOGGER, platform, worlds, types).load();

            creator.verify(() -> CustomWorldCreator.createWorld(eq("titan"), any(), any()), never());
            creator.verify(() -> CustomWorldCreator.createWorld("flat", World.Environment.NORMAL, null));
        }
    }
}
