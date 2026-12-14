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
import org.jspecify.annotations.Nullable;

/**
 * One GET request of the updater.
 *
 * @param uri HTTPS address
 * @param credential login header, sent only to its own host (ADR-028); {@code null} = anonymous
 * @param accept {@code Accept} header; {@code null} = default (JSON for the GitHub API, none elsewhere)
 */
public record UpdateRequest(
        URI uri, @Nullable Credential credential, @Nullable String accept) {

    /** A GitHub release file over the API (private repositories): the file itself instead of its JSON. */
    public static final String OCTET_STREAM = "application/octet-stream";

    public static UpdateRequest of(URI uri) {
        return new UpdateRequest(uri, null, null);
    }

    public static UpdateRequest of(URI uri, @Nullable Credential credential) {
        return new UpdateRequest(uri, credential, null);
    }
}
