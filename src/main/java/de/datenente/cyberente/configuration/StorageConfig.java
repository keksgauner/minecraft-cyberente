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

import de.datenente.cyberente.configuration.mappings.StorageObject;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import de.datenente.cyberente.utils.worlds.CustomGenerator;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Logger;
import lombok.Getter;
import org.bukkit.World;

@Getter
public class StorageConfig extends JsonDocument<StorageObject> {

    public StorageConfig(Logger pluginLogger, Path dataDirectory) {
        super(pluginLogger, dataDirectory, StorageObject.class, "storage.json");
    }

    @Override
    public void loadContent() {
        // Default values are set in the StorageObject class. Save once so keys added in newer
        // versions (e.g. chickenRewardEnabled) are written into existing files.
        if (this.getStorage() != null) this.save();
    }

    /**
     * Chicken plant reward
     */
    public boolean isChickenRewardEnabled() {
        return this.getStorage().isChickenRewardEnabled();
    }

    /**
     * Cheat block (game modes, game rules, command teleports); off by default
     */
    public boolean isCheatBlockEnabled() {
        return this.getStorage().isCheatBlockEnabled();
    }

    /**
     * Death messages
     */
    public boolean isDeathMessagesEnabled() {
        return this.getStorage().isDeathMessagesEnabled();
    }

    /** A moon or mars world (by its generator or the world group {@code space}). */
    public boolean isSpaceWorld(String world) {
        StorageObject.Worlds definition = this.getWorld(world);
        if (definition != null
                && (definition.getGenerator() == CustomGenerator.MOON
                        || definition.getGenerator() == CustomGenerator.MARS)) {
            return true;
        }
        return "space".equals(this.getWorldGroupKey(world));
    }

    /**
     * Flags: technical limits, clamped to sane values
     */
    public int getFlagMaxPerChunk() {
        return Math.max(1, this.getStorage().getFlagMaxPerChunk());
    }

    public int getFlagMaxDisplays() {
        return Math.clamp(this.getStorage().getFlagMaxDisplays(), 1, 1024);
    }

    public int getFlagUpdatePeriod() {
        return Math.clamp(this.getStorage().getFlagUpdatePeriod(), 1, 20);
    }

    /**
     * Worlds
     */
    public void setWorld(String world, World.Environment environment, CustomGenerator generator) {
        HashMap<String, StorageObject.Worlds> worldsMap = this.getStorage().getWorlds();

        worldsMap.put(world, new StorageObject.Worlds(generator, environment));
        this.save();
    }

    public void removeWorld(String world) {
        HashMap<String, StorageObject.Worlds> worldsMap = this.getStorage().getWorlds();

        worldsMap.remove(world);
        this.save();
    }

    public StorageObject.Worlds getWorld(String world) {
        HashMap<String, StorageObject.Worlds> worldsMap = this.getStorage().getWorlds();

        return worldsMap.getOrDefault(world, null);
    }

    public HashMap<String, StorageObject.Worlds> getWorlds() {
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
