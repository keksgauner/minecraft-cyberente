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
package de.datenente.cyberente.configuration.mappings;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * {@code plugins/CyberEnte/updater-tokens.json}: named tokens for the updater (ADR-028), apart from {@code updater.json}
 * so that file can be shared without secrets. An empty {@code token} is ignored.
 */
@Getter
@Setter
public class UpdaterTokensObject {
    // Name -> token. "github" and "modrinth" are the defaults of their service; others are picked per entry with
    // "token": "<name>" in updater.json
    Map<String, TokenOptions> tokens = defaults();

    static Map<String, TokenOptions> defaults() {
        Map<String, TokenOptions> tokens = new LinkedHashMap<>();
        TokenOptions github = new TokenOptions();
        github.service = "github";
        github.token = "";
        tokens.put("github", github);
        return tokens;
    }

    /** One token; {@code null} fields are left out of the file. */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class TokenOptions {
        // github | modrinth | url
        String service;
        // The secret (GitHub: fine-grained token with "Contents: read")
        String token;
        // url: the host the token is sent to, e.g. downloads.example.org
        String host;
        // url: header name, default "Authorization"
        String header;
        // url: text before the token, default "Bearer"; "" = the token alone
        String scheme;
    }
}
