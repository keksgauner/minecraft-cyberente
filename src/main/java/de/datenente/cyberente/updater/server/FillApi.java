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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.updater.Candidate;
import de.datenente.cyberente.updater.Checksum;
import de.datenente.cyberente.updater.HashAlgorithm;
import de.datenente.cyberente.updater.UpdateHttp;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The PaperMC download API, Fill v3 ({@code fill.papermc.io/v3}, ADR-034), for the projects {@code paper} and
 * {@code folia}: the Minecraft versions of a project ({@link #versions}, newest first) and the builds of one version
 * ({@link #builds}) with channel, download link and SHA-256. Blocking HTTP, async only.
 */
public final class FillApi {

    static final String API = "https://fill.papermc.io/v3/projects/";

    /** Project of Paper; used for the (unused) API of an unsupported server too. */
    public static final String PAPER = "paper";

    /** Download page for messages. */
    public static final String PAGE = "https://papermc.io/downloads/";

    /** The server jar of a build in {@code downloads}. */
    static final String SERVER_DOWNLOAD = "server:default";

    /** Minecraft version ids as the API writes them ({@code 26.3}, {@code 1.21.11-rc3}); also safe in commands. */
    public static final Pattern VERSION = Pattern.compile("[0-9][0-9A-Za-z.\\-]{0,31}");

    /** {@code paper}, {@code folia}. */
    static final Pattern PROJECT = Pattern.compile("[a-z]{1,32}");

    /** Largest answer accepted; the builds of a version are about 100 KB. */
    static final long MAX_JSON_BYTES = 4L * 1024 * 1024;

    final UpdateHttp http;
    final String project;

    public FillApi(UpdateHttp http, String project) {
        if (!PROJECT.matcher(project).matches())
            throw new IllegalArgumentException("Not a PaperMC project: " + project);
        this.http = http;
        this.project = project;
    }

    URI projectUri() {
        return URI.create(API + this.project);
    }

    URI buildsUri(String version) {
        return URI.create(API + this.project + "/versions/" + version + "/builds");
    }

    /** Every Minecraft version of the project, newest first (the order of the API). */
    public List<String> versions() throws IOException {
        String json = this.http.text(projectUri(), MAX_JSON_BYTES);
        try {
            JsonObject groups = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("versions");
            List<String> versions = new ArrayList<>();
            for (Map.Entry<String, JsonElement> group : groups.entrySet()) {
                for (JsonElement version : group.getValue().getAsJsonArray()) {
                    String id = version.getAsString();
                    if (VERSION.matcher(id).matches() && !versions.contains(id)) versions.add(id);
                }
            }
            return versions;
        } catch (RuntimeException ex) {
            // Gson throws unchecked exceptions for unexpected answers
            throw new IOException("Unexpected answer from " + projectUri(), ex);
        }
    }

    /** The builds of one version, newest first; builds without server jar, SHA-256 or known channel are skipped. */
    public List<ServerBuild> builds(String version) throws IOException {
        if (!VERSION.matcher(version).matches()) throw new IllegalArgumentException("Not a version: " + version);
        String json = this.http.text(buildsUri(version), MAX_JSON_BYTES);
        List<ServerBuild> builds = new ArrayList<>();
        try {
            JsonArray array = JsonParser.parseString(json).getAsJsonArray();
            for (JsonElement element : array)
                build(version, element.getAsJsonObject()).ifPresent(builds::add);
        } catch (RuntimeException ex) {
            throw new IOException("Unexpected builds from " + buildsUri(version), ex);
        }
        builds.sort(Comparator.comparingInt(ServerBuild::id).reversed());
        return builds;
    }

    Optional<ServerBuild> build(String version, JsonObject build) {
        Optional<ServerChannel> channel = ServerChannel.of(build.get("channel").getAsString());
        JsonObject downloads = build.getAsJsonObject("downloads");
        JsonObject server = downloads == null ? null : downloads.getAsJsonObject(SERVER_DOWNLOAD);
        if (channel.isEmpty() || server == null) return Optional.empty();
        JsonObject checksums = server.getAsJsonObject("checksums");
        JsonElement sha256 = checksums == null ? null : checksums.get("sha256");
        Optional<Checksum> checksum = Checksum.of(HashAlgorithm.SHA256, sha256 == null ? null : sha256.getAsString());
        if (checksum.isEmpty()) return Optional.empty();
        URI download = URI.create(server.get("url").getAsString());
        String name = server.get("name").getAsString();
        return Optional.of(new ServerBuild(
                version,
                build.get("id").getAsInt(),
                channel.get(),
                new Candidate.Artifact(name, download, List.of(checksum.get()))));
    }

    /** The newest build in one of the channels. */
    public static Optional<ServerBuild> newest(List<ServerBuild> builds, Collection<ServerChannel> channels) {
        return builds.stream()
                .filter(build -> channels.contains(build.channel()))
                .max(Comparator.comparingInt(ServerBuild::id));
    }

    public String project() {
        return this.project;
    }

    /** Stops running requests (plugin disable). */
    public void close() {
        this.http.close();
    }
}
