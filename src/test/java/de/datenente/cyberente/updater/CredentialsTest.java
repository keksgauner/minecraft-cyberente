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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CredentialsTest {

    static final URI FILE = URI.create("https://downloads.example.org/plugin/Example.jar");

    static Credentials credentials() {
        return new Credentials(Map.of(
                "github",
                new Credentials.Token("github", Credentials.Service.GITHUB, "ghp1", null, "", ""),
                "work",
                new Credentials.Token("work", Credentials.Service.GITHUB, "ghp2", null, "", ""),
                "site",
                new Credentials.Token(
                        "site", Credentials.Service.URL, "abc", "downloads.example.org", "X-Api-Key", "")));
    }

    @Test
    void defaultAndNamedGithubToken() {
        Credentials credentials = credentials();
        Credential standard =
                credentials.forSource(Credentials.Service.GITHUB, null, null).orElseThrow();
        assertEquals(new Credential("api.github.com", "Authorization", "Bearer ghp1"), standard);
        assertEquals(
                "Bearer ghp2",
                credentials
                        .forSource(Credentials.Service.GITHUB, "work", null)
                        .orElseThrow()
                        .value());
        assertEquals(Optional.empty(), credentials.forSource(Credentials.Service.MODRINTH, null, null));
    }

    @Test
    void urlTokenOnlyForItsHost() {
        Credentials credentials = credentials();
        assertEquals(
                new Credential("downloads.example.org", "X-Api-Key", "abc"),
                credentials.forSource(Credentials.Service.URL, null, FILE).orElseThrow());
        assertEquals(
                Optional.empty(),
                credentials.forSource(Credentials.Service.URL, null, URI.create("https://other.example.org/x.jar")));
        assertThrows(
                IllegalArgumentException.class,
                () -> credentials.forSource(
                        Credentials.Service.URL, "site", URI.create("https://other.example.org/x.jar")));
    }

    @Test
    void wrongOrMissingNamedToken() {
        Credentials credentials = credentials();
        assertThrows(
                IllegalArgumentException.class,
                () -> credentials.forSource(Credentials.Service.GITHUB, "missing", null));
        assertThrows(
                IllegalArgumentException.class,
                () -> credentials.forSource(Credentials.Service.MODRINTH, "work", null));
    }

    @Test
    void credentialOnlyOverHttpsToItsHost() {
        Credential credential = new Credential("API.github.com", "Authorization", "Bearer x");
        assertTrue(credential.appliesTo(URI.create("https://api.github.com/repos/a/b")));
        assertFalse(credential.appliesTo(URI.create("http://api.github.com/repos/a/b")));
        assertFalse(credential.appliesTo(URI.create("https://objects.githubusercontent.com/file")));
        assertFalse(credential.appliesTo(URI.create("https://api.github.com.evil.example/x")));
    }

    @Test
    void secretsAreNotPrinted() {
        assertFalse(new Credential("api.github.com", "Authorization", "Bearer secret")
                .toString()
                .contains("secret"));
        assertFalse(new Credentials.Token("github", Credentials.Service.GITHUB, "secret", null, "", "")
                .toString()
                .contains("secret"));
    }
}
