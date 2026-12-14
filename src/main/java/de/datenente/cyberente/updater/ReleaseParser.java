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
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Reads the answer of {@code GET /repos/{owner}/{repo}/releases} (GitHub REST API). Entries without tag or
 * with broken fields are skipped, so one odd release does not stop the check.
 */
public final class ReleaseParser {

    static final String TAG = "tag_name";
    static final String DRAFT = "draft";
    static final String PRERELEASE = "prerelease";
    static final String PAGE = "html_url";
    static final String BODY = "body";
    static final String ASSETS = "assets";
    static final String ASSET_NAME = "name";
    static final String ASSET_URL = "browser_download_url";
    static final String ASSET_SIZE = "size";
    static final String ASSET_API_URL = "url";

    private ReleaseParser() {}

    /**
     * @throws JsonParseException if the text is not a JSON array
     */
    public static List<Release> parse(String json) {
        JsonElement root = JsonParser.parseString(json);
        if (!root.isJsonArray()) throw new JsonParseException("Expected a JSON array of releases");
        List<Release> releases = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray()) {
            if (element.isJsonObject()) release(element.getAsJsonObject()).ifPresent(releases::add);
        }
        return List.copyOf(releases);
    }

    static Optional<Release> release(JsonObject json) {
        String tag = string(json, TAG);
        URI page = uri(string(json, PAGE));
        if (tag == null || page == null) return Optional.empty();
        List<Release.Asset> assets = new ArrayList<>();
        JsonElement assetsJson = json.get(ASSETS);
        if (assetsJson != null && assetsJson.isJsonArray()) {
            for (JsonElement element : assetsJson.getAsJsonArray()) {
                if (element.isJsonObject()) asset(element.getAsJsonObject()).ifPresent(assets::add);
            }
        }
        String body = string(json, BODY);
        return Optional.of(
                new Release(tag, bool(json, DRAFT), bool(json, PRERELEASE), page, body == null ? "" : body, assets));
    }

    static Optional<Release.Asset> asset(JsonObject json) {
        String name = string(json, ASSET_NAME);
        URI url = uri(string(json, ASSET_URL));
        if (name == null || url == null) return Optional.empty();
        JsonElement size = json.get(ASSET_SIZE);
        long bytes = size != null
                        && size.isJsonPrimitive()
                        && size.getAsJsonPrimitive().isNumber()
                ? size.getAsLong()
                : 0L;
        return Optional.of(new Release.Asset(name, url, bytes, uri(string(json, ASSET_API_URL))));
    }

    static @Nullable String string(JsonObject json, String key) {
        JsonElement value = json.get(key);
        if (value == null
                || !value.isJsonPrimitive()
                || !value.getAsJsonPrimitive().isString()) return null;
        return value.getAsString();
    }

    static boolean bool(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null
                && value.isJsonPrimitive()
                && value.getAsJsonPrimitive().isBoolean()
                && value.getAsBoolean();
    }

    static @Nullable URI uri(@Nullable String text) {
        if (text == null) return null;
        try {
            return URI.create(text);
        } catch (IllegalArgumentException ex) {
            // Not a valid URI: the release or asset is skipped by the caller
            return null;
        }
    }
}
