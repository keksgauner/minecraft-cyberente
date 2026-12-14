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

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.Optional;

/** The HTTP calls of the updater; an interface so tests can run without network. Blocking, call async. */
public interface UpdateHttp extends AutoCloseable {

    /** The body of a GET request as UTF-8 text. */
    String text(UpdateRequest request, long maxBytes) throws IOException;

    /** Saves the body of a GET request to {@code target} (replaced if it exists). */
    void download(UpdateRequest request, Path target, long maxBytes) throws IOException;

    /**
     * {@code ETag} (or else {@code Last-Modified}) of a HEAD request: unchanged = same file as before. Empty if the
     * server sends neither.
     */
    default Optional<String> validator(UpdateRequest request) throws IOException {
        return Optional.empty();
    }

    /** Anonymous GET as UTF-8 text. */
    default String text(URI uri, long maxBytes) throws IOException {
        return text(UpdateRequest.of(uri), maxBytes);
    }

    /** Anonymous GET into a file. */
    default void download(URI uri, Path target, long maxBytes) throws IOException {
        download(UpdateRequest.of(uri), target, maxBytes);
    }

    /** Stops running requests (plugin disable); no calls afterwards. */
    @Override
    default void close() {}
}
