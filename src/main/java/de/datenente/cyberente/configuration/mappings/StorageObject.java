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
package de.datenente.cyberente.configuration.mappings;

import de.datenente.cyberente.utils.worlds.CustomGenerator;
import java.util.HashMap;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

@Getter
@Setter
public class StorageObject {
    HashMap<String, Worlds> worlds = new HashMap<>(); // World Name
    HashMap<String, List<String>> worldGroups = new HashMap<>();
    // Random reward (rabbit, lightning, particles, loot structure) after a planted chicken has grown.
    // Missing in older storage.json files -> Gson keeps this default.
    boolean chickenRewardEnabled = true;
    // Blocks game mode changes (except survival), game rule changes and command teleports for
    // everyone. Off by default: it breaks the creative mode in moon/mars worlds and /gm.
    boolean cheatBlockEnabled = false;
    // Funny death messages below the vanilla one (or instead, see death-messages.json)
    boolean deathMessagesEnabled = true;
    // Flags: technical limits (no limit per player). Changes need a restart.
    int flagMaxPerChunk = 8;
    int flagMaxDisplays = 128;
    int flagUpdatePeriod = 4;
    // /cyberente restart: "stop" (default; the host panel restarts the server), "auto" (restart script
    // from spigot.yml if it exists, else stop) or "restart".
    // The updater has its own file (updater.json); an old "updater" key here is ignored and removed.
    RestartOptions restart = new RestartOptions();

    @Getter
    @Setter
    @AllArgsConstructor
    public static class LocationObject {
        String world;
        double x;
        double y;
        double z;
        float yaw;
        float pitch;

        public LocationObject(Location location) {
            this.world = location.getWorld().getName();
            this.x = location.getX();
            this.y = location.getY();
            this.z = location.getZ();
            this.yaw = location.getYaw();
            this.pitch = location.getPitch();
        }

        public Location getLocation() {
            World realWorld = Bukkit.getWorld(world);
            return new Location(realWorld, x, y, z, yaw, pitch);
        }
    }

    /** {@code "restart"} in storage.json; Gson keeps the default for a missing key. */
    @Getter
    @Setter
    public static class RestartOptions {
        // stop | auto | restart
        String mode = "stop";
    }

    @Getter
    @Setter
    @AllArgsConstructor
    public static class Worlds {
        CustomGenerator generator;
        World.Environment environment;
    }
}
