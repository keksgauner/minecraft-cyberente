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
package de.datenente.cyberente.inventories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.inventories.LegacyInventories.LegacyFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Journal and old JSON files. */
class InventoryFilesTest {

    static final GroupItems ITEMS = new GroupItems("aXRlbXM=", 7, 0.25f);

    @TempDir
    Path folder;

    FakeServer server;

    @BeforeEach
    void setUp() {
        this.server = new FakeServer(this.folder);
    }

    static InventoryWrite write(String group, long version) {
        return new InventoryWrite(FakeServer.PLAYER, group, ITEMS, version - 1, version);
    }

    @Test
    void journalKeepsEverythingWithAnyGroupName() throws IOException {
        for (String group : List.of("default", "my_space_group", "a.b", "Größe & mehr/..", "?unknown", "*")) {
            InventoryWrite write = write(group, 5);
            this.server.journal.write(write);
            assertEquals(
                    Map.of(group, write),
                    this.server.journal.newest(FakeServer.PLAYER).writes());
            this.server.journal.delete(write);
        }
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));
    }

    @Test
    void newestWritePerGroupCounts() throws IOException {
        this.server.journal.write(write("space", 9));
        this.server.journal.write(write("space", 10));
        this.server.journal.write(write("default", 3));

        Map<String, InventoryWrite> writes =
                this.server.journal.newest(FakeServer.PLAYER).writes();
        assertEquals(Map.of("space", write("space", 10), "default", write("default", 3)), writes);

        this.server.journal.deleteOlder(write("space", 10));
        assertEquals(2, this.server.files(InventoryJournal.FOLDER).size());
    }

    @Test
    void brokenJournalFileIsReportedAndKept() throws IOException {
        this.server.journal.write(write("space", 9));
        Path file = this.folder
                .resolve(InventoryJournal.FOLDER)
                .resolve(this.server.files(InventoryJournal.FOLDER).getFirst());
        Files.writeString(file, "{\"base64\": \"aX");

        InventoryJournal.Leftovers leftovers = this.server.journal.newest(FakeServer.PLAYER);
        assertTrue(leftovers.writes().isEmpty());
        assertEquals(Set.of("space"), leftovers.unreadable().keySet());

        this.server.journal.deleteOlder(write("space", 10));
        assertEquals(1, this.server.files(InventoryJournal.CONFLICT_FOLDER).size());
    }

    @Test
    void oldFilesOfThePlayerAreFound() throws IOException {
        this.server.legacyFile("default", FakeServer.json("a"), 1000);
        this.server.legacyFile("my_space_group", FakeServer.json("b"), 2000);
        Files.writeString(this.folder.resolve("default_00000000-0000-0000-0000-000000000002.json"), "{}");
        Files.writeString(this.folder.resolve("default_" + FakeServer.PLAYER + ".json.broken-1"), "x");

        List<LegacyFile> files = new LegacyInventories(this.folder).files(FakeServer.PLAYER);
        assertEquals(
                Set.of("default", "my_space_group"),
                Set.copyOf(files.stream().map(LegacyFile::group).toList()));
        assertEquals(Optional.of("my_space_group"), LegacyInventories.lastLeft(files));
    }

    @Test
    void oldFileIsNeverReadAsEmptyByMistake() throws IOException {
        this.server.legacyFile("space", "{\"base64\": \"items\"}", 1000);
        assertEquals(Optional.of(new GroupItems("items", 0, 0f)), LegacyInventories.read(this.only()));

        // Created before the first save, never held items
        this.server.legacyFile("space", "{}", 1000);
        assertEquals(Optional.empty(), LegacyInventories.read(this.only()));

        for (String broken : List.of("", "{\"base64\": \"ite", "null", "[]", "{\"level\": 3}", "{\"base64\": null}")) {
            this.server.legacyFile("space", broken, 1000);
            LegacyFile file = this.only();
            assertThrows(IOException.class, () -> LegacyInventories.read(file), broken);
        }
    }

    @Test
    void importedFileNeverReplacesAnother() throws IOException {
        for (int i = 0; i < 3; i++) {
            this.server.legacyFile("space", FakeServer.json("items" + i), 1000);
            LegacyInventories.setImported(new LegacyInventories(this.folder)
                    .files(FakeServer.PLAYER).stream()
                            .filter(file -> !file.imported())
                            .findFirst()
                            .orElseThrow());
        }
        assertEquals(3, this.server.files("").size());
    }

    LegacyFile only() throws IOException {
        return new LegacyInventories(this.folder).files(FakeServer.PLAYER).getFirst();
    }
}
