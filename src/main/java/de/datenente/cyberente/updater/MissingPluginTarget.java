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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.jspecify.annotations.Nullable;

/**
 * A plugin of {@code plugins} with {@code installMissing: true} that is not on the server. The newest version the
 * source offers (with the entry's {@code preReleases}; there is no installed major version to keep) goes directly into
 * the plugins folder, Paper loads it on the next start. The jar is named {@code fileName}, else like the release file.
 * Needs a SHA-256 or SHA-512, unless the entry has {@code requireChecksum: false}.
 *
 * <p>Never two jars of one plugin: if another jar in the plugins folder already declares the plugin (e.g. one that
 * failed to load), nothing is installed and the overview says why.
 *
 * @param autoUpdate installed after a check without a command
 * @param fileName wanted name of the jar; {@code null} = the name of the release file
 * @param pluginsFolder the server's plugins folder
 * @param requireChecksum false = installable without a published SHA-256/SHA-512 (hashed while downloading)
 */
public record MissingPluginTarget(
        String name,
        UpdateSource source,
        boolean autoUpdate,
        @Nullable String fileName,
        Path pluginsFolder,
        FileInstaller installer,
        boolean requireChecksum)
        implements UpdateTarget {

    /** Version part of the backup name of a jar that is replaced without ever being loaded. */
    static final String NOT_LOADED = "not-loaded";

    /** {@code name: Example} at the start of a line, with or without quotes. */
    static final Pattern NAME_LINE = Pattern.compile("^name:\\s*['\"]?([^'\"#\\s]+)");

    static final String JAR_GLOB = "*.jar";

    @Override
    public Installed installed() {
        return Installed.missing();
    }

    @Override
    public boolean missing() {
        return true;
    }

    @Override
    public boolean verifiable(Candidate candidate) {
        if (!this.requireChecksum) return !candidate.files().isEmpty();
        return candidate.hasStrongChecksums();
    }

    @Override
    public InstallOutcome install(Candidate candidate) throws IOException {
        Candidate.Artifact jarFile = candidate.files().getFirst();
        Path destination = this.pluginsFolder.resolve(jarName(jarFile));
        Optional<Path> present = declaringJar(destination);
        if (present.isPresent()) {
            return new InstallOutcome(
                    FileInstaller.Result.SKIPPED,
                    false,
                    List.of(MessageLine.of(
                            "updater.install.missing-present",
                            this.name,
                            present.get().getFileName())));
        }
        // An earlier download under the same name that was never loaded is replaced (backed up first)
        FileInstaller.Result result = this.installer.install(
                jarFile, destination, destination, NOT_LOADED, PluginTarget.MAX_JAR_BYTES, this.requireChecksum);
        return new InstallOutcome(result, true, List.of());
    }

    /** {@code fileName}; without it the name comes from the release file, unknown before the installation. */
    @Override
    public List<String> backupFiles() {
        return this.fileName == null ? List.of() : List.of(this.fileName);
    }

    /** {@code fileName}, else the name of the release file, else the plugin name with {@code .jar}. */
    String jarName(Candidate.Artifact jarFile) {
        if (this.fileName != null) return this.fileName;
        return PluginEntry.jarName(this.name, jarFile.name());
    }

    /** Another jar in the plugins folder whose descriptor names this plugin; unreadable jars are ignored. */
    Optional<Path> declaringJar(Path destination) throws IOException {
        if (!Files.isDirectory(this.pluginsFolder)) return Optional.empty();
        try (DirectoryStream<Path> jars = Files.newDirectoryStream(this.pluginsFolder, JAR_GLOB)) {
            for (Path jar : jars) {
                if (jar.equals(destination) || !Files.isRegularFile(jar)) continue;
                Optional<String> declared = pluginName(jar);
                if (declared.isPresent() && declared.get().equalsIgnoreCase(this.name)) return Optional.of(jar);
            }
        }
        return Optional.empty();
    }

    /** The {@code name} of the plugin descriptor in a jar; empty if the jar is unreadable or has none. */
    static Optional<String> pluginName(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (String descriptor : UrlSource.DESCRIPTORS) {
                ZipEntry entry = zip.getEntry(descriptor);
                if (entry == null) continue;
                try (BufferedReader reader =
                        new BufferedReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8))) {
                    Optional<String> name = nameLine(reader);
                    if (name.isPresent()) return name;
                }
            }
        } catch (IOException ex) {
            // Not a readable jar: it cannot be a loaded plugin either
            return Optional.empty();
        }
        return Optional.empty();
    }

    static Optional<String> nameLine(BufferedReader reader) throws IOException {
        int read = 0;
        for (String line = reader.readLine(); line != null; line = reader.readLine()) {
            read += line.length();
            if (read > UrlSource.MAX_DESCRIPTOR_BYTES) break;
            Matcher matcher = NAME_LINE.matcher(line);
            if (matcher.find()) return Optional.of(matcher.group(1));
        }
        return Optional.empty();
    }
}
