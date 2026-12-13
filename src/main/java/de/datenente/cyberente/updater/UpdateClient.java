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
package de.datenente.cyberente.updater;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Checks GitHub for releases and puts a verified jar into the update folder. No Bukkit API, all calls are
 * blocking I/O: run them on an async thread.
 *
 * <p>Install steps: download the checksum file and the jar (into a temporary file next to the target),
 * compare the SHA-256, copy the running jar into the backup folder, then move the download atomically to the
 * name of the running jar. Paper swaps the jar on the next start; nothing is restarted here.
 */
public final class UpdateClient {

    /** Largest release list accepted. */
    static final long MAX_LIST_BYTES = 2L * 1024 * 1024;

    /** Largest checksum file accepted. */
    static final long MAX_CHECKSUM_BYTES = 64L * 1024;

    /** Largest jar accepted; the Extended jar with all libraries has about 25 MB. */
    static final long MAX_JAR_BYTES = 128L * 1024 * 1024;

    /** Outcome of {@link #install}. */
    public enum InstallResult {
        /** Downloaded, verified and placed into the update folder. */
        INSTALLED,
        /** The same jar is already in the update folder. */
        ALREADY_PRESENT,
        /** The release has no checksum for the jar; not installed. */
        NO_CHECKSUM,
        /** The download does not match the checksum; discarded. */
        CHECKSUM_MISMATCH,
        /** The updater was stopped meanwhile; nothing was moved. */
        STOPPED
    }

    final Logger logger;
    final UpdateHttp http;
    final Path updateFolder;
    final Path backupFolder;
    /** True once the plugin is disabled; checked before files are changed. */
    final BooleanSupplier stopped;

    public UpdateClient(Logger logger, UpdateHttp http, Path updateFolder, Path backupFolder, BooleanSupplier stopped) {
        this.logger = logger;
        this.http = http;
        this.updateFolder = updateFolder;
        this.backupFolder = backupFolder;
        this.stopped = stopped;
    }

    public UpdateCandidates check(UpdateTarget target) throws IOException {
        String json = this.http.text(target.releasesUri(), MAX_LIST_BYTES);
        try {
            return UpdateCandidates.select(target.current(), ReleaseParser.parse(json), target.assetName());
        } catch (RuntimeException ex) {
            // Gson throws unchecked exceptions for unexpected answers (e.g. an error object)
            throw new IOException("Unexpected release list from " + target.releasesUri(), ex);
        }
    }

    public InstallResult install(UpdateTarget target, Release release) throws IOException {
        Release.Asset jar = release.asset(target.assetName())
                .orElseThrow(() -> new IOException(release.tag() + " has no " + target.assetName()));
        Optional<Release.Asset> checksumFile = release.asset(Checksums.FILE_NAME);
        if (checksumFile.isEmpty()) return InstallResult.NO_CHECKSUM;
        String checksums = this.http.text(checksumFile.get().downloadUrl(), MAX_CHECKSUM_BYTES);
        Optional<String> expected = Checksums.find(checksums, target.assetName());
        if (expected.isEmpty()) return InstallResult.NO_CHECKSUM;

        Path destination = UpdateFiles.target(this.updateFolder, target.jar());
        if (Files.isRegularFile(destination) && Checksums.matches(expected.get(), Checksums.sha256(destination))) {
            return InstallResult.ALREADY_PRESENT;
        }
        Files.createDirectories(this.updateFolder);
        Path temporary = UpdateFiles.temporary(destination);
        try {
            this.http.download(jar.downloadUrl(), temporary, MAX_JAR_BYTES);
            String actual = Checksums.sha256(temporary);
            if (!Checksums.matches(expected.get(), actual)) {
                this.logger.warning(target.name() + " " + release.tag() + ": checksum mismatch (expected "
                        + expected.get() + ", got " + actual + "), download discarded");
                return InstallResult.CHECKSUM_MISMATCH;
            }
            if (this.stopped.getAsBoolean()) return InstallResult.STOPPED;
            backup(target);
            move(temporary, destination);
            return InstallResult.INSTALLED;
        } finally {
            deleteQuietly(temporary);
        }
    }

    /** Copies the running jar into the backup folder, the way back if the update misbehaves. */
    void backup(UpdateTarget target) throws IOException {
        Files.createDirectories(this.backupFolder);
        Path backup = UpdateFiles.backup(
                this.backupFolder, target.jar(), target.current().toString());
        Files.copy(target.jar(), backup, StandardCopyOption.REPLACE_EXISTING);
        this.logger.info("Backed up " + target.jar().getFileName() + " to " + backup);
    }

    static void move(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            // Same folder, so this should not happen; a plain replace is the best we can do then
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not delete " + file, ex);
        }
    }
}
