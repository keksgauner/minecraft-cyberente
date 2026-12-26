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

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Items that left a player but may not be in the database yet, one file per write in {@code inventory/journal/}. A file
 * goes away once its write is committed or a newer one of the same group exists. Items nobody will load again (see
 * {@link WriteRule}) are kept in {@code inventory/conflicts/} for the admin.
 */
final class InventoryJournal {

    static final String FOLDER = "journal";
    static final String CONFLICT_FOLDER = "conflicts";
    private static final String SUFFIX = ".json";
    private static final String BASE = "base";

    /** Player, version and group are in the name, so they are known even if the content is broken. */
    private record JournalFile(Path path, UUID player, String group, long version) {}

    /**
     * What a crash or a silent database left behind.
     *
     * @param writes by group
     * @param unreadable groups whose newest file is broken, with its version
     */
    record Leftovers(Map<String, InventoryWrite> writes, Map<String, Long> unreadable) {}

    private final Path folder;
    private final Path conflicts;
    private final Logger logger;

    InventoryJournal(Path inventoryFolder, Logger logger) {
        this.folder = inventoryFolder.resolve(FOLDER);
        this.conflicts = inventoryFolder.resolve(CONFLICT_FOLDER);
        this.logger = logger;
    }

    /** Afterwards the items are safe on the disk. */
    void write(InventoryWrite write) throws IOException {
        JsonObject json = InventoryJson.write(write.items());
        json.addProperty(BASE, write.base());
        InventoryJson.save(this.path(write), json);
    }

    /** The newest write of every group. */
    Leftovers newest(UUID player) throws IOException {
        Map<String, JournalFile> newest = new HashMap<>();
        for (JournalFile file : this.files(player)) {
            newest.merge(file.group(), file, (a, b) -> a.version() > b.version() ? a : b);
        }
        Leftovers leftovers = new Leftovers(new HashMap<>(), new HashMap<>());
        for (JournalFile file : newest.values()) {
            try {
                leftovers.writes().put(file.group(), read(file));
            } catch (IOException ex) {
                this.logger.log(Level.SEVERE, "Unreadable inventory file " + file.path() + ", please repair it", ex);
                leftovers.unreadable().put(file.group(), file.version());
            }
        }
        return leftovers;
    }

    /** The write is committed. A file that cannot be deleted does no harm: it counts as already stored. */
    void delete(InventoryWrite write) {
        this.delete(this.path(write));
    }

    /** Removes the older writes of the same group; the given one must be on the disk. */
    void deleteOlder(InventoryWrite write) throws IOException {
        for (JournalFile file : this.files(write.player())) {
            if (!file.group().equals(write.group()) || file.version() >= write.version()) continue;
            if (isReadable(file)) {
                this.delete(file.path());
            } else {
                this.moveToConflicts(file.path());
            }
        }
    }

    /** The database has newer items: keeps the file out of the way. */
    void setAside(InventoryWrite write) throws IOException {
        this.moveToConflicts(this.path(write));
    }

    /** Keeps a copy of a row that is about to be replaced. */
    void keepCopy(UUID player, StoredInventory row) throws IOException {
        Path copy = this.conflicts.resolve(name(player, row.version(), row.group()));
        InventoryJson.save(copy, InventoryJson.write(row.items()));
        this.logger.warning("Someone else changed the items of " + player + " in world group " + row.group()
                + ", kept them as " + copy);
    }

    private void moveToConflicts(Path file) throws IOException {
        if (Files.notExists(file)) return;
        Files.createDirectories(this.conflicts);
        Path target = this.conflicts.resolve("outdated-" + file.getFileName());
        Files.move(file, target, StandardCopyOption.REPLACE_EXISTING);
        this.logger.warning("Outdated or broken inventory file kept as " + target);
    }

    private void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not delete " + file, ex);
        }
    }

    private static boolean isReadable(JournalFile file) {
        try {
            read(file);
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    private static InventoryWrite read(JournalFile file) throws IOException {
        JsonObject json = InventoryJson.read(file.path());
        GroupItems items = InventoryJson.items(json);
        try {
            return new InventoryWrite(
                    file.player(), file.group(), items, json.get(BASE).getAsLong(), file.version());
        } catch (RuntimeException ex) {
            // Gson and the missing value throw different kinds
            throw new IOException("Broken base version", ex);
        }
    }

    private List<JournalFile> files(UUID player) throws IOException {
        List<JournalFile> files = new ArrayList<>();
        if (Files.notExists(this.folder)) return files;
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(this.folder, player + ".*" + SUFFIX)) {
            for (Path path : paths) {
                files.add(parse(path, player));
            }
        } catch (DirectoryIteratorException ex) {
            throw ex.getCause();
        }
        return files;
    }

    private static JournalFile parse(Path path, UUID player) throws IOException {
        String name = path.getFileName().toString();
        String rest = name.substring(player.toString().length() + 1, name.length() - SUFFIX.length());
        int dot = rest.indexOf('.');
        try {
            return new JournalFile(
                    path,
                    player,
                    URLDecoder.decode(rest.substring(dot + 1), StandardCharsets.UTF_8),
                    Long.parseLong(rest.substring(0, dot)));
        } catch (IllegalArgumentException | IndexOutOfBoundsException ex) {
            throw new IOException("Not a journal file: " + path, ex);
        }
    }

    private Path path(InventoryWrite write) {
        return this.folder.resolve(name(write.player(), write.version(), write.group()));
    }

    private static String name(UUID player, long version, String group) {
        String encoded = URLEncoder.encode(group, StandardCharsets.UTF_8).replace("*", "%2A");
        return player + "." + version + "." + encoded + SUFFIX;
    }
}
