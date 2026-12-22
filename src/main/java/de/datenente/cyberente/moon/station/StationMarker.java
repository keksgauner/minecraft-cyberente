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
package de.datenente.cyberente.moon.station;

import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Remembers the station of a world in the world's PersistentDataContainer, so it is built only once and an
 * interrupted build goes on at the same place. On the global region.
 */
final class StationMarker {

    private static final int FIELDS = 5;

    private final NamespacedKey key;

    StationMarker(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "moon_station");
    }

    /** The station of a world: its site, floor height and whether it is finished. */
    record Entry(StationSite site, int floor, boolean done) {

        Entry finished() {
            return new Entry(this.site, this.floor, true);
        }
    }

    Optional<Entry> read(World world) {
        int[] data = world.getPersistentDataContainer().get(this.key, PersistentDataType.INTEGER_ARRAY);
        if (data == null || data.length != FIELDS) return Optional.empty();
        return Optional.of(new Entry(new StationSite(data[0], data[2], data[3] != 0), data[1], data[4] != 0));
    }

    void write(World world, Entry entry) {
        StationSite site = entry.site();
        int[] data = {site.x(), entry.floor(), site.z(), site.atSpawn() ? 1 : 0, entry.done() ? 1 : 0};
        world.getPersistentDataContainer().set(this.key, PersistentDataType.INTEGER_ARRAY, data);
    }
}
