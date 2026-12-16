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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MissingPluginTargetTest {

    static final Logger LOGGER = Logger.getLogger(MissingPluginTargetTest.class.getName());
    static final byte[] NEW_JAR = "neue Jar".getBytes(StandardCharsets.UTF_8);
    static final URI DOWNLOAD = URI.create("https://example.org/ViaVersion-5.2.0.jar");

    @TempDir
    Path folder;

    Path plugins;
    FileInstaller installer;

    @BeforeEach
    void setUp() throws IOException {
        FakeHttp http = new FakeHttp();
        http.put(DOWNLOAD, NEW_JAR);
        this.installer = new FileInstaller(LOGGER, http, this.folder.resolve("backup"));
        this.plugins = Files.createDirectories(this.folder.resolve("plugins"));
    }

    MissingPluginTarget target(@Nullable String fileName, boolean requireChecksum) {
        return new MissingPluginTarget(
                "ViaVersion",
                new Candidates.Fixed(UpdateCandidates.NONE),
                true,
                fileName,
                this.plugins,
                this.installer,
                requireChecksum);
    }

    static Candidate release(String fileName) {
        String hex = HexFormat.of().formatHex(HashAlgorithm.SHA512.digest().digest(NEW_JAR));
        Candidate.Artifact jar =
                new Candidate.Artifact(fileName, DOWNLOAD, List.of(new Checksum(HashAlgorithm.SHA512, hex)));
        return new Candidate("5.2.0", Version.of(5, 2, 0), DOWNLOAD, List.of(jar));
    }

    /** A jar with a {@code plugin.yml} naming {@code plugin}. */
    Path pluginJar(String fileName, String plugin) throws IOException {
        Path jar = this.plugins.resolve(fileName);
        try (OutputStream out = Files.newOutputStream(jar);
                ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("plugin.yml"));
            zip.write(("main: example.Main\nname: '" + plugin + "'\nversion: 1.0\n").getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return jar;
    }

    @Test
    void newestVersionOfAnyMajorIsInstallable() {
        Installed missing = target(null, true).installed();
        assertEquals(Installed.NOTHING, missing.text());
        Candidate newest = Candidates.loose("6.0.1", Candidates.sha256());
        UpdateCandidates selected =
                UpdateCandidates.select(missing, List.of(Candidates.loose("5.9.0", Candidates.sha256()), newest));
        assertEquals(newest, selected.compatible());
    }

    @Test
    void jarGoesIntoThePluginsFolder() throws IOException {
        MissingPluginTarget target = target(null, true);
        assertTrue(target.missing());
        InstallOutcome outcome = target.install(release("ViaVersion-5.2.0.jar"));
        assertEquals(FileInstaller.Result.INSTALLED, outcome.result());
        assertTrue(outcome.restartNeeded());
        assertArrayEquals(NEW_JAR, Files.readAllBytes(this.plugins.resolve("ViaVersion-5.2.0.jar")));
        // the same file again: nothing to do
        assertEquals(
                FileInstaller.Result.ALREADY_PRESENT,
                target.install(release("ViaVersion-5.2.0.jar")).result());
    }

    @Test
    void fileNameOrPluginNameForOddReleaseNames() throws IOException {
        assertEquals(
                FileInstaller.Result.INSTALLED,
                target("ViaVersion.jar", true).install(release("x.jar")).result());
        assertTrue(Files.exists(this.plugins.resolve("ViaVersion.jar")));
        assertEquals(
                "ViaVersion.jar",
                target(null, true).jarName(release("../x").files().getFirst()));
    }

    @Test
    void notInstalledWhileAnotherJarDeclaresThePlugin() throws IOException {
        pluginJar("ViaVersion-5.0.0.jar", "ViaVersion");
        pluginJar("Other.jar", "Other");
        Files.writeString(this.plugins.resolve("broken.jar"), "keine Zip-Datei");
        InstallOutcome outcome = target(null, true).install(release("ViaVersion-5.2.0.jar"));
        assertEquals(FileInstaller.Result.SKIPPED, outcome.result());
        assertEquals(
                List.of(MessageLine.of(
                        "updater.install.missing-present", "ViaVersion", Path.of("ViaVersion-5.0.0.jar"))),
                outcome.notes());
        assertFalse(Files.exists(this.plugins.resolve("ViaVersion-5.2.0.jar")));
    }

    @Test
    void pluginNameIsReadFromTheDescriptor() throws IOException {
        assertEquals(Optional.of("Example"), MissingPluginTarget.pluginName(pluginJar("a.jar", "Example")));
        assertEquals(Optional.empty(), MissingPluginTarget.pluginName(this.plugins.resolve("missing.jar")));
    }

    @Test
    void withoutChecksumOnlyWhenNotRequired() throws IOException {
        Candidate.Artifact jar = new Candidate.Artifact("ViaVersion-5.2.0.jar", DOWNLOAD, List.of());
        Candidate unverified = new Candidate("5.2.0", Version.of(5, 2, 0), DOWNLOAD, List.of(jar));
        assertFalse(target(null, true).verifiable(unverified));
        assertEquals(
                FileInstaller.Result.NO_CHECKSUM,
                target(null, true).install(unverified).result());
        assertTrue(target(null, false).verifiable(unverified));
        assertEquals(
                FileInstaller.Result.INSTALLED,
                target(null, false).install(unverified).result());
    }
}
