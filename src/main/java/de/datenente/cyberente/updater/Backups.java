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
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The backup folder of the updater ({@code plugins/CyberEnte/backup/}): copies of replaced jars, Bedrock packs and
 * Geyser mappings, named {@code <name>-<version><extension>} ({@link UpdateFiles#backup}). Old copies are deleted
 * after {@code backupRetentionDays} ({@link #cleanUp}); the newest copy of every file always stays, it is the way
 * back. All calls are blocking I/O (async only).
 *
 * <p>Which copies belong to one file ({@link #group}): the name up to the version, i.e. up to the first {@code -}
 * followed by a digit (or the word versions {@code not-loaded}/{@code unknown}), plus the extension. A version that
 * does not start with a digit gives a group of its own, so such copies are kept rather than deleted too early.
 */
public final class Backups {

    /** Versions of backups that are words, not numbers ({@link MissingPluginTarget}, resource pack). */
    static final List<String> WORD_VERSIONS = List.of(MissingPluginTarget.NOT_LOADED, "unknown");

    /** Where the version starts: a dash followed by a digit. */
    static final Pattern VERSION_START = Pattern.compile("-\\d");

    /**
     * How many copies there are of some files and the newest of them.
     *
     * @param newest file name of the newest copy, {@code null} if there is none
     * @param newestTime when the newest copy was made, {@code null} if there is none
     */
    public record Summary(
            int count, @Nullable String newest, @Nullable Instant newestTime) {
        public static final Summary NONE = new Summary(0, null, null);
    }

    record Copy(Path path, Instant time) {}

    final Logger logger;
    final Path folder;

    public Backups(Logger logger, Path folder) {
        this.logger = logger;
        this.folder = folder;
    }

    /**
     * The group of a file name: backup {@code CyberEnte-paper-3.4.0.jar} and the original {@code CyberEnte-paper.jar}
     * both give {@code CyberEnte-paper.jar}.
     */
    public static String group(String fileName) {
        int dot = fileName.lastIndexOf(UpdateFiles.EXTENSION_SEPARATOR);
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String extension = dot > 0 ? fileName.substring(dot) : "";
        for (String word : WORD_VERSIONS) {
            String suffix = "-" + word;
            if (base.endsWith(suffix) && base.length() > suffix.length()) {
                base = base.substring(0, base.length() - suffix.length());
                break;
            }
        }
        Matcher version = VERSION_START.matcher(base);
        if (version.find() && version.start() > 0) base = base.substring(0, version.start());
        return base + extension;
    }

    /**
     * Deletes the copies older than {@code retention}, except the newest copy of every file. Each deleted file is
     * logged.
     *
     * @param retention how long copies are kept; zero or negative = never delete
     * @param now the current time (tests use a fixed one)
     * @return the deleted files
     */
    public List<Path> cleanUp(Duration retention, Instant now) {
        if (!retention.isPositive()) return List.of();
        Instant limit = now.minus(retention);
        List<Path> deleted = new ArrayList<>();
        for (List<Copy> copies : groups(list()).values()) {
            // Newest first; it always stays
            for (Copy copy : copies.subList(1, copies.size())) {
                if (!copy.time().isBefore(limit)) continue;
                try {
                    Files.deleteIfExists(copy.path());
                    deleted.add(copy.path());
                    this.logger.info("Updater: deleted old backup "
                            + copy.path().getFileName() + " (older than " + retention.toDays() + " days)");
                } catch (IOException ex) {
                    this.logger.log(Level.WARNING, "Updater: could not delete backup " + copy.path(), ex);
                }
            }
        }
        return deleted;
    }

    /** The copies of the files with these names (originals, e.g. {@code Geyser-Spigot.jar}). */
    public Summary summary(Collection<String> fileNames) {
        Set<String> wanted = fileNames.stream().map(Backups::group).collect(Collectors.toSet());
        List<Copy> copies = new ArrayList<>();
        for (Map.Entry<String, List<Copy>> group : groups(list()).entrySet()) {
            if (wanted.contains(group.getKey())) copies.addAll(group.getValue());
        }
        if (copies.isEmpty()) return Summary.NONE;
        Copy newest = copies.stream().max(Comparator.comparing(Copy::time)).orElseThrow();
        return new Summary(copies.size(), newest.path().getFileName().toString(), newest.time());
    }

    /** The copies by group, newest first in every group. */
    static Map<String, List<Copy>> groups(List<Copy> copies) {
        Map<String, List<Copy>> groups = new LinkedHashMap<>();
        for (Copy copy : copies) {
            groups.computeIfAbsent(group(copy.path().getFileName().toString()), key -> new ArrayList<>())
                    .add(copy);
        }
        Comparator<Copy> newestFirst = Comparator.comparing(Copy::time)
                .reversed()
                .thenComparing(copy -> copy.path().getFileName().toString());
        for (List<Copy> group : groups.values()) group.sort(newestFirst);
        return groups;
    }

    /** The files in the folder with their time of change; empty if there is no folder yet. */
    List<Copy> list() {
        List<Copy> copies = new ArrayList<>();
        if (!Files.isDirectory(this.folder)) return copies;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(this.folder)) {
            for (Path file : files) {
                if (!Files.isRegularFile(file)) continue;
                copies.add(new Copy(file, Files.getLastModifiedTime(file).toInstant()));
            }
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Updater: could not read the backup folder " + this.folder, ex);
        }
        return copies;
    }
}
