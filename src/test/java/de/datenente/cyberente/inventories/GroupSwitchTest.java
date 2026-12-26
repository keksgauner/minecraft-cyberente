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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.inventories.GroupSwitch.Outcome;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every step of a switch can fail; the items must survive each time. */
class GroupSwitchTest {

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

    void assertStillCarriesEarth() {
        assertEquals("earth", this.player.items.contents());
        assertEquals("default", this.player.group);
    }

    @Test
    void switchesThereAndBack() throws IOException {
        this.server.joinLoaded("default");
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
        assertEquals(new GroupItems(FakePlayer.EMPTY, 0, 0f), this.player.items);
        // On the disk before anything reached the database
        assertEquals(1, this.server.files(InventoryJournal.FOLDER).size());
        assertNull(this.server.row("default"));

        this.server.runJobs();
        assertEquals("earth", this.server.row("default"));
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));

        this.player.carry("moonstone");
        assertEquals(Outcome.SWITCHED, this.server.enter("default"));
        assertEquals(new GroupItems("earth", 3, 0.5f), this.player.items);
        this.server.runJobs();
        assertEquals("moonstone", this.server.row("space"));
        assertEquals(List.of(), this.server.files(InventoryJournal.CONFLICT_FOLDER));
    }

    @Test
    void sameGroupChangesNothing() {
        this.server.joinLoaded("default");
        assertEquals(Outcome.UNCHANGED, this.server.enter("default"));
        assertStillCarriesEarth();
        assertTrue(this.server.jobs.isEmpty());
    }

    @Test
    void undecodableTargetChangesNothing() throws IOException {
        this.server.store.put(FakeServer.PLAYER, "space", FakePlayer.BROKEN, 5);
        this.server.joinLoaded("default");

        assertEquals(Outcome.UNREADABLE, this.server.enter("space"));
        assertStillCarriesEarth();
        this.server.runJobs();
        assertEquals(FakePlayer.BROKEN, this.server.row("space"));
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));
        assertEquals(Outcome.UNCHANGED, this.server.enter("default"));
    }

    @Test
    void unserializableItemsStay() {
        this.server.joinLoaded("default");
        this.player.readFails = true;
        assertEquals(Outcome.FAILED, this.server.enter("space"));
        assertStillCarriesEarth();
    }

    @Test
    void fullDiskKeepsTheItems() throws IOException {
        this.server.joinLoaded("default");
        // A file where the folder should be
        Files.writeString(this.folder.resolve(InventoryJournal.FOLDER), "");
        assertEquals(Outcome.FAILED, this.server.enter("space"));
        assertStillCarriesEarth();

        Files.delete(this.folder.resolve(InventoryJournal.FOLDER));
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
    }

    @Test
    void failedReplaceKeepsTheItems() {
        this.server.joinLoaded("default");
        this.player.replaceFails = true;
        assertEquals(Outcome.FAILED, this.server.enter("space"));
        assertStillCarriesEarth();
        this.server.runJobs();

        // The copy in the database is no conflict later
        this.player.replaceFails = false;
        this.player.carry("more earth");
        assertEquals(Outcome.SWITCHED, this.server.enter("space"));
        this.server.runJobs();
        assertEquals("more earth", this.server.row("default"));
    }

    /** Fast there and back while the database is slow: the newest items win in memory and in the table. */
    @Test
    void quickSwitchesDoNotLoseItems() throws IOException {
        this.server.joinLoaded("default");
        this.server.enter("space");
        this.server.enter("default");
        this.player.carry("earth 2");
        this.server.enter("space");
        this.server.runJobs();
        assertEquals("earth 2", this.server.row("default"));
        this.server.enter("default");
        assertEquals("earth 2", this.player.items.contents());
        this.server.runJobs();
        assertEquals(List.of(), this.server.files(InventoryJournal.FOLDER));
        assertEquals(List.of(), this.server.files(InventoryJournal.CONFLICT_FOLDER));
    }

    @Test
    void clockGoingBackKeepsVersionsRising() {
        this.server.joinLoaded("default");
        this.server.enter("space");
        this.server.enter("default");
        this.player.carry("earth 2");
        this.server.now = 5;
        this.server.enter("space");
        this.server.runJobs();
        assertEquals("earth 2", this.server.row("default"));
    }
}
