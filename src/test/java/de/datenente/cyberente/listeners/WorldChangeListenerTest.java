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
package de.datenente.cyberente.listeners;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldChangeListenerTest {

    static final Logger LOGGER = Logger.getLogger(WorldChangeListenerTest.class.getName());
    static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @TempDir
    Path folder;

    final World earth = world("world");
    final World moon = world("moon");
    final World mars = world("mars");
    final PlayerInventory inventory = mock(PlayerInventory.class);
    final Player player = mock(Player.class);
    /** The mark on the player. */
    final AtomicReference<String> keptGroup = new AtomicReference<>();

    WorldChangeListener listener;

    static World world(String name) {
        World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        return world;
    }

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getLogger()).thenReturn(LOGGER);
        when(plugin.getName()).thenReturn("CyberEnte");
        when(plugin.namespace()).thenReturn("cyberente");
        when(plugin.getDataFolder()).thenReturn(this.folder.toFile());

        PersistentDataContainer data = mock(PersistentDataContainer.class);
        when(data.get(any(), eq(PersistentDataType.STRING))).thenAnswer(call -> this.keptGroup.get());
        doAnswer(call -> {
                    this.keptGroup.set(call.getArgument(2));
                    return null;
                })
                .when(data)
                .set(any(), eq(PersistentDataType.STRING), any());
        doAnswer(call -> {
                    this.keptGroup.set(null);
                    return null;
                })
                .when(data)
                .remove(any());
        when(this.player.getUniqueId()).thenReturn(PLAYER);
        when(this.player.getName()).thenReturn("Ente");
        when(this.player.getInventory()).thenReturn(this.inventory);
        when(this.player.getPersistentDataContainer()).thenReturn(data);

        WorldsConfig worlds = new WorldsConfig(LOGGER, this.folder, WorldTypes.bundled());
        worlds.addWorldGroup("moon", "moon");
        worlds.addWorldGroup("mars", "mars");
        // MoonRules needs a server and is not used for inventories
        this.listener = new WorldChangeListener(plugin, worlds, null, Messages.bundled(LOGGER), contents -> "items");
    }

    void travel(World from, World to) {
        when(this.player.getWorld()).thenReturn(to);
        this.listener.onPerWorldInventory(new PlayerChangedWorldEvent(this.player, from));
    }

    Path file(String group) {
        return this.folder.resolve("inventory").resolve(group + "_" + PLAYER + ".json");
    }

    /** A folder with content cannot be replaced by the file, so saving fails. */
    void blockSaving(String group) throws IOException {
        Files.createDirectories(file(group).resolve("blocked"));
    }

    void allowSaving(String group) throws IOException {
        Files.delete(file(group).resolve("blocked"));
        Files.delete(file(group));
    }

    @Test
    void savedItemsAreTakenAway() {
        travel(this.earth, this.moon);

        verify(this.inventory).clear();
        assertTrue(Files.isRegularFile(file("default")));
    }

    @Test
    void itemsStayWhenTheyCannotBeSaved() throws IOException {
        blockSaving("default");

        travel(this.earth, this.moon);

        verify(this.inventory, never()).clear();
        assertEquals("default", this.keptGroup.get());
    }

    /** Coming home with the own items: loading the old file would bring back items the player put away since. */
    @Test
    void keptItemsAreNotSwappedAtHome() throws IOException {
        blockSaving("default");
        travel(this.earth, this.moon);
        allowSaving("default");

        travel(this.moon, this.earth);

        verify(this.inventory, never()).clear();
        verify(this.inventory, never()).setContents(any());
        assertEquals(null, this.keptGroup.get());
        assertTrue(Files.notExists(file("moon")), "The items of the earth must not become those of the moon");
    }

    @Test
    void keptItemsAreSavedForTheirOwnGroupLater() throws IOException {
        blockSaving("default");
        travel(this.earth, this.moon);
        allowSaving("default");

        travel(this.moon, this.mars);

        verify(this.inventory, times(1)).clear();
        assertEquals(null, this.keptGroup.get());
        assertTrue(Files.isRegularFile(file("default")));
        assertTrue(Files.notExists(file("moon")));
    }
}
