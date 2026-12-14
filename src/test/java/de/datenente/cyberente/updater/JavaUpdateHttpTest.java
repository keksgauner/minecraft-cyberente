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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JavaUpdateHttpTest {

    static final Credential TOKEN = new Credential("api.github.com", "Authorization", "Bearer secret");
    static final URI ASSET = URI.create("https://api.github.com/repos/a/b/releases/assets/1");

    @Test
    void tokenAndApiHeadersOnlyForTheApiHost() {
        UpdateRequest request = new UpdateRequest(ASSET, TOKEN, UpdateRequest.OCTET_STREAM);
        Map<String, String> api = JavaUpdateHttp.headers(request, ASSET);
        assertEquals("Bearer secret", api.get("Authorization"));
        assertEquals(UpdateRequest.OCTET_STREAM, api.get("Accept"));
        assertEquals(JavaUpdateHttp.API_VERSION, api.get(JavaUpdateHttp.API_VERSION_HEADER));

        // the redirect to the file host gets no token
        Map<String, String> storage =
                JavaUpdateHttp.headers(request, URI.create("https://objects.githubusercontent.com/x?sig=1"));
        assertFalse(storage.containsKey("Authorization"));
        assertFalse(storage.containsKey(JavaUpdateHttp.API_VERSION_HEADER));
    }

    @Test
    void anonymousApiRequestGetsJson() {
        Map<String, String> headers = JavaUpdateHttp.headers(UpdateRequest.of(ASSET), ASSET);
        assertEquals(JavaUpdateHttp.ACCEPT, headers.get("Accept"));
        assertFalse(headers.containsKey("Authorization"));
    }

    @Test
    void onlyHttps() {
        assertThrows(IOException.class, () -> JavaUpdateHttp.requireHttps(URI.create("http://example.org/x.jar")));
    }
}
