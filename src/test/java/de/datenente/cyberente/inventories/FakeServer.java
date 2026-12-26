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

import de.datenente.cyberente.inventories.GroupSwitch.Outcome;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/** One player on a server with a fake database, a real plugin folder and background jobs that run on demand. */
final class FakeServer {

    static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");

    final Path folder;
    final FakeStore store = new FakeStore();
    final FakePlayer player = new FakePlayer();
    long now = 1_000_000;

    final Logger logger = Logger.getAnonymousLogger();
    final InventoryJournal journal;
    final InventoryRepository repository;
    final GroupSwitch groupSwitch;
    Deque<Runnable> jobs = new ArrayDeque<>();
    PlayerQueue queue = new PlayerQueue(job -> this.jobs.add(job));
    PlayerSession session;

    FakeServer(Path folder) {
        this.folder = folder;
        this.logger.setLevel(Level.OFF);
        this.journal = new InventoryJournal(folder, this.logger);
        this.repository = new InventoryRepository(
                this.store, this.journal, new LegacyInventories(folder), new DatabaseMarker(folder), this.logger);
        this.groupSwitch = new GroupSwitch(
                this.journal,
                () -> this.now++,
                write -> this.queue.submit(write.player(), () -> {
                    this.repository.save(write);
                    return null;
                }),
                this.logger);
    }

    /** Like {@code GroupInventories#join}, but loading waits for {@link #runJobs}. */
    Outcome join(String group, boolean lastWorldMissing) {
        this.session =
                new PlayerSession(PLAYER, this.player, this.groupSwitch, () -> this.now, group, lastWorldMissing);
        return this.enter(group);
    }

    /** Joins and waits until everything is loaded. */
    Outcome joinLoaded(String group) {
        this.join(group, false);
        this.runJobs();
        return this.enter(group);
    }

    Outcome enter(String group) {
        Outcome outcome = this.session.check(group, true);
        if (this.session.startLoading()) {
            PlayerSession loadingSession = this.session;
            this.queue.submit(PLAYER, () -> this.repository.load(PLAYER)).thenAccept(loadingSession::loaded);
        }
        return outcome;
    }

    void runJobs() {
        while (!this.jobs.isEmpty()) this.jobs.poll().run();
    }

    /** Pending jobs are gone, the player file is the last saved one. */
    void crash() {
        this.jobs = new ArrayDeque<>();
        this.queue = new PlayerQueue(job -> this.jobs.add(job));
        this.player.crash();
    }

    String row(String group) {
        return this.store.contents(PLAYER, group);
    }

    void legacyFile(String group, String text, long modified) throws IOException {
        Path file = this.folder.resolve(group + "_" + PLAYER + ".json");
        Files.writeString(file, text);
        Files.setLastModifiedTime(file, FileTime.fromMillis(modified));
    }

    static String json(String contents) {
        return "{\"base64\": \"" + contents + "\", \"level\": 7, \"xp\": 0.25}";
    }

    List<String> files(String subfolder) throws IOException {
        Path directory = this.folder.resolve(subfolder);
        if (Files.notExists(directory)) return List.of();
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .map(file -> file.getFileName().toString())
                    .sorted()
                    .toList();
        }
    }
}
