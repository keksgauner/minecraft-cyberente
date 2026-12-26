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
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The files {@code inventory/<group>_<uuid>.json} from before the database. They are imported once and renamed to
 * {@code ….json.imported}, never deleted.
 */
final class LegacyInventories {

    static final String IMPORTED = ".imported";

    record LegacyFile(Path path, String group, boolean imported, FileTime modified) {}

    private final Path folder;

    LegacyInventories(Path folder) {
        this.folder = folder;
    }

    /** All files of a player, also the imported ones. */
    List<LegacyFile> files(UUID player) throws IOException {
        List<LegacyFile> files = new ArrayList<>();
        if (Files.notExists(this.folder)) return files;
        // The group may contain underscores itself, so look from the end
        String suffix = "_" + player + ".json";
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(this.folder, "*" + suffix + "*")) {
            for (Path path : paths) {
                String name = path.getFileName().toString();
                int end = name.lastIndexOf(suffix);
                String rest = name.substring(end + suffix.length());
                boolean imported = rest.startsWith(IMPORTED);
                if (!rest.isEmpty() && !imported) continue;
                files.add(new LegacyFile(path, name.substring(0, end), imported, Files.getLastModifiedTime(path)));
            }
        } catch (DirectoryIteratorException ex) {
            throw ex.getCause();
        }
        return files;
    }

    /** The old plugin wrote the file of a group when the player left it: the newest file is the group left last. */
    static Optional<String> lastLeft(List<LegacyFile> files) {
        return files.stream().max(Comparator.comparing(LegacyFile::modified)).map(LegacyFile::group);
    }

    /**
     * @return empty if nothing was ever stored: the old plugin created the file as <code>{}</code> before saving
     * @throws IOException if the file is broken
     */
    static Optional<GroupItems> read(LegacyFile file) throws IOException {
        JsonObject json = InventoryJson.read(file.path());
        return json.isEmpty() ? Optional.empty() : Optional.of(InventoryJson.items(json));
    }

    /** Marks the file as imported, never over an existing file. */
    static void setImported(LegacyFile file) throws IOException {
        String name = file.path().getFileName() + IMPORTED;
        Path target = file.path().resolveSibling(name);
        for (int number = 2; Files.exists(target); number++) {
            target = file.path().resolveSibling(name + "-" + number);
        }
        Files.move(file.path(), target);
    }
}
