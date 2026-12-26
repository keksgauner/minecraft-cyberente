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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.inventories.GroupSwitch.Outcome;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Crashes, a missing database, foreign writes and the import of the old files. */
class InventoryRecoveryTest {

    @TempDir
    Path folder;

    FakeServer server;
    FakePlayer player;

    @BeforeEach
    void setUp() {
        this.server = new FakeServer(this.folder);
        this.player = this.server.player;
        this.player.carry("earth");
    }

    /** The inventories were in the database before, so a silent database means "unknown". */
    void useDatabase() {
        new DatabaseMarker(this.folder).set();
    }

    // region Crashes
    @Test
    void crashBeforeTheDatabaseWriteIsReplayed() throws IOException {
        this.server.joinLoaded("default");
        this.server.enter("space");
        this.server.crash();

        this.server.joinLoaded("space");
        assertEquals("earth", this.server.row("default"));
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        assertEquals("earth", this.player.items.contents());
    }

    @Test
    void crashAfterTheCommitIsNoConflict() throws IOException {
        this.server.joinLoaded("default");
        this.server.store.crashAfterCommit = true;
        this.server.enter("space");
        this.server.runJobs();
        assertEquals("earth", this.server.row("default"));
        assertEquals(1, this.server.files(InventoryJournal.FOLDER).size());

        this.server.store.crashAfterCommit = false;
        this.server.crash();
        this.server.joinLoaded("space");
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));
        assertEquals(List.of(), this.server.files(InventoryJournal.CONFLICT_FOLDER));
    }

    /** The player file is older than the switch: the player is back on earth with the earth items. */
    @Test
    void crashWithAnOldPlayerFileLosesNothing() {
        this.server.store.put(FakeServer.PLAYER, "space", "moonstone", 5);
        this.server.joinLoaded("default");
        this.player.saveFile();
        String oldGroup = this.player.fileGroup;
        GroupItems oldItems = this.player.fileItems;
        this.server.enter("space");
        this.player.fileGroup = oldGroup;
        this.player.fileItems = oldItems;
        this.server.crash();

        assertEquals(Outcome.UNCHANGED, this.server.joinLoaded("default"));
        assertEquals("earth", this.player.items.contents());
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
        assertEquals("moonstone", this.player.items.contents());
    }

    @Test
    void rejoinWaitsForTheWritesOfTheLastSession() {
        this.server.joinLoaded("default");
        this.server.enter("space");
        // Quit and join before any job ran
        this.server.join("default", false);
        this.server.runJobs();
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        assertEquals("earth", this.player.items.contents());
    }

    /** Leaving a group while its old items are still loading must not bring those back. */
    @Test
    void itemsLeftWhileLoadingAreNewerThanTheLoadedOnes() {
        this.server.store.put(FakeServer.PLAYER, "default", "old earth", 5);
        PlayerSlots slots = new PlayerSlots();
        slots.left(new InventoryWrite(FakeServer.PLAYER, "default", new GroupItems("earth", 0, 0f), 0, 1000));
        slots.merge(this.server.repository.load(FakeServer.PLAYER));
        assertEquals(new Slot.Stored(new GroupItems("earth", 0, 0f), 1000), slots.find("default"));
    }

    @Test
    void brokenJournalFileBlocksItsGroupOnly() throws IOException {
        this.server.store.put(FakeServer.PLAYER, "space", "old moonstone", 5);
        Path file = this.folder.resolve(InventoryJournal.FOLDER).resolve(FakeServer.PLAYER + ".900.space.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{");

        this.server.joinLoaded("default");
        assertEquals(Outcome.UNREADABLE, this.server.enter("space"));
        assertEquals(Outcome.SWITCHED, this.server.enter("mars"));
        assertTrue(Files.exists(file));
        assertEquals("old moonstone", this.server.row("space"));
    }
    // endregion

    // region Database down
    @Test
    void unknownGroupWaitsForTheDatabase() {
        this.useDatabase();
        this.server.store.put(FakeServer.PLAYER, "space", "moonstone", 5);
        this.server.store.down = true;
        this.server.joinLoaded("default");

        assertEquals(Outcome.WAITING, this.server.enter("space"));
        assertTrue(this.server.session.isLocked());
        assertEquals("earth", this.player.items.contents());
        assertEquals("inventories.waiting", this.server.session.news());

        this.server.store.down = false;
        this.server.now += PlayerSession.RETRY_MILLIS;
        this.server.enter("space");
        this.server.runJobs();
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
        assertEquals("moonstone", this.player.items.contents());
        assertEquals("inventories.ready", this.server.session.news());
        assertFalse(this.server.session.isLocked());
    }

    @Test
    void goingBackEndsTheWaiting() {
        this.useDatabase();
        this.server.store.down = true;
        this.server.joinLoaded("default");
        this.server.enter("space");
        assertEquals(Outcome.UNCHANGED, this.server.enter("default"));
        assertFalse(this.server.session.isLocked());
    }

    @Test
    void loadedPlayerSwitchesWithoutTheDatabase() throws IOException {
        this.useDatabase();
        this.server.joinLoaded("default");
        this.server.store.down = true;
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
        this.server.runJobs();
        this.player.carry("moonstone");
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        this.server.runJobs();
        assertEquals("earth", this.player.items.contents());

        // Restart, still down: the journal knows the moon items
        this.server.joinLoaded("default");
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
        assertEquals("moonstone", this.player.items.contents());
        this.server.runJobs();

        this.server.store.down = false;
        this.server.joinLoaded("space");
        assertEquals("earth", this.server.row("default"));
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));
    }

    /** As before the database: the files are all there is. */
    @Test
    void serverWithoutDatabaseKeepsSwitching() throws IOException {
        this.server.store.down = true;
        this.server.legacyFile("space", FakeServer.json("moonstone"), 1000);
        this.server.joinLoaded("default");
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
        assertEquals("moonstone", this.player.items.contents());
        this.server.runJobs();
        this.player.carry("moonstone 2");

        this.server.joinLoaded("space");
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        assertEquals("earth", this.player.items.contents());
        this.server.runJobs();
        this.server.enter("space");
        this.server.runJobs();
        assertEquals("moonstone 2", this.player.items.contents());
        // One file per group, no pile
        assertEquals(2, this.server.files(InventoryJournal.FOLDER).size());
        assertFalse(new DatabaseMarker(this.folder).isSet());
    }

    @Test
    void failedSaveStaysInTheJournalAndWins() throws IOException {
        this.server.store.put(FakeServer.PLAYER, "default", "old earth", 5);
        this.server.joinLoaded("default");
        this.server.store.savingFails = true;
        this.server.enter("space");
        this.server.runJobs();
        assertEquals(1, this.server.files(InventoryJournal.FOLDER).size());

        this.server.joinLoaded("space");
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        assertEquals("earth", this.player.items.contents());
    }
    // endregion

    // region Conflicts
    @Test
    void foreignRowIsKeptBeforeItIsReplaced() throws IOException {
        this.server.joinLoaded("default");
        this.server.store.put(FakeServer.PLAYER, "default", "foreign", this.server.now);
        this.server.now += 100;
        this.server.enter("space");
        this.server.runJobs();
        assertEquals("earth", this.server.row("default"));
        List<String> kept = this.server.files(InventoryJournal.CONFLICT_FOLDER);
        assertEquals(1, kept.size());
        assertTrue(Files.readString(
                        this.folder.resolve(InventoryJournal.CONFLICT_FOLDER).resolve(kept.getFirst()))
                .contains("foreign"));
    }

    @Test
    void foreignRowStaysIfItCannotBeKept() throws IOException {
        this.server.joinLoaded("default");
        this.server.store.put(FakeServer.PLAYER, "default", "foreign", this.server.now);
        this.server.now += 100;
        Files.writeString(this.folder.resolve(InventoryJournal.CONFLICT_FOLDER), "");
        this.server.enter("space");
        this.server.runJobs();
        assertEquals("foreign", this.server.row("default"));
        assertEquals(1, this.server.files(InventoryJournal.FOLDER).size());
    }

    @Test
    void outdatedJournalDoesNotReplaceNewerItems() throws IOException {
        this.server.store.put(FakeServer.PLAYER, "space", "new moonstone", 2000);
        this.server.journal.write(
                new InventoryWrite(FakeServer.PLAYER, "space", new GroupItems("old moonstone", 0, 0f), 100, 1500));
        this.server.joinLoaded("default");
        this.server.enter("space");
        assertEquals("new moonstone", this.player.items.contents());
        assertEquals(1, this.server.files(InventoryJournal.CONFLICT_FOLDER).size());
    }
    // endregion

    // region Import and first join
    @Test
    void oldFilesAreImportedOnce() throws IOException {
        this.server.legacyFile("my_space_group", FakeServer.json("moonstone"), 1000);
        this.server.joinLoaded("default");
        assertEquals("moonstone", this.server.row("my_space_group"));
        assertEquals(
                List.of(DatabaseMarker.FILE_NAME, "my_space_group_" + FakeServer.PLAYER + ".json.imported"),
                this.server.files(""));
        this.server.enter("my_space_group");
        assertEquals(new GroupItems("moonstone", 7, 0.25f), this.player.items);
    }

    @Test
    void rowWinsOverTheOldFile() throws IOException {
        this.server.store.put(FakeServer.PLAYER, "space", "new", 5);
        this.server.legacyFile("space", FakeServer.json("old"), 1000);
        this.server.joinLoaded("default");
        assertEquals("new", this.server.row("space"));
        this.server.enter("space");
        assertEquals("new", this.player.items.contents());
        assertTrue(this.server.files("").contains("space_" + FakeServer.PLAYER + ".json.imported"));
    }

    @Test
    void failedImportKeepsTheFileAndIsRepeated() throws IOException {
        this.server.legacyFile("space", FakeServer.json("moonstone"), 1000);
        this.server.store.savingFails = true;
        this.server.joinLoaded("default");
        assertTrue(this.server.files("").contains("space_" + FakeServer.PLAYER + ".json"));

        this.server.store.savingFails = false;
        this.server.joinLoaded("default");
        assertEquals("moonstone", this.server.row("space"));
    }

    @Test
    void brokenOldFileIsNotOverwritten() throws IOException {
        this.server.legacyFile("space", "{\"base64\": \"moo", 1000);
        this.server.joinLoaded("default");
        assertEquals(Outcome.UNREADABLE, this.server.enter("space"));
        assertEquals("earth", this.player.items.contents());
        assertTrue(this.server.files("").contains("space_" + FakeServer.PLAYER + ".json"));
        assertEquals("inventories.unreadable", this.server.session.news());
    }

    /** The marked group counts, not the world: it is gone, or belongs to another group now. */
    @Test
    void itemsOfAMissingWorldGoToTheirGroup() {
        this.server.store.put(FakeServer.PLAYER, "default", "earth", 5);
        this.player.group = "space";
        this.player.carry("moonstone");
        this.server.join("default", true);
        assertTrue(this.server.session.isLocked());
        this.server.runJobs();
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        this.server.runJobs();
        assertEquals("earth", this.player.items.contents());
        assertEquals("moonstone", this.server.row("space"));
    }

    @Test
    void unmarkedItemsOfAMissingWorldAreSetAside() throws IOException {
        this.server.legacyFile("space", FakeServer.json("old moonstone"), 1000);
        this.server.legacyFile("default", FakeServer.json("earth"), 2000);
        this.player.carry("moonstone");
        assertEquals(Outcome.WAITING, this.server.join("default", true));
        this.server.runJobs();
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        this.server.runJobs();
        assertEquals("earth", this.player.items.contents());
        assertEquals("moonstone", this.server.row(FirstGroup.UNKNOWN_GROUP));
        assertEquals("old moonstone", this.server.row("space"));
    }

    @Test
    void newPlayerGetsTheGroupOfTheWorldAtOnce() {
        assertEquals(Outcome.UNCHANGED, this.server.join("default", false));
        assertEquals("default", this.player.group);
        assertFalse(this.server.session.isLocked());
    }
    // endregion
}
