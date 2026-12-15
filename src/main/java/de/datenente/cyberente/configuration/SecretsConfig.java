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
package de.datenente.cyberente.configuration;

import de.datenente.cyberente.configuration.mappings.SecretsObject;
import de.datenente.cyberente.configuration.mappings.SecretsObject.SecretOptions;
import de.datenente.cyberente.updater.Credentials;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import de.datenente.cyberente.utils.configuration.RenamedFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Reads {@code updater.secrets} (ADR-028, JSON; until ADR-030 {@code secrets.json}, renamed on start by
 * {@link #renameOldFile}). The file is limited to its owner where the file system allows it; secret values are never
 * logged, only keys.
 */
public class SecretsConfig extends JsonDocument<SecretsObject> {

    public static final String FILE_NAME = "updater.secrets";

    /** The name up to 3.2.0. */
    public static final String OLD_FILE_NAME = "secrets.json";

    /** A host name without scheme, port or path. */
    static final Pattern HOST = Pattern.compile("[A-Za-z0-9.-]{1,253}");

    static final String DEFAULT_HEADER = "Authorization";
    static final String DEFAULT_SCHEME = "Bearer";

    /** Owner may read and write, nobody else. */
    static final Set<PosixFilePermission> OWNER_ONLY =
            Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

    public SecretsConfig(Logger pluginLogger, Path dataDirectory) {
        super(pluginLogger, renameOldFile(pluginLogger, dataDirectory), SecretsObject.class, FILE_NAME);
    }

    /** Renames an existing {@code secrets.json} to {@code updater.secrets} (see {@link RenamedFile}). */
    public static Path renameOldFile(Logger logger, Path dataDirectory) {
        return RenamedFile.rename(logger, dataDirectory, OLD_FILE_NAME, FILE_NAME);
    }

    @Override
    public void loadContent() {
        // Not saved again: the admin's file stays as written. Only the permissions are tightened.
        Path path = this.getFile().toPath();
        try {
            if (Files.exists(path)) Files.setPosixFilePermissions(path, OWNER_ONLY);
        } catch (UnsupportedOperationException | IOException ex) {
            // Windows or a file system without POSIX permissions: the file stays as it is
            this.getPluginLogger().fine("Could not limit " + FILE_NAME + " to its owner: " + ex.getMessage());
        }
    }

    /** The usable secrets; broken entries are skipped with a warning (without their value). */
    public Credentials getCredentials() {
        SecretsObject storage = this.getStorage();
        Map<String, SecretOptions> raw =
                storage == null || storage.getSecrets() == null ? Map.of() : storage.getSecrets();
        Map<String, Credentials.Token> tokens = new LinkedHashMap<>();
        raw.forEach((name, options) -> {
            if (options == null
                    || options.getToken() == null
                    || options.getToken().isBlank()) return;
            try {
                tokens.put(name, token(name, options));
            } catch (IllegalArgumentException ex) {
                this.getPluginLogger()
                        .warning("Skipping secret '" + name + "' in " + FILE_NAME + ": " + ex.getMessage());
            }
        });
        return new Credentials(tokens);
    }

    /**
     * One checked secret.
     *
     * @throws IllegalArgumentException with the reason (never containing the token)
     */
    static Credentials.Token token(String name, SecretOptions options) {
        if (!Credentials.NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("key must use letters, digits, '_' or '-' (max. 32)");
        }
        Credentials.Service service = service(options.getService());
        String secret = options.getToken().strip();
        if (secret.chars().anyMatch(character -> Character.isISOControl(character) || character == ' ')) {
            throw new IllegalArgumentException("'token' contains spaces or control characters");
        }
        if (service != Credentials.Service.URL) {
            return new Credentials.Token(name, service, secret, null, DEFAULT_HEADER, DEFAULT_SCHEME);
        }
        String host = options.getHost();
        if (host == null || !HOST.matcher(host).matches()) {
            throw new IllegalArgumentException("'host' (e.g. downloads.example.org, without https://) is missing");
        }
        String header = options.getHeader() == null ? DEFAULT_HEADER : options.getHeader();
        if (!Credentials.HEADER.matcher(header).matches()) throw new IllegalArgumentException("invalid 'header'");
        String scheme = options.getScheme() == null ? DEFAULT_SCHEME : options.getScheme();
        if (!scheme.isEmpty() && !Credentials.HEADER.matcher(scheme).matches()) {
            throw new IllegalArgumentException("invalid 'scheme'");
        }
        return new Credentials.Token(name, service, secret, host.toLowerCase(Locale.ROOT), header, scheme);
    }

    static Credentials.Service service(@Nullable String service) {
        if (service == null) throw new IllegalArgumentException("'service' is missing (github, modrinth or url)");
        try {
            return Credentials.Service.valueOf(service.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("unknown service '" + service + "' (github, modrinth or url)", ex);
        }
    }
}
