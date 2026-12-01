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
import de.datenente.cyberente.utils.Message;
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

    WorldGroups(StorageConfig storageConfig) {
        this.storageConfig = storageConfig;
    }

    void listWorlds(CommandSender sender) {
        String worlds = Bukkit.getWorlds().stream().map(World::getName).collect(Collectors.joining(", "));
        Message.send(sender, "<gold>Welten:</gold> <gray>{0}</gray>", worlds);
    }

    void listGroups(CommandSender sender) {
        Map<String, List<String>> groups = this.storageConfig.getWorldGroups();
        if (groups.isEmpty()) {
            Message.send(sender, "<gray>Es gibt keine Welten-Gruppen.</gray>");
            return;
        }
        Message.send(sender, "<gold>Welten-Gruppen:</gold>");
        groups.forEach((group, worlds) -> {
            String list = String.join(", ", worlds);
            Message.send(sender, "<gray>\u00B7 {0}: {1}</gray>", group, list);
        });
    }

    /** {@code /worlds groups add <gruppe>} */
    void addGroup(CommandSender sender, String group) {
        if (this.storageConfig.hasWorldGroup(group)) {
            Message.send(sender, "<red>Die Welten-Gruppe {0} gibt es schon.</red>", group);
            return;
        }
        this.storageConfig.addWorldGroup(group);
        Message.send(sender, "<green>Welten-Gruppe {0} angelegt.</green>", group);
    }

    /** {@code /worlds groups remove <gruppe>} */
    void removeGroup(CommandSender sender, String group) {
        if (!this.storageConfig.hasWorldGroup(group)) {
            Message.send(sender, "<red>Die Welten-Gruppe {0} gibt es nicht.</red>", group);
            return;
        }
        this.storageConfig.removeWorldGroup(group);
        Message.send(sender, "<green>Welten-Gruppe {0} gelöscht.</green>", group);
    }

    /** {@code /worlds group <gruppe> add <welt>}: creates the group if it does not exist yet. */
    void addWorld(CommandSender sender, String group, String world) {
        String current = this.storageConfig.getWorldGroupKey(world);
        if (current != null) {
            Message.send(sender, "<red>Die Welt {0} ist schon in der Gruppe {1}.</red>", world, current);
            return;
        }
        this.storageConfig.addWorldGroup(group, world);
        Message.send(sender, "<green>Welt {0} zur Gruppe {1} hinzugefügt.</green>", world, group);
    }

    /** {@code /worlds group <gruppe> remove <welt>} */
    void removeWorld(CommandSender sender, String group, String world) {
        List<String> worlds = this.storageConfig.getWorldGroup(group);
        if (worlds == null) {
            Message.send(sender, "<red>Die Welten-Gruppe {0} gibt es nicht.</red>", group);
            return;
        }
        if (!worlds.contains(world)) {
            Message.send(sender, "<red>Die Welt {0} ist nicht in der Gruppe {1}.</red>", world, group);
            return;
        }
        this.storageConfig.removeWorldGroup(group, world);
        Message.send(sender, "<green>Welt {0} aus der Gruppe {1} entfernt.</green>", world, group);
    }
}
