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

import de.datenente.cyberente.inventories.LegacyInventories.LegacyFile;
import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Brings database, journal and old JSON files together. Blocking; calls for one player must not run at the same time
 * ({@link PlayerQueue}).
 */
final class InventoryRepository {

    /** Old files count as older than everything else. */
    static final long LEGACY_VERSION = 1;

    /** Conflicts in a row before giving up; the journal file stays then. */
    private static final int MAX_ATTEMPTS = 3;

    private final InventoryStore store;
    private final InventoryJournal journal;
    private final LegacyInventories legacy;
    private final DatabaseMarker marker;
    private final Logger logger;

    InventoryRepository(
            InventoryStore store,
            InventoryJournal journal,
            LegacyInventories legacy,
            DatabaseMarker marker,
            Logger logger) {
        this.store = store;
        this.journal = journal;
        this.legacy = legacy;
        this.marker = marker;
        this.logger = logger;
    }

    // region Saving
    /** Stores a journaled write; if that fails, its file stays and is replayed by the next {@link #load}. */
    void save(InventoryWrite write) {
        try {
            this.journal.deleteOlder(write);
            this.store(write);
        } catch (IOException | RuntimeException ex) {
            this.logFailure(
                    "Items of " + write.player() + " in world group " + write.group()
                            + " wait in the journal, not stored in the database yet",
                    ex);
        }
    }

    private void store(InventoryWrite write) throws IOException {
        this.markDatabaseUsed(write.player());
        InventoryWrite attempt = write;
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            InventoryStore.Result result = this.store.save(attempt);
            switch (result.rule()) {
                case INSERT, UPDATE, ALREADY_STORED -> {
                    this.journal.delete(write);
                    return;
                }
                case OUTDATED -> {
                    this.journal.setAside(write);
                    return;
                }
                case CONFLICT -> {
                    this.journal.keepCopy(write.player(), result.row());
                    attempt = attempt.withBase(result.row().version());
                }
            }
        }
        throw new IllegalStateException("The row changes all the time");
    }

    /** Before the first write, but only once the database answers. */
    private void markDatabaseUsed(UUID player) {
        if (this.marker.isSet()) return;
        this.store.load(player);
        this.marker.set();
    }
    // endregion

    // region Loading
    /** Replays the journal, then loads everything. Never throws: what could not be read is unknown. */
    Snapshot load(UUID player) {
        InventoryJournal.Leftovers leftovers;
        List<LegacyFile> files;
        try {
            leftovers = this.journal.newest(player);
            files = this.legacy.files(player);
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Could not list the inventory files of " + player, ex);
            return Snapshot.nothing();
        }

        Map<String, Slot> slots = new HashMap<>();
        leftovers.writes().forEach((group, write) -> slots.put(group, new Slot.Stored(write.items(), write.version())));
        String lastLeft = LegacyInventories.lastLeft(files).orElse(null);

        List<StoredInventory> rows;
        try {
            this.replay(leftovers.writes().values());
            rows = this.store.load(player);
            if (!rows.isEmpty()) this.marker.set();
        } catch (RuntimeException ex) {
            this.logFailure("Could not load the inventories of " + player, ex);
            leftovers.unreadable().keySet().forEach(group -> slots.put(group, new Slot.Unreadable()));
            // The marker itself may be what failed; then the database did answer
            boolean onlyFiles = !this.marker.isSet() && !(ex instanceof UncheckedIOException);
            if (onlyFiles) this.addLegacy(slots, files);
            return new Snapshot(slots, onlyFiles, lastLeft);
        }

        for (StoredInventory row : rows) {
            slots.merge(row.group(), new Slot.Stored(row.items(), row.version()), PlayerSlots::newer);
        }
        leftovers.unreadable().forEach((group, version) -> {
            boolean newerRow = slots.get(group) instanceof Slot.Stored stored && stored.version() > version;
            if (!newerRow) slots.put(group, new Slot.Unreadable());
        });
        this.importLegacy(player, slots, files);
        return new Snapshot(slots, true, lastLeft);
    }

    private void replay(Iterable<InventoryWrite> writes) {
        for (InventoryWrite write : writes) {
            try {
                this.journal.deleteOlder(write);
                this.store(write);
            } catch (DatabaseUnavailableException ex) {
                throw ex;
            } catch (IOException | RuntimeException ex) {
                // The file stays and is newer than the row, so the player still gets the right items
                this.logFailure(
                        "Could not replay the items of " + write.player() + " in world group " + write.group(), ex);
            }
        }
    }

    private void addLegacy(Map<String, Slot> slots, List<LegacyFile> files) {
        for (LegacyFile file : files) {
            if (!file.imported() && !slots.containsKey(file.group())) this.readLegacy(slots, file);
        }
    }

    private void importLegacy(UUID player, Map<String, Slot> slots, List<LegacyFile> files) {
        for (LegacyFile file : files) {
            if (file.imported()) continue;
            if (!slots.containsKey(file.group())) this.readLegacy(slots, file);
            if (!(slots.get(file.group()) instanceof Slot.Stored stored)) continue;
            try {
                if (stored.version() == LEGACY_VERSION) {
                    this.markDatabaseUsed(player);
                    this.store.save(new InventoryWrite(player, file.group(), stored.items(), 0, LEGACY_VERSION));
                }
                LegacyInventories.setImported(file);
            } catch (IOException | RuntimeException ex) {
                this.logFailure("Could not import " + file.path() + ", trying again on the next join", ex);
            }
        }
    }

    private void readLegacy(Map<String, Slot> slots, LegacyFile file) {
        try {
            LegacyInventories.read(file)
                    .ifPresent(items -> slots.put(file.group(), new Slot.Stored(items, LEGACY_VERSION)));
        } catch (IOException ex) {
            this.logger.log(Level.SEVERE, "Unreadable inventory file " + file.path() + ", please repair it", ex);
            slots.put(file.group(), new Slot.Unreadable());
        }
    }
    // endregion

    /** An unreachable database needs no stack trace, everything else does. */
    private void logFailure(String message, Exception ex) {
        if (ex instanceof DatabaseUnavailableException) {
            this.logger.warning(message + ": " + ex.getMessage());
        } else {
            this.logger.log(Level.SEVERE, message, ex);
        }
    }
}
