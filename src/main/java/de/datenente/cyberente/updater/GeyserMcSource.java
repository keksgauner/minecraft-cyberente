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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The GeyserMC download API (source {@code geysermc}, ADR-028) for Geyser and Floodgate. The newest build is
 * {@code /v2/projects/<project>/versions/latest/builds/latest}; its JSON names version, build number and the SHA-256
 * of every platform file. Geyser's {@code plugin.yml} only says {@code 2.12.2-SNAPSHOT} (no build), so a build counts
 * as new when its SHA-256 differs from the running jar and its version is above the installed one.
 */
public final class GeyserMcSource implements UpdateSource {

    static final String API = "https://download.geysermc.org/v2/projects/";
    static final String PAGE = "https://geysermc.org/download";

    /** The Paper/Spigot file of a project. */
    static final String PLATFORM = "spigot";

    /** {@code geyser}, {@code floodgate}. */
    public static final Pattern PROJECT = Pattern.compile("[a-z0-9_-]{1,32}");

    /** Largest build JSON accepted. */
    static final long MAX_JSON_BYTES = 256L * 1024;

    final UpdateHttp http;
    final String project;
    /** The running jar, compared by SHA-256; {@code null} = compare by version only. */
    final @Nullable Path installedJar;

    public GeyserMcSource(UpdateHttp http, String project, @Nullable Path installedJar) {
        if (!PROJECT.matcher(project).matches())
            throw new IllegalArgumentException("Not a GeyserMC project: " + project);
        this.http = http;
        this.project = project;
        this.installedJar = installedJar;
    }

    public URI latestUri() {
        return URI.create(API + this.project + "/versions/latest/builds/latest");
    }

    @Override
    public UpdateCandidates check(Installed installed) throws IOException {
        String json = this.http.text(latestUri(), MAX_JSON_BYTES);
        Candidate candidate;
        try {
            candidate = candidate(JsonParser.parseString(json).getAsJsonObject());
        } catch (RuntimeException ex) {
            // Gson throws unchecked exceptions for unexpected answers
            throw new IOException("Unexpected build from " + latestUri(), ex);
        }
        Optional<Checksum> sha256 = candidate.files().getFirst().checksum(HashAlgorithm.SHA256);
        if (sha256.isPresent() && sha256.get().matches(installedSha256())) {
            // The running jar is this build
            return UpdateCandidates.select(installed, List.of());
        }
        return UpdateCandidates.select(installed, List.of(candidate));
    }

    @Nullable String installedSha256() throws IOException {
        if (this.installedJar == null || !Files.isRegularFile(this.installedJar)) return null;
        return Checksums.hash(this.installedJar, HashAlgorithm.SHA256);
    }

    /** The build as a candidate: {@code 2.12.2 (Build 1335)} with the Spigot file and its SHA-256. */
    Candidate candidate(JsonObject build) throws IOException {
        String version = build.get("version").getAsString();
        int number = build.get("build").getAsInt();
        JsonElement downloads = build.get("downloads");
        JsonObject file = downloads == null || !downloads.isJsonObject()
                ? null
                : downloads.getAsJsonObject().getAsJsonObject(PLATFORM);
        if (file == null) throw new IOException("No " + PLATFORM + " file in build " + number + " of " + this.project);
        String name = file.get("name").getAsString();
        JsonElement hash = file.get("sha256");
        List<Checksum> checksums = Checksum.of(HashAlgorithm.SHA256, hash == null ? null : hash.getAsString()).stream()
                .toList();
        URI download = URI.create(
                API + this.project + "/versions/" + version + "/builds/" + number + "/downloads/" + PLATFORM);
        String text = version + " (Build " + number + ")";
        return new Candidate(
                text,
                Version.parseLoose(text).orElse(null),
                URI.create(PAGE),
                List.of(new Candidate.Artifact(name, download, checksums)));
    }

    @Override
    public String describe() {
        return "GeyserMC " + this.project;
    }
}
