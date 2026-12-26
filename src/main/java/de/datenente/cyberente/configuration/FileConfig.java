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
package de.datenente.cyberente.configuration;

import de.datenente.cyberente.configuration.mappings.PlayerInventoryObject;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

@Getter
public class FileConfig<T> extends JsonDocument<T> {

    public FileConfig(Logger pluginLogger, Path dataDirectory, Class<T> clazz, String file) {
        super(pluginLogger, dataDirectory, clazz, file);
    }

    @Override
    public void loadContent() {
        // Nothing to do here, the default values are already set in the MySQLObject class
    }

    /**
     * Saves items: writes next to the file and swaps it in, so a crash of the server never leaves half a file.
     *
     * @return false (logged) if it failed; the items must stay where they are then
     */
    boolean saveItems() {
        Path target = getFile().toPath();
        Path written = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.writeString(written, getGson().toJson(getStorage()));
            Files.move(written, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException ex) {
            getPluginLogger().log(Level.SEVERE, "Could not save " + target, ex);
            try {
                Files.deleteIfExists(written);
            } catch (IOException cleanup) {
                getPluginLogger().log(Level.WARNING, "Could not delete " + written, cleanup);
            }
            return false;
        }
    }

    static String serializeLocation(Location location) {
        return location.getWorld().getName() + "_" + location.getBlockX()
                + "_" + location.getBlockY()
                + "_" + location.getBlockZ();
    }

    /**
     * Death Skull
     */
    static String deathSkullName(Location location) {
        return "deathskulls/" + serializeLocation(location) + ".json";
    }

    /**
     * Opens (and creates, if missing) the death skull file. Use {@link #hasDeathSkull} or
     * {@link #getDeathSkull} for read-only checks, they never create files.
     */
    public static FileConfig<PlayerInventoryObject> getDeathSkullFile(Plugin plugin, Location location) {
        Logger logger = plugin.getLogger();
        Path dataDirectory = plugin.getDataFolder().toPath();
        return new FileConfig<>(logger, dataDirectory, PlayerInventoryObject.class, deathSkullName(location));
    }

    /** @return false if it could not be saved */
    public static boolean setDeathSkull(
            Plugin plugin, Location location, String base64Inventory, Integer level, Float xp) {
        FileConfig<PlayerInventoryObject> deathSkull = getDeathSkullFile(plugin, location);
        deathSkull.getStorage().setBase64(base64Inventory);
        deathSkull.getStorage().setLevel(level);
        deathSkull.getStorage().setXp(xp);
        return deathSkull.saveItems();
    }

    public static boolean hasDeathSkull(Plugin plugin, Location location) {
        return Files.isRegularFile(resolve(plugin, deathSkullName(location)));
    }

    public static @Nullable PlayerInventoryObject getDeathSkull(Plugin plugin, Location location) {
        if (!hasDeathSkull(plugin, location)) return null;
        return getDeathSkullFile(plugin, location).getStorage();
    }

    public static boolean deleteDeathSkull(Plugin plugin, Location location) {
        return deleteIfExists(plugin, deathSkullName(location));
    }

    /**
     * Player Inventory
     * */
    static String worldInventoryName(UUID uuid, String world) {
        return "inventory/" + world + "_" + uuid + ".json";
    }

    public static FileConfig<PlayerInventoryObject> getWorldInventoryFile(Plugin plugin, UUID uuid, String world) {
        Logger logger = plugin.getLogger();
        Path dataDirectory = plugin.getDataFolder().toPath();
        return new FileConfig<>(logger, dataDirectory, PlayerInventoryObject.class, worldInventoryName(uuid, world));
    }

    /** @return false if it could not be saved */
    public static boolean setWorldInventory(
            Plugin plugin, UUID uuid, String world, String base64Inventory, Integer level, Float xp) {
        FileConfig<PlayerInventoryObject> worldInventory = getWorldInventoryFile(plugin, uuid, world);
        worldInventory.getStorage().setBase64(base64Inventory);
        worldInventory.getStorage().setLevel(level);
        worldInventory.getStorage().setXp(xp);
        return worldInventory.saveItems();
    }

    /** Returns the stored inventory or null if there is none. Never creates a file. */
    public static @Nullable PlayerInventoryObject getWorldInventory(Plugin plugin, UUID uuid, String world) {
        if (!Files.isRegularFile(resolve(plugin, worldInventoryName(uuid, world)))) return null;
        return getWorldInventoryFile(plugin, uuid, world).getStorage();
    }

    /**
     * Helpers (no file creation)
     */
    static Path resolve(Plugin plugin, String name) {
        return plugin.getDataFolder().toPath().resolve(name);
    }

    static boolean deleteIfExists(Plugin plugin, String name) {
        try {
            return Files.deleteIfExists(resolve(plugin, name));
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not delete " + name, ex);
            return false;
        }
    }
}
