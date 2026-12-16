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
package de.datenente.cyberente.updater.pack;

import de.datenente.cyberente.updater.Candidate;
import de.datenente.cyberente.updater.Checksum;
import de.datenente.cyberente.updater.FileInstaller;
import de.datenente.cyberente.updater.GitHubSource;
import de.datenente.cyberente.updater.HashAlgorithm;
import de.datenente.cyberente.updater.InstallOutcome;
import de.datenente.cyberente.updater.Installed;
import de.datenente.cyberente.updater.MessageLine;
import de.datenente.cyberente.updater.UpdateCandidates;
import de.datenente.cyberente.updater.UpdateHttp;
import de.datenente.cyberente.updater.UpdateSource;
import de.datenente.cyberente.updater.UpdateTarget;
import de.datenente.cyberente.updater.Version;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * The CyberEnte resource pack from its GitHub releases (ADR-026). Installing it means:
 *
 * <ul>
 *   <li>Java: download the zip once, compare its SHA-1 from the release description (and SHA-256 if there is a
 *       {@code SHA256SUMS.txt}), then remember link, SHA-1 and version ({@link ActivePackStore}); the plugin
 *       sends it on join ({@link ResourcePackSender}). No restart needed.
 *   <li>Bedrock (if Geyser's folder exists): {@code .mcpack} into {@code packs/}, {@code geyser_mappings.json}
 *       into {@code custom_mappings/}, each with backup and atomic move. Only with SHA-256 from
 *       {@code SHA256SUMS.txt}, otherwise only a notice. Geyser reads them on the next start.
 * </ul>
 *
 * <p>Only versions with the major version of CyberEnte are installed (pack 3.x for plugin 3.x), with
 * {@code majorUpdates} newer major versions too.
 */
public final class ResourcePackTarget implements UpdateTarget {

    public static final String NAME = "ResourcePack";
    public static final String JAVA_ZIP = "CyberEnte-ResourcePack-Java.zip";
    public static final String BEDROCK_PACK = "CyberEnte-ResourcePack-Bedrock.mcpack";
    public static final String MAPPINGS = "geyser_mappings.json";

    /** The files that are backed up when they are replaced. */
    public static final List<String> BACKUP_FILES = List.of(BEDROCK_PACK, MAPPINGS);

    /** Names of the two parts in overviews. */
    static final String JAVA = "Java";

    static final String BEDROCK = "Bedrock";

    /** Folders inside Geyser's plugin folder. */
    static final String PACKS_FOLDER = "packs";

    static final String MAPPINGS_FOLDER = "custom_mappings";

    /** Largest pack file accepted (Java zip, Bedrock pack). */
    static final long MAX_PACK_BYTES = 64L * 1024 * 1024;

    /** Version part of the backup name when the replaced pack has no readable manifest. */
    static final String UNKNOWN_VERSION = "unknown";

    /** Largest mappings file accepted. */
    static final long MAX_MAPPINGS_BYTES = 8L * 1024 * 1024;

    final Logger logger;
    final ResourcePackSettings settings;
    final UpdateSource source;
    final FileInstaller installer;
    final ActivePackStore store;
    /** Major version of the running CyberEnte; only pack versions with it are installed. */
    final int pluginMajor;

    public ResourcePackTarget(
            Logger logger,
            ResourcePackSettings settings,
            UpdateHttp http,
            FileInstaller installer,
            ActivePackStore store,
            int pluginMajor) {
        this.logger = logger;
        this.settings = settings;
        GitHubSource releases = new GitHubSource(
                http, settings.repository(), List.of(JAVA_ZIP, BEDROCK_PACK, MAPPINGS), null, settings.preReleases());
        this.source = new UpdateSource() {
            @Override
            public UpdateCandidates check(Installed installed) throws IOException {
                return withChangedJavaPack(releases.check(installed));
            }

            @Override
            public String describe() {
                return releases.describe();
            }
        };
        this.installer = installer;
        this.store = store;
        this.pluginMajor = pluginMajor;
    }

    @Override
    public String name() {
        return NAME;
    }

    /** The Bedrock pack and the Geyser mappings (the Java pack is only sent, never put in place). */
    @Override
    public List<String> backupFiles() {
        return BACKUP_FILES;
    }

    @Override
    public UpdateSource source() {
        return this.source;
    }

    @Override
    public boolean autoUpdate() {
        return this.settings.autoUpdatesJava() || this.settings.autoUpdatesBedrock();
    }

    @Override
    public String autoUpdateText() {
        List<String> parts = new ArrayList<>();
        if (this.settings.autoUpdatesJava()) parts.add(JAVA);
        if (this.settings.autoUpdatesBedrock()) parts.add(BEDROCK);
        return NAME + " (" + String.join(", ", parts) + ")";
    }

    /** Bedrock is used and Geyser's folder exists. */
    boolean bedrock() {
        return this.settings.usesBedrock() && Files.isDirectory(geyserFolder());
    }

    Path geyserFolder() {
        return this.settings.bedrock().geyserFolder();
    }

    Path bedrockPack() {
        return geyserFolder().resolve(PACKS_FOLDER).resolve(BEDROCK_PACK);
    }

    Path mappings() {
        return geyserFolder().resolve(MAPPINGS_FOLDER).resolve(MAPPINGS);
    }

    // region Installed
    /** Java: the active pack; Bedrock: the manifest of the installed {@code .mcpack}. Reads a file. */
    @Override
    public Installed installed() {
        List<String> parts = new ArrayList<>();
        List<@Nullable Version> versions = new ArrayList<>();
        if (this.settings.sendsJava()) {
            Optional<ActivePack> active = this.store.activePack();
            parts.add(JAVA + " " + active.map(ActivePack::version).orElse(Installed.NOTHING));
            versions.add(active.flatMap(pack -> Version.parse(pack.version())).orElse(null));
        }
        if (bedrock()) {
            Version bedrockVersion = bedrockVersion().orElse(null);
            parts.add(BEDROCK + " " + (bedrockVersion == null ? Installed.NOTHING : bedrockVersion.toString()));
            versions.add(bedrockVersion);
        }
        return new Installed(
                parts.isEmpty() ? Installed.NOTHING : String.join(", ", parts),
                oldest(versions),
                this.pluginMajor,
                this.settings.majorUpdates());
    }

    /** The oldest part decides whether an update is due; {@code null} if a part is missing (then it is due). */
    static @Nullable Version oldest(List<@Nullable Version> versions) {
        // stream().anyMatch: contains(null) throws on immutable lists
        if (versions.isEmpty() || versions.stream().anyMatch(Objects::isNull)) return null;
        return versions.stream().min(Comparator.naturalOrder()).orElse(null);
    }

    Optional<Version> bedrockVersion() {
        try {
            return PackManifest.read(bedrockPack());
        } catch (IOException ex) {
            this.logger.log(Level.WARNING, "Could not read the version of " + bedrockPack(), ex);
            return Optional.empty();
        }
    }
    // endregion

    // region Install
    /** True if a part that is not up to date yet can be installed (reads the Bedrock manifest). */
    @Override
    public boolean verifiable(Candidate candidate) {
        boolean java = javaNeeded(candidate)
                && candidate
                        .file(JAVA_ZIP)
                        .flatMap(zip -> zip.checksum(HashAlgorithm.SHA1))
                        .isPresent();
        return java || (bedrockNeeded(candidate) && bedrockVerifiable(candidate));
    }

    /** The Java pack is missing, has another version or another SHA-1 (re-uploaded release file). */
    boolean javaNeeded(Candidate candidate) {
        if (!this.settings.sendsJava()) return false;
        Optional<ActivePack> active = this.store.activePack();
        return active.isEmpty()
                || !active.get().version().equals(candidate.versionText())
                || javaSha1Changed(candidate, active.get());
    }

    /** The release has the active version but a different SHA-1 for the Java zip. */
    static boolean javaSha1Changed(Candidate candidate, ActivePack active) {
        return active.version().equals(candidate.versionText())
                && candidate
                        .file(JAVA_ZIP)
                        .flatMap(zip -> zip.checksum(HashAlgorithm.SHA1))
                        .map(sha1 -> !sha1.matches(active.sha1()))
                        .orElse(false);
    }

    /**
     * Version comparison misses a release file uploaded again under the same version; with a changed SHA-1 the
     * newest release of the compatible major counts as an update for the Java pack.
     */
    UpdateCandidates withChangedJavaPack(UpdateCandidates candidates) {
        Candidate newest = candidates.newest();
        Optional<ActivePack> active = this.store.activePack();
        if (candidates.compatible() != null || newest == null || active.isEmpty() || !this.settings.sendsJava()) {
            return candidates;
        }
        Version version = newest.version();
        boolean majorFits = this.settings.majorUpdates()
                ? version != null && version.major() >= this.pluginMajor
                : version != null && version.major() == this.pluginMajor;
        if (!majorFits || !javaSha1Changed(newest, active.get())) {
            return candidates;
        }
        return new UpdateCandidates(newest, candidates.major(), newest);
    }

    boolean bedrockNeeded(Candidate candidate) {
        if (!bedrock()) return false;
        Version wanted = candidate.version();
        return bedrockVersion()
                .map(installed -> wanted == null || !installed.sameAs(wanted))
                .orElse(true);
    }

    static boolean bedrockVerifiable(Candidate candidate) {
        return candidate
                        .file(BEDROCK_PACK)
                        .filter(Candidate.Artifact::hasStrongChecksum)
                        .isPresent()
                && candidate
                        .file(MAPPINGS)
                        .filter(Candidate.Artifact::hasStrongChecksum)
                        .isPresent();
    }

    @Override
    public InstallOutcome install(Candidate candidate) throws IOException {
        return install(candidate, this.settings.sendsJava(), this.settings.usesBedrock());
    }

    /** Only the parts with {@code autoUpdate}. */
    @Override
    public InstallOutcome installAutomatically(Candidate candidate) throws IOException {
        return install(candidate, this.settings.autoUpdatesJava(), this.settings.autoUpdatesBedrock());
    }

    InstallOutcome install(Candidate candidate, boolean java, boolean bedrock) throws IOException {
        List<MessageLine> notes = new ArrayList<>();
        List<FileInstaller.Result> results = new ArrayList<>();
        if (java) results.add(installJava(candidate, notes));
        boolean restart = bedrock && installBedrockPart(candidate, notes, results);
        return new InstallOutcome(overall(results), restart, notes);
    }

    /** The Bedrock part with its notes; true if new files were put in place (restart needed). */
    boolean installBedrockPart(Candidate candidate, List<MessageLine> notes, List<FileInstaller.Result> results)
            throws IOException {
        if (!bedrock()) {
            notes.add(MessageLine.of("updater.pack.no-geyser", geyserFolder()));
            return false;
        }
        if (!bedrockVerifiable(candidate)) {
            notes.add(MessageLine.of("updater.pack.bedrock-no-checksum", candidate.versionText()));
            return false;
        }
        FileInstaller.Result result = installBedrock(candidate);
        results.add(result);
        if (result == FileInstaller.Result.INSTALLED || result == FileInstaller.Result.ALREADY_PRESENT) {
            notes.add(MessageLine.of("updater.pack.bedrock-installed", candidate.versionText()));
        }
        return result == FileInstaller.Result.INSTALLED;
    }

    /** Verifies the Java zip and makes it the active pack. */
    FileInstaller.Result installJava(Candidate candidate, List<MessageLine> notes) throws IOException {
        Candidate.Artifact zip = candidate.file(JAVA_ZIP).orElseThrow();
        Optional<Checksum> sha1 = zip.checksum(HashAlgorithm.SHA1);
        if (sha1.isEmpty()) {
            notes.add(MessageLine.of("updater.pack.java-no-sha1", candidate.versionText()));
            return FileInstaller.Result.NO_CHECKSUM;
        }
        Optional<ActivePack> active = this.store.activePack();
        if (active.isPresent() && sha1.get().matches(active.get().sha1())) return FileInstaller.Result.ALREADY_PRESENT;
        FileInstaller.Result result = this.installer.verify(zip, MAX_PACK_BYTES);
        if (result == FileInstaller.Result.INSTALLED) {
            this.store.activate(new ActivePack(zip.download(), sha1.get().hex(), candidate.versionText()));
            notes.add(MessageLine.of("updater.pack.java-active", candidate.versionText()));
        }
        return result;
    }

    /** Mappings and pack into Geyser's folders; the replaced files are backed up first. */
    FileInstaller.Result installBedrock(Candidate candidate) throws IOException {
        String old = bedrockVersion().map(Version::toString).orElse(UNKNOWN_VERSION);
        FileInstaller.Result mappings = this.installer.install(
                candidate.file(MAPPINGS).orElseThrow(), mappings(), mappings(), old, MAX_MAPPINGS_BYTES);
        if (mappings != FileInstaller.Result.INSTALLED && mappings != FileInstaller.Result.ALREADY_PRESENT) {
            return mappings;
        }
        FileInstaller.Result pack = this.installer.install(
                candidate.file(BEDROCK_PACK).orElseThrow(), bedrockPack(), bedrockPack(), old, MAX_PACK_BYTES);
        return pack == FileInstaller.Result.ALREADY_PRESENT ? mappings : pack;
    }

    /** INSTALLED if any part was put in place, else the most telling problem. */
    static FileInstaller.Result overall(List<FileInstaller.Result> results) {
        for (FileInstaller.Result wanted : List.of(
                FileInstaller.Result.INSTALLED,
                FileInstaller.Result.CHECKSUM_MISMATCH,
                FileInstaller.Result.STOPPED,
                FileInstaller.Result.ALREADY_PRESENT)) {
            if (results.contains(wanted)) return wanted;
        }
        return FileInstaller.Result.NO_CHECKSUM;
    }
    // endregion

    // region Overview
    /** The SHA-1 check of the Java pack: active pack against the release description. */
    @Override
    public List<MessageLine> details(UpdateCandidates candidates) {
        if (!this.settings.sendsJava()) return List.of();
        Optional<ActivePack> active = this.store.activePack();
        if (active.isEmpty()) return List.of(MessageLine.of("updater.pack.java-none"));
        Candidate newest = candidates.newest();
        Optional<Checksum> released = newest == null
                ? Optional.empty()
                : newest.file(JAVA_ZIP).flatMap(zip -> zip.checksum(HashAlgorithm.SHA1));
        String state;
        if (newest == null || released.isEmpty()) {
            state = "updater.pack.sha1-unknown";
        } else if (!newest.versionText().equals(active.get().version())) {
            state = "updater.pack.sha1-other-version";
        } else {
            state = released.get().matches(active.get().sha1())
                    ? "updater.pack.sha1-match"
                    : "updater.pack.sha1-mismatch";
        }
        return List.of(MessageLine.of(
                "updater.pack.sha1",
                active.get().version(),
                active.get().sha1(),
                newest == null ? Installed.NOTHING : newest.versionText(),
                released.map(Checksum::hex).orElse(Installed.NOTHING),
                MessageLine.of(state)));
    }
    // endregion
}
