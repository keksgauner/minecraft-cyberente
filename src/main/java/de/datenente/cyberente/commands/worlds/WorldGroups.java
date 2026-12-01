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
package de.datenente.cyberente.commands.worlds;

import de.datenente.cyberente.configuration.StorageConfig;
import de.datenente.cyberente.messages.Messages;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;

/**
 * {@code /worlds list|groups|group}: listing worlds and managing world groups (worlds of a group
 * share one inventory, see {@code WorldChangeListener}).
 */
final class WorldGroups {

    final StorageConfig storageConfig;

    final Messages messages;

    WorldGroups(StorageConfig storageConfig, Messages messages) {
        this.storageConfig = storageConfig;
        this.messages = messages;
    }

    void listWorlds(CommandSender sender) {
        String worlds = Bukkit.getWorlds().stream().map(World::getName).collect(Collectors.joining(", "));
        this.messages.send(sender, "worlds.list", worlds);
    }

    void listGroups(CommandSender sender) {
        Map<String, List<String>> groups = this.storageConfig.getWorldGroups();
        if (groups.isEmpty()) {
            this.messages.send(sender, "worlds.groups-none");
            return;
        }
        this.messages.send(sender, "worlds.groups-header");
        groups.forEach((group, worlds) -> {
            String list = String.join(", ", worlds);
            this.messages.send(sender, "worlds.groups-entry", group, list);
        });
    }

    /** {@code /worlds groups add <gruppe>} */
    void addGroup(CommandSender sender, String group) {
        if (this.storageConfig.hasWorldGroup(group)) {
            this.messages.send(sender, "worlds.group-exists", group);
            return;
        }
        this.storageConfig.addWorldGroup(group);
        this.messages.send(sender, "worlds.group-created", group);
    }

    /** {@code /worlds groups remove <gruppe>} */
    void removeGroup(CommandSender sender, String group) {
        if (!this.storageConfig.hasWorldGroup(group)) {
            this.messages.send(sender, "worlds.group-missing", group);
            return;
        }
        this.storageConfig.removeWorldGroup(group);
        this.messages.send(sender, "worlds.group-deleted", group);
    }

    /** {@code /worlds group <gruppe> add <welt>}: creates the group if it does not exist yet. */
    void addWorld(CommandSender sender, String group, String world) {
        String current = this.storageConfig.getWorldGroupKey(world);
        if (current != null) {
            this.messages.send(sender, "worlds.group-already", world, current);
            return;
        }
        this.storageConfig.addWorldGroup(group, world);
        this.messages.send(sender, "worlds.group-added", world, group);
    }

    /** {@code /worlds group <gruppe> remove <welt>} */
    void removeWorld(CommandSender sender, String group, String world) {
        List<String> worlds = this.storageConfig.getWorldGroup(group);
        if (worlds == null) {
            this.messages.send(sender, "worlds.group-missing", group);
            return;
        }
        if (!worlds.contains(world)) {
            this.messages.send(sender, "worlds.group-not-member", world, group);
            return;
        }
        this.storageConfig.removeWorldGroup(group, world);
        this.messages.send(sender, "worlds.group-removed", world, group);
    }
}
