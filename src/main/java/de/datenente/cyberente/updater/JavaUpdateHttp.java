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
import java.util.Locale;

/**
 * {@link UpdateHttp} with the JDK client: HTTPS only (GitHub redirects asset downloads to its storage host,
 * redirects to plain HTTP are not followed), a generic user agent without personal data, no token, timeouts and
 * a size limit.
 */
public final class JavaUpdateHttp implements UpdateHttp {

    static final String USER_AGENT = "CyberEnte-Updater";
    /** The GitHub API gets its own media type and API version; other hosts only the user agent. */
    static final String GITHUB_API_HOST = URI.create(GitHubSource.API).getHost();

    static final String ACCEPT = "application/vnd.github+json";
    static final String API_VERSION_HEADER = "X-GitHub-Api-Version";
    static final String API_VERSION = "2022-11-28";
    static final String HTTPS = "https";

    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    /** Whole request including the body; the Extended jar has about 25 MB. */
    static final Duration REQUEST_TIMEOUT = Duration.ofMinutes(2);

    static final int STATUS_OK = 200;
    static final int BUFFER_SIZE = 64 * 1024;

    final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Override
    public String text(URI uri, long maxBytes) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try (InputStream input = open(uri)) {
            copy(input, body, maxBytes);
        }
        return body.toString(StandardCharsets.UTF_8);
    }

    @Override
    public void download(URI uri, Path target, long maxBytes) throws IOException {
        try (InputStream input = open(uri);
                OutputStream output = Files.newOutputStream(target)) {
            copy(input, output, maxBytes);
        }
    }

    @Override
    public void close() {
        this.client.shutdownNow();
    }

    InputStream open(URI uri) throws IOException {
        if (uri.getScheme() == null || !HTTPS.equals(uri.getScheme().toLowerCase(Locale.ROOT))) {
            throw new IOException("Only HTTPS is allowed: " + uri);
        }
        HttpRequest.Builder builder =
                HttpRequest.newBuilder(uri).timeout(REQUEST_TIMEOUT).header("User-Agent", USER_AGENT);
        if (GITHUB_API_HOST.equalsIgnoreCase(uri.getHost())) {
            builder.header("Accept", ACCEPT).header(API_VERSION_HEADER, API_VERSION);
        }
        HttpRequest request = builder.GET().build();
        HttpResponse<InputStream> response;
        try {
            response = this.client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while requesting " + uri, ex);
        }
        if (response.statusCode() != STATUS_OK) {
            response.body().close();
            throw new IOException("HTTP " + response.statusCode() + " for " + uri);
        }
        return response.body();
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
