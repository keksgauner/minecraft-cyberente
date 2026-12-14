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
import java.util.Locale;

/**
 * One header that logs in at one host (ADR-028), e.g. {@code Authorization: Bearer <token>} for
 * {@code api.github.com}. Sent only over HTTPS and only to exactly this host, never along a redirect to another
 * host. {@link #toString()} hides the value: it must not end up in logs.
 *
 * @param host the only host that gets the header (lower case)
 * @param header header name, e.g. {@code Authorization}
 * @param value the secret header value
 */
public record Credential(String host, String header, String value) {

    static final String HTTPS = "https";

    public Credential {
        host = host.toLowerCase(Locale.ROOT);
    }

    /** True if a request to {@code uri} may carry the header. */
    public boolean appliesTo(URI uri) {
        return uri.getScheme() != null
                && HTTPS.equals(uri.getScheme().toLowerCase(Locale.ROOT))
                && uri.getHost() != null
                && this.host.equals(uri.getHost().toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return "Credential[host=" + this.host + ", header=" + this.header + ", value=***]";
    }
}
