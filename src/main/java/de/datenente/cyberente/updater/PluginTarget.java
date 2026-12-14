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
import java.nio.file.Path;
import java.util.List;

/**
 * A plugin jar: CyberEnte, CyberEnte-Extended or another plugin from {@code updater.json}. The new jar goes into
 * Paper's update folder under the name of the running jar (Paper swaps it on the next start); the running jar is
 * backed up first. Needs a SHA-256 or SHA-512.
 *
 * @param jar the running jar
 * @param installable false if {@code updater.json} says "only report"
 */
public record PluginTarget(
        String name,
        Installed installed,
        UpdateSource source,
        boolean installable,
        boolean autoInstall,
        Path jar,
        Path updateFolder,
        FileInstaller installer)
        implements UpdateTarget {

    /** Largest jar accepted; the Extended jar with all libraries has about 25 MB. */
    static final long MAX_JAR_BYTES = 128L * 1024 * 1024;

    @Override
    public boolean verifiable(Candidate candidate) {
        return candidate.hasStrongChecksums();
    }

    @Override
    public InstallOutcome install(Candidate candidate) throws IOException {
        Candidate.Artifact jarFile = candidate.files().getFirst();
        Path destination = UpdateFiles.target(this.updateFolder, this.jar);
        FileInstaller.Result result =
                this.installer.install(jarFile, destination, this.jar, this.installed.text(), MAX_JAR_BYTES);
        return new InstallOutcome(result, true, List.of());
    }
}
