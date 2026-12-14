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

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A checked entry of {@code plugins} in {@code updater.json}: which plugin, where its updates come from and
 * whether it may be installed or is only reported.
 *
 * @param plugin exact plugin name ({@code Plugin#getName()})
 * @param project Modrinth slug or ID (source {@code modrinth})
 * @param repository GitHub {@code owner/name} (source {@code github})
 * @param asset file name pattern of the release file, e.g. {@code Example-*.jar} (source {@code github})
 * @param loaders Modrinth loaders that fit the server
 * @param versionTypes Modrinth version types that count
 * @param install false: only reported, never installed
 * @param page download page for manual updates (source {@code none})
 */
public record PluginEntry(
        String plugin,
        SourceType source,
        @Nullable String project,
        @Nullable String repository,
        @Nullable String asset,
        List<String> loaders,
        List<String> versionTypes,
        boolean autoUpdate,
        @Nullable URI page,
        @Nullable String fileName) {

    /** Values of {@code source}. */
    public enum SourceType {
        MODRINTH,
        GITHUB,
        NONE
    }

    /** Paper servers: Modrinth versions marked for Paper. */
    public static final List<String> DEFAULT_LOADERS = List.of("paper");

    /** Only stable versions by default. */
    public static final List<String> DEFAULT_VERSION_TYPES = List.of("release");

    static final Set<String> VERSION_TYPES = Set.of("release", "beta", "alpha");

    /** File name pattern without folders. */
    static final String PATH_SEPARATOR = "/";

    static final String HTTPS = "https";

    /** {@code fileName}: a jar name without folders, e.g. {@code ViaVersion.jar}. */
    static final Pattern FILE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._+-]{0,123}\\.jar");

    public PluginEntry {
        loaders = List.copyOf(loaders);
        versionTypes = List.copyOf(versionTypes);
    }

    /**
     * Checks the raw values from the file.
     *
     * @throws IllegalArgumentException with the reason, if the entry is not usable
     */
    public static PluginEntry of(
            @Nullable String plugin,
            @Nullable String source,
            @Nullable String project,
            @Nullable String repository,
            @Nullable String asset,
            @Nullable List<String> loaders,
            @Nullable List<String> versionTypes,
            @Nullable Boolean autoUpdate,
            @Nullable String page,
            @Nullable String fileName) {
        if (plugin == null || plugin.isBlank()) throw new IllegalArgumentException("'plugin' is missing");
        SourceType type = sourceType(source);
        List<String> loaderList = lowerCase(loaders, DEFAULT_LOADERS);
        List<String> typeList = lowerCase(versionTypes, DEFAULT_VERSION_TYPES);
        for (String versionType : typeList) {
            if (!VERSION_TYPES.contains(versionType)) {
                throw new IllegalArgumentException("unknown version type '" + versionType + "'");
            }
        }
        URI pageUri = page == null ? null : https(page);
        if (fileName != null && !FILE_NAME.matcher(fileName).matches()) {
            throw new IllegalArgumentException("'fileName' must be a plain jar name like 'Example.jar'");
        }
        switch (type) {
            case MODRINTH -> {
                if (project == null || !ModrinthSource.PROJECT.matcher(project).matches()) {
                    throw new IllegalArgumentException("'project' (Modrinth slug) is missing or invalid");
                }
                for (String loader : loaderList) {
                    if (!ModrinthSource.WORD.matcher(loader).matches()) {
                        throw new IllegalArgumentException("invalid loader '" + loader + "'");
                    }
                }
            }
            case GITHUB -> {
                if (repository == null
                        || !GitHubSource.REPOSITORY.matcher(repository).matches()) {
                    throw new IllegalArgumentException("'repo' (owner/name) is missing or invalid");
                }
                if (asset == null || asset.isBlank() || asset.contains(PATH_SEPARATOR)) {
                    throw new IllegalArgumentException("'asset' (file name pattern) is missing or invalid");
                }
            }
            case NONE -> {
                if (pageUri == null) throw new IllegalArgumentException("'page' (https link) is missing");
            }
        }
        return new PluginEntry(
                plugin,
                type,
                project,
                repository,
                asset,
                loaderList,
                typeList,
                Boolean.TRUE.equals(autoUpdate),
                pageUri,
                fileName);
    }

    static SourceType sourceType(@Nullable String source) {
        if (source == null) throw new IllegalArgumentException("'source' is missing");
        try {
            return SourceType.valueOf(source.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("unknown source '" + source + "' (modrinth, github or none)", ex);
        }
    }

    static List<String> lowerCase(@Nullable List<String> values, List<String> defaults) {
        if (values == null || values.isEmpty()) return defaults;
        return values.stream()
                .map(value -> value == null ? "" : value.toLowerCase(Locale.ROOT))
                .toList();
    }

    static URI https(String page) {
        URI uri;
        try {
            uri = URI.create(page);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("'page' is no valid link", ex);
        }
        if (!HTTPS.equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("'page' must use https");
        return uri;
    }

    /** The update source for this entry (strategy). */
    public UpdateSource createSource(UpdateHttp http, String gameVersion) {
        return switch (this.source) {
            case MODRINTH ->
                new ModrinthSource(http, required(this.project), this.loaders, this.versionTypes, gameVersion);
            case GITHUB -> new GitHubSource(http, required(this.repository), List.of(required(this.asset)));
            case NONE -> new ManualSource(required(this.page));
        };
    }

    static <T> T required(@Nullable T value) {
        if (value == null) throw new IllegalStateException("Checked in of(...)");
        return value;
    }
}
