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
import java.nio.file.Path;
import java.util.ArrayList;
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
 * @param project Modrinth slug or ID (source {@code modrinth}), {@code geyser}/{@code floodgate} (source {@code geysermc})
 * @param repository GitHub {@code owner/name} (source {@code github})
 * @param asset file name pattern of the release file, e.g. {@code Example-*.jar} (source {@code github})
 * @param loaders Modrinth loaders that fit the server
 * @param versionTypes Modrinth version types that count
 * @param autoUpdate installed after a check without a command (default true)
 * @param preReleases the kinds of pre-releases offered besides stable releases (default none, {@link PreReleases})
 * @param majorUpdates a newer major version is installable as well; false = only reported (default true)
 * @param page download page for manual updates (source {@code none})
 * @param fileName name of the jar in {@code plugins/} after an update; {@code null} = keep it
 * @param secret key in {@code updater.secrets} ({@code useSecret} on); {@code null} = anonymous
 * @param link the direct download (source {@code url})
 * @param requireChecksum false = installable without a published checksum (any source; default true)
 * @param installMissing install the plugin when it is not on the server (default false; {@link #withInstallMissing})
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
        PreReleases preReleases,
        boolean majorUpdates,
        @Nullable URI page,
        @Nullable String fileName,
        @Nullable String secret,
        @Nullable Link link,
        boolean requireChecksum,
        boolean installMissing) {

    /** Values of {@code source}. */
    public enum SourceType {
        MODRINTH,
        GITHUB,
        GEYSERMC,
        URL,
        NONE
    }

    /**
     * A checked direct download (source {@code url}).
     *
     * @param checksumUrl file with the SHA-256/SHA-512 of the jar
     * @param checksum the SHA-256/SHA-512 itself
     * @param requireChecksum false: installable even without a checksum (opt-in)
     */
    public record Link(
            URI url, @Nullable URI checksumUrl, @Nullable Checksum checksum, boolean requireChecksum) {}

    /** The raw access fields from the file: the secret and the fields of source {@code url}. */
    public record Access(
            @Nullable Boolean useSecret,
            @Nullable String secretKey,
            @Nullable String url,
            @Nullable String checksumUrl,
            @Nullable String checksum,
            @Nullable Boolean requireChecksum) {

        public static final Access NONE = new Access(null, null, null, null, null, null);
    }

    /** Characters of a plugin name kept in a generated file name. */
    static final Pattern UNSAFE_FILE_CHARACTERS = Pattern.compile("[^A-Za-z0-9._+-]");

    static final String JAR = ".jar";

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
     * {@link #of(String, String, String, String, String, List, List, Boolean, Boolean, Boolean, String, String,
     * Access)} without access; pre-releases and major updates at their defaults.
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
        return of(
                plugin,
                source,
                project,
                repository,
                asset,
                loaders,
                versionTypes,
                autoUpdate,
                null,
                null,
                page,
                fileName,
                Access.NONE);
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
            @Nullable List<String> preReleases,
            @Nullable Boolean majorUpdates,
            @Nullable String page,
            @Nullable String fileName,
            Access access) {
        if (plugin == null || plugin.isBlank()) throw new IllegalArgumentException("'plugin' is missing");
        SourceType type = sourceType(source);
        List<String> loaderList = lowerCase(loaders, DEFAULT_LOADERS);
        PreReleases kinds = PreReleases.of(preReleases);
        List<String> configuredTypes = lowerCase(versionTypes, DEFAULT_VERSION_TYPES);
        for (String versionType : configuredTypes) {
            if (!VERSION_TYPES.contains(versionType)) {
                throw new IllegalArgumentException("unknown version type '" + versionType + "'");
            }
        }
        // preReleases alpha/beta add these Modrinth version types
        List<String> typeList = new ArrayList<>(configuredTypes);
        for (String modrinthType : kinds.modrinthTypes()) {
            if (!typeList.contains(modrinthType)) typeList.add(modrinthType);
        }
        URI pageUri = page == null ? null : https("page", page);
        String key = access.secretKey();
        if (key != null && !Credentials.NAME.matcher(key).matches()) {
            throw new IllegalArgumentException(
                    "'secretKey' must use letters, digits, '_' or '-' like 'github-private'");
        }
        boolean useSecret = Boolean.TRUE.equals(access.useSecret());
        if (useSecret && key == null) throw new IllegalArgumentException("'useSecret' needs 'secretKey'");
        // secretKey without useSecret stays in the file, switched off
        String secret = useSecret ? key : null;
        if (secret != null && (type == SourceType.NONE || type == SourceType.GEYSERMC)) {
            throw new IllegalArgumentException("'useSecret' is not used with source " + source);
        }
        Link link = type == SourceType.URL ? link(access) : null;
        if (type != SourceType.URL
                && (access.url() != null || access.checksumUrl() != null || access.checksum() != null)) {
            throw new IllegalArgumentException("'url', 'checksumUrl' and 'checksum' are only used with source url");
        }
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
            case URL -> {
                // checked in link(access)
            }
            case GEYSERMC -> {
                if (project == null || !GeyserMcSource.PROJECT.matcher(project).matches()) {
                    throw new IllegalArgumentException("'project' (geyser or floodgate) is missing or invalid");
                }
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
                // missing = true (User, 2026-12-15)
                !Boolean.FALSE.equals(autoUpdate),
                kinds,
                // missing = true (User, 2026-12-15)
                !Boolean.FALSE.equals(majorUpdates),
                pageUri,
                fileName,
                secret,
                link,
                !Boolean.FALSE.equals(access.requireChecksum()),
                false);
    }

    /** The same entry with {@code installMissing}; missing in the file = false. */
    public PluginEntry withInstallMissing(boolean install) {
        return new PluginEntry(
                this.plugin,
                this.source,
                this.project,
                this.repository,
                this.asset,
                this.loaders,
                this.versionTypes,
                this.autoUpdate,
                this.preReleases,
                this.majorUpdates,
                this.page,
                this.fileName,
                this.secret,
                this.link,
                this.requireChecksum,
                install);
    }

    static Link link(Access access) {
        if (access.url() == null) throw new IllegalArgumentException("'url' (https link to the jar) is missing");
        URI url = https("url", access.url());
        URI checksumUrl = access.checksumUrl() == null ? null : https("checksumUrl", access.checksumUrl());
        Checksum checksum = null;
        if (access.checksum() != null) {
            try {
                checksum = UrlSource.checksumOf(access.checksum());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("'checksum' must be a SHA-256 or SHA-512 in hex", ex);
            }
        }
        return new Link(url, checksumUrl, checksum, !Boolean.FALSE.equals(access.requireChecksum()));
    }

    static SourceType sourceType(@Nullable String source) {
        if (source == null) throw new IllegalArgumentException("'source' is missing");
        try {
            return SourceType.valueOf(source.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "unknown source '" + source + "' (modrinth, github, geysermc, url or none)", ex);
        }
    }

    static List<String> lowerCase(@Nullable List<String> values, List<String> defaults) {
        if (values == null || values.isEmpty()) return defaults;
        return values.stream()
                .map(value -> value == null ? "" : value.toLowerCase(Locale.ROOT))
                .toList();
    }

    static URI https(String field, String link) {
        URI uri;
        try {
            uri = URI.create(link);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("'" + field + "' is no valid link", ex);
        }
        if (!HTTPS.equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("'" + field + "' must be an https link");
        }
        if (uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("'" + field + "' must not contain a login, use updater.secrets");
        }
        return uri;
    }

    /** The update source for this entry without secrets. */
    public UpdateSource createSource(UpdateHttp http, String gameVersion) {
        return createSource(http, gameVersion, Credentials.NONE, null);
    }

    /**
     * The update source for this entry (strategy).
     *
     * @param installedJar the running jar (source {@code geysermc} compares its SHA-256)
     * @throws IllegalArgumentException if {@code secretKey} names a missing secret or one of another service
     */
    public UpdateSource createSource(
            UpdateHttp http, String gameVersion, Credentials credentials, @Nullable Path installedJar) {
        return switch (this.source) {
            case MODRINTH ->
                new ModrinthSource(
                        http,
                        required(this.project),
                        this.loaders,
                        this.versionTypes,
                        gameVersion,
                        credentials
                                .forSource(Credentials.Service.MODRINTH, this.secret, null)
                                .orElse(null));
            case GITHUB ->
                new GitHubSource(
                        http,
                        required(this.repository),
                        List.of(required(this.asset)),
                        credentials
                                .forSource(Credentials.Service.GITHUB, this.secret, null)
                                .orElse(null),
                        this.preReleases);
            case URL -> {
                Link direct = required(this.link);
                yield new UrlSource(
                        http,
                        direct.url(),
                        direct.checksumUrl(),
                        direct.checksum(),
                        direct.requireChecksum(),
                        credentials
                                .forSource(Credentials.Service.URL, this.secret, direct.url())
                                .orElse(null),
                        downloadName(direct.url()));
            }
            case GEYSERMC -> new GeyserMcSource(http, required(this.project), installedJar);
            case NONE -> new ManualSource(required(this.page));
        };
    }

    /** The file name of the link if it is a plain jar name, else the plugin name with {@code .jar}. */
    String downloadName(URI url) {
        String path = url.getPath() == null ? "" : url.getPath();
        return jarName(this.plugin, path.substring(path.lastIndexOf(PATH_SEPARATOR) + 1));
    }

    /** {@code name} if it is a plain jar name, else the plugin name with {@code .jar}. */
    static String jarName(String plugin, String name) {
        if (FILE_NAME.matcher(name).matches()) return name;
        return UNSAFE_FILE_CHARACTERS.matcher(plugin).replaceAll("_") + JAR;
    }

    static <T> T required(@Nullable T value) {
        if (value == null) throw new IllegalStateException("Checked in of(...)");
        return value;
    }
}
