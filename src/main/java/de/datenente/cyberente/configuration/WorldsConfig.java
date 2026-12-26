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

import de.datenente.cyberente.configuration.mappings.WorldsObject;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import de.datenente.cyberente.utils.worlds.WorldType;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.Getter;
import org.bukkit.World;
import org.jspecify.annotations.Nullable;

/**
 * {@code plugins/CyberEnte/worlds.json}: the worlds created with {@code /worlds} and the world groups. Up to 3.9.0 the
 * file was called {@code storage.json}; it is renamed once on start ({@link #renameOldFile}).
 */
@Getter
public class WorldsConfig extends JsonDocument<WorldsObject> {

    public static final String FILE_NAME = "worlds.json";

    /** Name of the file up to 3.9.0. */
    static final String OLD_FILE_NAME = "storage.json";

    /** World group whose worlds count as space worlds, besides moon and mars worlds. */
    static final String SPACE_GROUP = "space";

    private final WorldTypes worldTypes;

    public WorldsConfig(Logger pluginLogger, Path dataDirectory, WorldTypes worldTypes) {
        super(pluginLogger, renameOldFile(pluginLogger, dataDirectory), WorldsObject.class, FILE_NAME);
        this.worldTypes = worldTypes;
    }

    /**
     * Renames {@code storage.json} to {@code worlds.json} if only the old file exists. Runs before the file is read
     * (inside the constructor call), so it returns the data directory unchanged.
     */
    static Path renameOldFile(Logger logger, Path dataDirectory) {
        Path oldFile = dataDirectory.resolve(OLD_FILE_NAME);
        Path newFile = dataDirectory.resolve(FILE_NAME);
        if (!Files.isRegularFile(oldFile) || Files.exists(newFile)) return dataDirectory;
        try {
            Files.move(oldFile, newFile);
            logger.info("Renamed " + OLD_FILE_NAME + " to " + FILE_NAME);
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not rename " + OLD_FILE_NAME + " to " + FILE_NAME, ex);
        }
        return dataDirectory;
    }

    @Override
    public void loadContent() {
        // Default values are set in the WorldsObject class. Save once: keys that moved to config.json
        // (PluginConfig, read before this file) disappear from existing files.
        if (this.getStorage() != null) this.save();
    }

    /** A space world: of a space type (moon, mars) or in the world group {@code space}. */
    public boolean isSpaceWorld(String world) {
        WorldsObject.Worlds definition = this.getWorld(world);
        String type = definition == null ? null : definition.getGenerator();
        if (this.worldTypes.find(type).map(WorldType::space).orElse(false)) return true;
        return SPACE_GROUP.equals(this.getWorldGroupKey(world));
    }

    /**
     * Worlds. Registering a known world again keeps its other settings.
     *
     * @param generator id of the {@link WorldType}, null = vanilla terrain
     */
    public void setWorld(String world, World.Environment environment, @Nullable String generator) {
        WorldsObject.Worlds definition = this.getStorage()
                .getWorlds()
                .computeIfAbsent(world, name -> new WorldsObject.Worlds(generator, environment));
        definition.setGenerator(generator);
        definition.setEnvironment(environment);
        this.save();
    }

    /** Whether crafting gives other items in this world. */
    public boolean hasRandomRecipes(String world) {
        WorldsObject.Worlds definition = this.getWorld(world);
        return definition != null && definition.isRandomRecipes();
    }

    /**
     * Switches random recipes on or off; false if the world is not registered.
     *
     * @param seed seed of the swapped recipes, null = the seed of the world
     */
    public boolean setRandomRecipes(String world, boolean enabled, @Nullable Long seed) {
        WorldsObject.Worlds definition = this.getWorld(world);
        if (definition == null) return false;
        definition.setRandomRecipes(enabled);
        definition.setRecipeSeed(seed);
        this.save();
        return true;
    }

    public void removeWorld(String world) {
        HashMap<String, WorldsObject.Worlds> worldsMap = this.getStorage().getWorlds();

        worldsMap.remove(world);
        this.save();
    }

    public WorldsObject.Worlds getWorld(String world) {
        HashMap<String, WorldsObject.Worlds> worldsMap = this.getStorage().getWorlds();

        return worldsMap.getOrDefault(world, null);
    }

    public HashMap<String, WorldsObject.Worlds> getWorlds() {
        return this.getStorage().getWorlds();
    }

    /**
     * World Groups
     */
    public void addWorldGroup(String groupName) {
        this.getStorage().getWorldGroups().put(groupName, new ArrayList<>());
        this.save();
    }

    public void addWorldGroup(String groupName, String world) {
        List<String> worlds = this.getStorage().getWorldGroups().getOrDefault(groupName, new ArrayList<>());
        worlds.add(world);
        this.getStorage().getWorldGroups().put(groupName, worlds);
        this.save();
    }

    public void removeWorldGroup(String groupName) {
        HashMap<String, List<String>> worldGroups = this.getStorage().getWorldGroups();
        worldGroups.remove(groupName);
        this.save();
    }

    public void removeWorldGroup(String groupName, String world) {
        List<String> worlds = this.getStorage().getWorldGroups().getOrDefault(groupName, new ArrayList<>());
        worlds.remove(world);
        this.getStorage().getWorldGroups().put(groupName, worlds);
        this.save();
    }

    public List<String> getWorldGroup(String groupName) {
        return this.getStorage().getWorldGroups().getOrDefault(groupName, null);
    }

    public boolean hasWorldGroup(String groupName) {
        HashMap<String, List<String>> worldGroups = this.getStorage().getWorldGroups();
        return worldGroups.containsKey(groupName);
    }

    public String getWorldGroupKey(String world) {
        for (String group : this.getStorage().getWorldGroups().keySet()) {
            if (this.getStorage().getWorldGroups().get(group).contains(world)) {
                return group;
            }
        }
        return null;
    }

    public HashMap<String, List<String>> getWorldGroups() {
        return this.getStorage().getWorldGroups();
    }
}
