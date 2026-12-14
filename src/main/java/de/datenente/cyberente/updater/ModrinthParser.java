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
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reads the answer of {@code GET /v2/project/{slug}/version} (Modrinth API, newest first). Versions without
 * number or usable file are skipped, so one odd entry does not stop the check.
 */
public final class ModrinthParser {

    static final String ID = "id";
    static final String NUMBER = "version_number";
    static final String TYPE = "version_type";
    static final String LOADERS = "loaders";
    static final String GAME_VERSIONS = "game_versions";
    static final String FILES = "files";
    static final String FILE_NAME = "filename";
    static final String FILE_URL = "url";
    static final String PRIMARY = "primary";
    static final String HASHES = "hashes";
    static final String SHA512 = "sha512";
    static final String SHA1 = "sha1";

    private ModrinthParser() {}

    /**
     * A version on Modrinth.
     *
     * @param type {@code release}, {@code beta} or {@code alpha}
     * @param file the primary file (or the first one if none is marked)
     */
    public record ModrinthVersion(
            String id,
            String number,
            String type,
            List<String> loaders,
            List<String> gameVersions,
            Candidate.Artifact file) {

        public ModrinthVersion {
            loaders = List.copyOf(loaders);
            gameVersions = List.copyOf(gameVersions);
        }
    }

    /**
     * @throws JsonParseException if the text is not a JSON array
     */
    public static List<ModrinthVersion> parse(String json) {
        JsonElement root = JsonParser.parseString(json);
        if (!root.isJsonArray()) throw new JsonParseException("Expected a JSON array of versions");
        List<ModrinthVersion> versions = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray()) {
            if (element.isJsonObject()) version(element.getAsJsonObject()).ifPresent(versions::add);
        }
        return List.copyOf(versions);
    }

    static Optional<ModrinthVersion> version(JsonObject json) {
        String id = ReleaseParser.string(json, ID);
        String number = ReleaseParser.string(json, NUMBER);
        String type = ReleaseParser.string(json, TYPE);
        if (id == null || number == null || type == null) return Optional.empty();
        Optional<Candidate.Artifact> file = primaryFile(json.get(FILES));
        return file.map(artifact -> new ModrinthVersion(
                id, number, type, strings(json.get(LOADERS)), strings(json.get(GAME_VERSIONS)), artifact));
    }

    static Optional<Candidate.Artifact> primaryFile(JsonElement files) {
        if (files == null || !files.isJsonArray()) return Optional.empty();
        JsonObject chosen = null;
        for (JsonElement element : files.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonObject file = element.getAsJsonObject();
            if (chosen == null || ReleaseParser.bool(file, PRIMARY)) chosen = file;
            if (ReleaseParser.bool(file, PRIMARY)) break;
        }
        return chosen == null ? Optional.empty() : artifact(chosen);
    }

    static Optional<Candidate.Artifact> artifact(JsonObject file) {
        String name = ReleaseParser.string(file, FILE_NAME);
        URI url = ReleaseParser.uri(ReleaseParser.string(file, FILE_URL));
        if (name == null || url == null) return Optional.empty();
        List<Checksum> checksums = new ArrayList<>();
        JsonElement hashes = file.get(HASHES);
        if (hashes != null && hashes.isJsonObject()) {
            JsonObject object = hashes.getAsJsonObject();
            Checksum.of(HashAlgorithm.SHA512, ReleaseParser.string(object, SHA512))
                    .ifPresent(checksums::add);
            Checksum.of(HashAlgorithm.SHA1, ReleaseParser.string(object, SHA1)).ifPresent(checksums::add);
        }
        return Optional.of(new Candidate.Artifact(name, url, checksums));
    }

    static List<String> strings(JsonElement element) {
        if (element == null || !element.isJsonArray()) return List.of();
        List<String> values = new ArrayList<>();
        JsonArray array = element.getAsJsonArray();
        for (JsonElement value : array) {
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) values.add(value.getAsString());
        }
        return values;
    }
}
