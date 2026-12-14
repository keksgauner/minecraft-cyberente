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

import com.google.gson.JsonArray;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Versions of a Modrinth project (API v2, no token). Only versions for one of the configured loaders, the
 * running Minecraft version and the allowed version types ({@code release} by default) count. Checksum: the
 * SHA-512 (and SHA-1) of the primary file from the API.
 */
public final class ModrinthSource implements UpdateSource {

    static final String API = "https://api.modrinth.com/v2/project/";
    static final String PAGE = "https://modrinth.com/plugin/";

    /** Largest version list accepted (changelogs are left out). */
    static final long MAX_LIST_BYTES = 4L * 1024 * 1024;

    /** Slug or project ID; only characters Modrinth allows in slugs, without the odd ones. */
    public static final Pattern PROJECT = Pattern.compile("[A-Za-z0-9_.-]{1,64}");

    /** Loader names and version types: lower-case words. */
    public static final Pattern WORD = Pattern.compile("[a-z0-9_-]{1,32}");

    final UpdateHttp http;
    final String project;
    final List<String> loaders;
    final List<String> versionTypes;
    /** The running Minecraft version, e.g. {@code 26.2} ({@code Bukkit.getMinecraftVersion()}). */
    final String gameVersion;

    /** Token for {@code api.modrinth.com} (unlisted or private projects); {@code null} = anonymous. */
    final @Nullable Credential credential;

    public ModrinthSource(
            UpdateHttp http, String project, List<String> loaders, List<String> versionTypes, String gameVersion) {
        this(http, project, loaders, versionTypes, gameVersion, null);
    }

    public ModrinthSource(
            UpdateHttp http,
            String project,
            List<String> loaders,
            List<String> versionTypes,
            String gameVersion,
            @Nullable Credential credential) {
        if (!PROJECT.matcher(project).matches())
            throw new IllegalArgumentException("Not a Modrinth project: " + project);
        if (loaders.isEmpty() || versionTypes.isEmpty()) {
            throw new IllegalArgumentException("Loaders and version types must not be empty");
        }
        for (String word : concat(loaders, versionTypes)) {
            if (!WORD.matcher(word).matches()) throw new IllegalArgumentException("Not a loader or type: " + word);
        }
        this.http = http;
        this.project = project;
        this.loaders = List.copyOf(loaders);
        this.versionTypes = List.copyOf(versionTypes);
        this.gameVersion = gameVersion;
        this.credential = credential;
    }

    static List<String> concat(List<String> first, List<String> second) {
        List<String> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }

    /** The version list, already filtered by loader and Minecraft version on the server side. */
    public URI versionsUri() {
        return URI.create(API + this.project + "/version?loaders=" + jsonList(this.loaders) + "&game_versions="
                + jsonList(List.of(this.gameVersion)) + "&include_changelog=false");
    }

    static String jsonList(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return URLEncoder.encode(array.toString(), StandardCharsets.UTF_8);
    }

    @Override
    public UpdateCandidates check(Installed installed) throws IOException {
        String json = this.http.text(UpdateRequest.of(versionsUri(), this.credential), MAX_LIST_BYTES);
        List<ModrinthParser.ModrinthVersion> versions;
        try {
            versions = ModrinthParser.parse(json);
        } catch (RuntimeException ex) {
            // Gson throws unchecked exceptions for unexpected answers (e.g. an error object)
            throw new IOException("Unexpected version list from " + versionsUri(), ex);
        }
        return UpdateCandidates.select(installed, candidates(versions));
    }

    /** The versions that fit the server, as candidates. */
    List<Candidate> candidates(List<ModrinthParser.ModrinthVersion> versions) {
        List<Candidate> candidates = new ArrayList<>();
        for (ModrinthParser.ModrinthVersion version : versions) {
            if (fits(version)) candidates.add(candidate(version));
        }
        return candidates;
    }

    boolean fits(ModrinthParser.ModrinthVersion version) {
        return this.versionTypes.contains(version.type().toLowerCase(Locale.ROOT))
                && version.gameVersions().contains(this.gameVersion)
                && version.loaders().stream().anyMatch(this.loaders::contains);
    }

    Candidate candidate(ModrinthParser.ModrinthVersion version) {
        URI page =
                URI.create(PAGE + this.project + "/version/" + URLEncoder.encode(version.id(), StandardCharsets.UTF_8));
        return new Candidate(
                version.number(), Version.parseLoose(version.number()).orElse(null), page, List.of(version.file()));
    }

    @Override
    public String describe() {
        return "Modrinth " + this.project;
    }
}
