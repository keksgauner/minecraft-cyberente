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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * {@link UpdateHttp} with the JDK client: HTTPS only on every hop (GitHub redirects asset downloads to its storage
 * host), redirects followed by hand so a secret from {@code updater.secrets} only reaches its own host (ADR-028), a
 * generic user agent without personal data, timeouts and a size limit.
 */
public final class JavaUpdateHttp implements UpdateHttp {

    /**
     * Names the software and where to reach its authors (the PaperMC download API requires a contact link); no
     * data of the server or its admin.
     */
    static final String USER_AGENT = "CyberEnte-Updater (+https://github.com/keksgauner/minecraft-cyberente)";
    /** The GitHub API gets its own media type and API version; other hosts only the user agent. */
    static final String GITHUB_API_HOST = URI.create(GitHubSource.API).getHost();

    static final String ACCEPT = "application/vnd.github+json";
    static final String API_VERSION_HEADER = "X-GitHub-Api-Version";
    static final String API_VERSION = "2022-11-28";
    static final String HTTPS = "https";

    static final String GET = "GET";
    static final String HEAD = "HEAD";
    static final String LOCATION = "Location";
    static final String ETAG = "ETag";
    static final String LAST_MODIFIED = "Last-Modified";

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    /** Whole request including the body; the Extended jar has about 25 MB. */
    static final Duration REQUEST_TIMEOUT = Duration.ofMinutes(2);

    static final int STATUS_OK = 200;
    /** Redirect answers; followed by hand so a login header never leaves its host (ADR-028). */
    static final Set<Integer> REDIRECTS = Set.of(301, 302, 303, 307, 308);

    /** Redirects followed per request (GitHub: API → file host, sometimes one more). */
    static final int MAX_REDIRECTS = 5;

    static final int BUFFER_SIZE = 64 * 1024;

    final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Override
    public String text(UpdateRequest request, long maxBytes) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try (InputStream input = send(request, GET).body()) {
            copy(input, body, maxBytes);
        }
        return body.toString(StandardCharsets.UTF_8);
    }

    @Override
    public void download(UpdateRequest request, Path target, long maxBytes) throws IOException {
        try (InputStream input = send(request, GET).body();
                OutputStream output = Files.newOutputStream(target)) {
            copy(input, output, maxBytes);
        }
    }

    @Override
    public Optional<String> validator(UpdateRequest request) throws IOException {
        HttpResponse<InputStream> response = send(request, HEAD);
        response.body().close();
        Optional<String> etag = response.headers().firstValue(ETAG);
        return etag.isPresent() ? etag : response.headers().firstValue(LAST_MODIFIED);
    }

    @Override
    public void close() {
        this.client.shutdownNow();
    }

    /** Sends the request and follows redirects by hand; only HTTPS, the login header only to its own host. */
    HttpResponse<InputStream> send(UpdateRequest request, String method) throws IOException {
        URI uri = request.uri();
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            requireHttps(uri);
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                    .timeout(REQUEST_TIMEOUT)
                    .method(method, HttpRequest.BodyPublishers.noBody());
            headers(request, uri).forEach(builder::header);
            HttpResponse<InputStream> response;
            try {
                response = this.client.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while requesting " + uri, ex);
            }
            if (response.statusCode() == STATUS_OK) return response;
            response.body().close();
            Optional<String> location = response.headers().firstValue(LOCATION);
            if (!REDIRECTS.contains(response.statusCode()) || location.isEmpty()) {
                throw new IOException("HTTP " + response.statusCode() + " for " + request.uri());
            }
            uri = uri.resolve(location.get());
        }
        throw new IOException("Too many redirects for " + request.uri());
    }

    static void requireHttps(URI uri) throws IOException {
        if (uri.getScheme() == null || !HTTPS.equals(uri.getScheme().toLowerCase(Locale.ROOT))) {
            throw new IOException("Only HTTPS is allowed: " + uri.getHost());
        }
    }

    /**
     * The headers for one hop of {@code request}: the GitHub API headers only for the API host, the login header only
     * if {@code hop} is the credential's host (a redirect to a file host gets none).
     */
    static Map<String, String> headers(UpdateRequest request, URI hop) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("User-Agent", USER_AGENT);
        boolean githubApi = GITHUB_API_HOST.equalsIgnoreCase(hop.getHost());
        String accept = request.accept() != null ? request.accept() : githubApi ? ACCEPT : null;
        if (accept != null) headers.put("Accept", accept);
        if (githubApi) headers.put(API_VERSION_HEADER, API_VERSION);
        Credential credential = request.credential();
        if (credential != null && credential.appliesTo(hop)) headers.put(credential.header(), credential.value());
        return headers;
    }

    static void copy(InputStream input, OutputStream output, long maxBytes) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        long total = 0;
        for (int read = input.read(buffer); read != -1; read = input.read(buffer)) {
            total += read;
            if (total > maxBytes) throw new IOException("Response larger than " + maxBytes + " bytes");
            output.write(buffer, 0, read);
        }
    }
}
