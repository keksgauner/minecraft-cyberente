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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A plugin jar: CyberEnte, CyberEnte-Extended or another plugin from {@code updater.json}. The new jar goes into
 * Paper's update folder under the name of the running jar (Paper swaps it on the next start); the running jar is
 * backed up first. Needs a SHA-256 or SHA-512, unless the entry has {@code requireChecksum: false}.
 *
 * <p>With {@code fileName} different from the running jar's name the new jar is put directly into the plugins
 * folder under that name and the running jar is removed (backed up first): Paper's update folder only swaps jars
 * with the same name. Works where a loaded jar may be deleted (Linux); otherwise the jar goes into the update
 * folder under the old name with a note.
 *
 * @param autoUpdate installed after a check without a command
 * @param fileName wanted name of the jar in the plugins folder; {@code null} = keep the name
 * @param jar the running jar
 * @param requireChecksum false = installable without a published SHA-256/SHA-512 (hashed while downloading)
 */
public record PluginTarget(
        String name,
        Installed installed,
        UpdateSource source,
        boolean autoUpdate,
        @Nullable String fileName,
        Path jar,
        Path updateFolder,
        FileInstaller installer,
        boolean requireChecksum)
        implements UpdateTarget {

    /** Largest jar accepted; the Extended jar with all libraries has about 25 MB. */
    static final long MAX_JAR_BYTES = 128L * 1024 * 1024;

    @Override
    public boolean verifiable(Candidate candidate) {
        if (!this.requireChecksum) return !candidate.files().isEmpty();
        return candidate.hasStrongChecksums();
    }

    @Override
    public InstallOutcome install(Candidate candidate) throws IOException {
        Candidate.Artifact jarFile = candidate.files().getFirst();
        if (!renames()) return intoUpdateFolder(jarFile, List.of());
        Path renamed = this.jar.resolveSibling(requireFileName());
        if (Files.exists(renamed)) {
            return intoUpdateFolder(
                    jarFile,
                    List.of(MessageLine.of("updater.install.file-name-taken", this.name, renamed.getFileName())));
        }
        FileInstaller.Result result = this.installer.install(
                jarFile, renamed, this.jar, this.installed.text(), MAX_JAR_BYTES, this.requireChecksum);
        if (result != FileInstaller.Result.INSTALLED) return new InstallOutcome(result, true, List.of());
        try {
            Files.delete(this.jar);
        } catch (IOException ex) {
            // The running jar could not be removed (e.g. locked): two jars of one plugin must not stay
            Files.deleteIfExists(renamed);
            return intoUpdateFolder(
                    jarFile,
                    List.of(MessageLine.of("updater.install.rename-failed", this.name, renamed.getFileName())));
        }
        // An older download under the old name would never be swapped in now
        Files.deleteIfExists(UpdateFiles.target(this.updateFolder, this.jar));
        return new InstallOutcome(
                result, true, List.of(MessageLine.of("updater.install.renamed", this.name, renamed.getFileName())));
    }

    /** The running jar and, if the jar gets another name, that one. */
    @Override
    public List<String> backupFiles() {
        String running = this.jar.getFileName().toString();
        return renames() ? List.of(running, requireFileName()) : List.of(running);
    }

    /** True if {@code fileName} asks for another name than the running jar has. */
    boolean renames() {
        return this.fileName != null
                && !this.fileName.equals(this.jar.getFileName().toString());
    }

    String requireFileName() {
        if (this.fileName == null) throw new IllegalStateException("Checked in renames()");
        return this.fileName;
    }

    /** The usual way: new jar under the running jar's name into Paper's update folder. */
    InstallOutcome intoUpdateFolder(Candidate.Artifact jarFile, List<MessageLine> notes) throws IOException {
        Path destination = UpdateFiles.target(this.updateFolder, this.jar);
        FileInstaller.Result result = this.installer.install(
                jarFile, destination, this.jar, this.installed.text(), MAX_JAR_BYTES, this.requireChecksum);
        return new InstallOutcome(result, true, notes);
    }
}
