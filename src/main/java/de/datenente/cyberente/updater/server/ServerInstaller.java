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
package de.datenente.cyberente.updater.server;

import de.datenente.cyberente.updater.Checksums;
import de.datenente.cyberente.updater.FileInstaller;
import de.datenente.cyberente.updater.HashAlgorithm;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Replaces the server jar the start script runs (ADR-034). Steps: download the build next to the running jar as
 * {@code <name>.new} (temporary file first, SHA-256 checked, {@link FileInstaller}), copy the running jar into the
 * backup folder ({@code backup/<project>-<version>-<build>.jar}), then rename the new file over the running jar in
 * the same folder (atomic). The name stays, so the start script needs no change; the JVM keeps the old file open
 * until it stops, the new jar runs after the next start.
 *
 * <p>If the rename is refused (Windows locks a running jar), the verified download stays as {@code <name>.new}
 * ({@link Result#LOCKED}): the admin renames it after stopping the server. Blocking I/O, async only.
 */
public final class ServerInstaller {

    /** Outcome of {@link #install}. */
    public enum Result {
        /** The new jar replaced the running one; active after the next start. */
        INSTALLED,
        /** The running jar already is this build (same SHA-256). */
        ALREADY_PRESENT,
        /** The download did not match the SHA-256; discarded. */
        CHECKSUM_MISMATCH,
        /** The updater was stopped meanwhile; nothing was replaced. */
        STOPPED,
        /** The running jar could not be replaced (file lock); the new jar waits as {@code <name>.new}. */
        LOCKED
    }

    /** Suffix of the verified download before it replaces the running jar. */
    public static final String STAGED_SUFFIX = ".new";

    /** Largest server jar accepted (Paper and Folia have about 60 MB). */
    static final long MAX_JAR_BYTES = 256L * 1024 * 1024;

    final Logger logger;
    final FileInstaller installer;

    /** True once the plugin is disabled; checked before the running jar is replaced. */
    volatile boolean stopped;

    public ServerInstaller(Logger logger, FileInstaller installer) {
        this.logger = logger;
        this.installer = installer;
    }

    public void stop() {
        this.stopped = true;
        this.installer.stop();
    }

    /** Where the verified download waits before it replaces {@code jar}. */
    public static Path staged(Path jar) {
        return jar.resolveSibling(jar.getFileName() + STAGED_SUFFIX);
    }

    /**
     * Puts {@code build} in place of {@code jar}.
     *
     * @param running the running platform; names the backup copy ({@code paper-26.3-277.jar})
     */
    public Result install(ServerBuild build, Path jar, ServerPlatform running) throws IOException {
        if (build.sha256().matches(Checksums.hash(jar, HashAlgorithm.SHA256))) return Result.ALREADY_PRESENT;
        Path staged = staged(jar);
        FileInstaller.Result download = this.installer.install(build.file(), staged, null, "", MAX_JAR_BYTES);
        switch (download) {
            case INSTALLED, ALREADY_PRESENT -> {
                // verified, now in place as <name>.new
            }
            case CHECKSUM_MISMATCH, NO_CHECKSUM -> {
                return Result.CHECKSUM_MISMATCH;
            }
            case STOPPED, SKIPPED -> {
                return Result.STOPPED;
            }
        }
        if (this.stopped) {
            Files.deleteIfExists(staged);
            return Result.STOPPED;
        }
        this.installer.backupAs(jar, running.project() + RunningJar.JAR_EXTENSION, running.backupVersion());
        try {
            FileInstaller.move(staged, jar);
        } catch (FileSystemException ex) {
            // Windows: a running jar cannot be replaced; the verified file stays next to it
            this.logger.log(Level.WARNING, "Could not replace " + jar + ", the new jar waits as " + staged, ex);
            return Result.LOCKED;
        }
        this.logger.info("Server jar " + jar.getFileName() + " replaced by "
                + build.file().name() + " (" + build.text() + ", " + build.channel()
                + "), active after the next start");
        return Result.INSTALLED;
    }
}
