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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The named tokens from {@code updater-tokens.json} (ADR-028). A plugin entry picks one with {@code "token": "<name>"};
 * without it a GitHub or Modrinth entry uses the token named {@code github} or {@code modrinth}, a {@code url} entry
 * the first {@code url} token for its host. A token only ever goes to the host of its service.
 */
public final class Credentials {

    /** No tokens at all. */
    public static final Credentials NONE = new Credentials(Map.of());

    /** Services a token can belong to. */
    public enum Service {
        GITHUB,
        MODRINTH,
        URL;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * One token.
     *
     * @param host only for {@link Service#URL}: the host the token belongs to
     * @param header only for {@link Service#URL}: header name (default {@code Authorization})
     * @param scheme only for {@link Service#URL}: text before the token (default {@code Bearer}, empty = none)
     */
    public record Token(
            String name,
            Service service,
            String token,
            @Nullable String host,
            String header,
            String scheme) {

        @Override
        public String toString() {
            return "Token[name=" + this.name + ", service=" + this.service + ", host=" + this.host + "]";
        }
    }

    public static final String GITHUB_HOST = URI.create(GitHubSource.API).getHost();
    public static final String MODRINTH_HOST = URI.create(ModrinthSource.API).getHost();

    static final String AUTHORIZATION = "Authorization";
    static final String BEARER = "Bearer";

    /** Token names: letters, digits, {@code _} and {@code -}. */
    public static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,32}");

    /** Header names (RFC 9110 token characters, without the rare ones). */
    public static final Pattern HEADER = Pattern.compile("[A-Za-z0-9-]{1,64}");

    final Map<String, Token> tokens;

    public Credentials(Map<String, Token> tokens) {
        this.tokens = Map.copyOf(new LinkedHashMap<>(tokens));
    }

    /** The token names, for log messages. */
    public List<String> names() {
        return this.tokens.keySet().stream().sorted().toList();
    }

    /**
     * The credential for a source.
     *
     * @param name the entry's {@code token}; {@code null} = the default of the service
     * @param url only for {@link Service#URL}: the download link (its host has to match the token)
     * @throws IllegalArgumentException if a named token is missing, belongs to another service or host
     */
    public Optional<Credential> forSource(Service service, @Nullable String name, @Nullable URI url) {
        Optional<Token> token = name == null ? defaultFor(service, url) : Optional.ofNullable(this.tokens.get(name));
        if (name != null && token.isEmpty()) throw new IllegalArgumentException("unknown token '" + name + "'");
        if (token.isEmpty()) return Optional.empty();
        Token chosen = token.get();
        if (chosen.service() != service) {
            throw new IllegalArgumentException(
                    "token '" + chosen.name() + "' is for " + chosen.service().key());
        }
        return Optional.of(credential(chosen, url));
    }

    Optional<Token> defaultFor(Service service, @Nullable URI url) {
        if (service != Service.URL) return Optional.ofNullable(this.tokens.get(service.key()));
        if (url == null || url.getHost() == null) return Optional.empty();
        String host = url.getHost().toLowerCase(Locale.ROOT);
        return this.tokens.values().stream()
                .filter(token -> token.service() == Service.URL && host.equals(token.host()))
                .findFirst();
    }

    static Credential credential(Token token, @Nullable URI url) {
        return switch (token.service()) {
            case GITHUB -> new Credential(GITHUB_HOST, AUTHORIZATION, BEARER + " " + token.token());
            // Modrinth expects the plain token
            case MODRINTH -> new Credential(MODRINTH_HOST, AUTHORIZATION, token.token());
            case URL -> {
                String host = token.host();
                if (host == null || url == null || url.getHost() == null || !host.equalsIgnoreCase(url.getHost())) {
                    throw new IllegalArgumentException(
                            "token '" + token.name() + "' belongs to host " + host + ", not to " + url);
                }
                String value = token.scheme().isEmpty() ? token.token() : token.scheme() + " " + token.token();
                yield new Credential(host, token.header(), value);
            }
        };
    }
}
