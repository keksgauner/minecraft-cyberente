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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.configuration.mappings.PlayerInventoryObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileConfigTest {

    static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @TempDir
    Path folder;

    final Plugin plugin = mock(Plugin.class);

    @BeforeEach
    void setUp() {
        when(this.plugin.getLogger()).thenReturn(Logger.getLogger(FileConfigTest.class.getName()));
        when(this.plugin.getDataFolder()).thenReturn(this.folder.toFile());
    }

    @Test
    void savedInventoryComesBack() throws IOException {
        assertTrue(FileConfig.setWorldInventory(this.plugin, PLAYER, "space", "old", 1, 0f));
        assertTrue(FileConfig.setWorldInventory(this.plugin, PLAYER, "space", "items", 7, 0.5f));

        PlayerInventoryObject stored = FileConfig.getWorldInventory(this.plugin, PLAYER, "space");
        assertEquals("items", stored.getBase64());
        assertEquals(7, stored.getLevel());
        assertEquals(0.5f, stored.getXp());
        try (Stream<Path> files = Files.list(this.folder.resolve("inventory"))) {
            assertEquals(
                    List.of("space_" + PLAYER + ".json"),
                    files.map(file -> file.getFileName().toString()).toList());
        }
    }

    /** The caller must know, so it does not take the items away. */
    @Test
    void failedSaveIsReported() throws IOException {
        // A folder with content cannot be replaced by the file
        Files.createDirectories(this.folder
                .resolve("inventory")
                .resolve("space_" + PLAYER + ".json")
                .resolve("blocked"));

        assertFalse(FileConfig.setWorldInventory(this.plugin, PLAYER, "space", "items", 7, 0.5f));
    }

    @Test
    void aBrokenFileIsKeptAsCopy() throws IOException {
        Path inventories = Files.createDirectories(this.folder.resolve("inventory"));
        Files.writeString(inventories.resolve("space_" + PLAYER + ".json"), "{broken");

        FileConfig.getWorldInventory(this.plugin, PLAYER, "space");

        try (Stream<Path> files = Files.list(inventories)) {
            assertEquals(
                    1,
                    files.filter(file -> file.getFileName().toString().contains(".json.broken-"))
                            .count());
        }
    }
}
