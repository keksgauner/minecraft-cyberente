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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Answers from a map instead of the network; remembers the requested links. */
public final class FakeHttp implements UpdateHttp {

    final Map<URI, byte[]> answers = new HashMap<>();
    final List<URI> requests = new ArrayList<>();
    /** Every request with its credential and accept header. */
    final List<UpdateRequest> sent = new ArrayList<>();
    /** HEAD answers: ETag per URI. */
    final Map<URI, String> validators = new HashMap<>();

    public void put(URI uri, String body) {
        this.answers.put(uri, body.getBytes(StandardCharsets.UTF_8));
    }

    public void put(URI uri, byte[] body) {
        this.answers.put(uri, body);
    }

    /** The requested links, in order. */
    public List<URI> requests() {
        return this.requests;
    }

    @Override
    public String text(UpdateRequest request, long maxBytes) throws IOException {
        return new String(body(request), StandardCharsets.UTF_8);
    }

    @Override
    public void download(UpdateRequest request, Path target, long maxBytes) throws IOException {
        Files.write(target, body(request));
    }

    @Override
    public Optional<String> validator(UpdateRequest request) {
        return Optional.ofNullable(this.validators.get(request.uri()));
    }

    byte[] body(UpdateRequest request) throws IOException {
        URI uri = request.uri();
        this.sent.add(request);
        this.requests.add(uri);
        byte[] body = this.answers.get(uri);
        if (body == null) throw new IOException("HTTP 404 for " + uri);
        return body;
    }
}
