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
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * Puts a verified download in place; no Bukkit API, all calls are blocking I/O (async only).
 *
 * <p>Steps: download into a temporary file next to the destination, compare every expected hash, copy the
 * file that is replaced into the backup folder, then move the download atomically to the destination. Nothing
 * is restarted here; after {@link #stop()} nothing is moved any more.
 */
public final class FileInstaller {

    /** Outcome of {@link #install}. */
    public enum Result {
        /** Downloaded, verified and in place. */
        INSTALLED,
        /** The same file is already at the destination. */
        ALREADY_PRESENT,
        /** No expected hash; nothing downloaded. */
        NO_CHECKSUM,
        /** The download does not match a checksum; discarded. */
        CHECKSUM_MISMATCH,
        /** The updater was stopped meanwhile; nothing was moved. */
        STOPPED,
        /** Nothing installed on purpose; the notes of the outcome say why. */
        SKIPPED
    }

    /** Prefix of the temporary file for downloads that are only verified (Java resource pack). */
    static final String VERIFY_PREFIX = "cyberente-update-";

    final Logger logger;
    final UpdateHttp http;
    final Path backupFolder;

    /** True once the plugin is disabled; checked before files are changed. */
    volatile boolean stopped;

    public FileInstaller(Logger logger, UpdateHttp http, Path backupFolder) {
        this.logger = logger;
        this.http = http;
        this.backupFolder = backupFolder;
    }

    public void stop() {
        this.stopped = true;
    }

    /** The backup folder: cleaning up and what is in it. */
    public Backups backups() {
        return new Backups(this.logger, this.backupFolder);
    }

    /**
     * Downloads {@code artifact} to {@code destination}.
     *
     * @param replaced the file that is replaced and backed up first (running jar or the old file); may be absent
     * @param replacedVersion its version, part of the backup name
     */
    public Result install(
            Candidate.Artifact artifact,
            Path destination,
            @Nullable Path replaced,
            String replacedVersion,
            long maxBytes)
            throws IOException {
        return install(artifact, destination, replaced, replacedVersion, maxBytes, true);
    }

    /**
     * Like {@link #install(Candidate.Artifact, Path, Path, String, long)}; with {@code requireChecksum} false a file
     * without expected hashes is installed as downloaded (opt-in {@code requireChecksum: false}), its SHA-256 is
     * logged.
     */
    public Result install(
            Candidate.Artifact artifact,
            Path destination,
            @Nullable Path replaced,
            String replacedVersion,
            long maxBytes,
            boolean requireChecksum)
            throws IOException {
        boolean unverified = artifact.checksums().isEmpty();
        if (unverified && requireChecksum) return Result.NO_CHECKSUM;
        if (!unverified
                && Files.isRegularFile(destination)
                && mismatch(artifact, Checksums.hashes(destination)).isEmpty()) {
            return Result.ALREADY_PRESENT;
        }
        Files.createDirectories(destination.getParent());
        Path temporary = UpdateFiles.temporary(destination);
        try {
            if (!download(artifact, temporary, maxBytes)) return Result.CHECKSUM_MISMATCH;
            if (unverified) {
                this.logger.warning(artifact.name() + ": installed without a published checksum (requireChecksum: "
                        + "false), SHA-256 " + Checksums.hashes(temporary).get(HashAlgorithm.SHA256));
            }
            if (this.stopped) return Result.STOPPED;
            if (replaced != null && Files.isRegularFile(replaced)) backup(replaced, replacedVersion);
            move(temporary, destination);
            return Result.INSTALLED;
        } finally {
            deleteQuietly(temporary);
        }
    }

    /** Downloads {@code artifact} only to compare its hashes (Java resource pack: the client downloads it). */
    public Result verify(Candidate.Artifact artifact, long maxBytes) throws IOException {
        if (artifact.checksums().isEmpty()) return Result.NO_CHECKSUM;
        Path temporary = Files.createTempFile(VERIFY_PREFIX, UpdateFiles.DOWNLOAD_SUFFIX);
        try {
            if (!download(artifact, temporary, maxBytes)) return Result.CHECKSUM_MISMATCH;
            return this.stopped ? Result.STOPPED : Result.INSTALLED;
        } finally {
            deleteQuietly(temporary);
        }
    }

    /** True if the download matches every expected hash; a mismatch is logged. */
    boolean download(Candidate.Artifact artifact, Path temporary, long maxBytes) throws IOException {
        this.http.download(artifact.fetch(), temporary, maxBytes);
        Optional<Checksum> wrong = mismatch(artifact, Checksums.hashes(temporary));
        wrong.ifPresent(expected -> this.logger.warning(artifact.name() + ": " + expected.algorithm()
                + " mismatch (expected " + expected.hex() + "), download discarded"));
        return wrong.isEmpty();
    }

    /** The first expected hash the file does not match. */
    static Optional<Checksum> mismatch(Candidate.Artifact artifact, Map<HashAlgorithm, String> actual) {
        return artifact.checksums().stream()
                .filter(expected -> !expected.matches(actual.get(expected.algorithm())))
                .findFirst();
    }

    /** Copies the file that is replaced into the backup folder, the way back if the update misbehaves. */
    void backup(Path replaced, String version) throws IOException {
        backupAs(replaced, replaced.getFileName().toString(), version);
    }

    /**
     * Copies {@code replaced} into the backup folder under {@code name} with the version, e.g. the server jar
     * {@code server.jar} as {@code backup/paper-26.3-277.jar} ({@code name} {@code paper.jar}). Blocking I/O.
     */
    public Path backupAs(Path replaced, String name, String version) throws IOException {
        Files.createDirectories(this.backupFolder);
        Path backup = UpdateFiles.backup(this.backupFolder, Path.of(name), version);
        Files.copy(replaced, backup, StandardCopyOption.REPLACE_EXISTING);
        this.logger.info("Backed up " + replaced.getFileName() + " to " + backup);
        return backup;
    }

    /** Moves atomically within one folder (replacing the destination); a plain replace if atomic is not possible. */
    public static void move(Path source, Path destination) throws IOException {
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
