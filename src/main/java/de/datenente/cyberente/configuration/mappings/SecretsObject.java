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
 * {@code plugins/CyberEnte/updater.secrets}: named secrets (ADR-028), apart from {@code updater.json} so that file can be
 * shared without them. An entry in {@code updater.json} uses one with {@code "useSecret": true} and
 * {@code "secretKey": "<key>"}. A secret with an empty {@code token} is ignored, so the templates do nothing.
 */
@Getter
@Setter
public class SecretsObject {
    // Key -> secret. Copy a template, give it its own key and fill in the token
    Map<String, SecretOptions> secrets = templates();

    /** One template per service, empty and therefore ignored. */
    static Map<String, SecretOptions> templates() {
        Map<String, SecretOptions> secrets = new LinkedHashMap<>();
        secrets.put("vorlage-github", secret("github"));
        secrets.put("vorlage-modrinth", secret("modrinth"));
        SecretOptions url = secret("url");
        url.host = "";
        url.header = "Authorization";
        url.scheme = "Bearer";
        secrets.put("vorlage-url", url);
        return secrets;
    }

    static SecretOptions secret(String service) {
        SecretOptions secret = new SecretOptions();
        secret.service = service;
        secret.token = "";
        return secret;
    }

    /** One secret; {@code null} fields are left out of the file. */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class SecretOptions {
        // github | modrinth | url
        String service;
        // The secret (GitHub: fine-grained token with "Contents: read-only")
        String token;
        // url: the only host the token is sent to, without https://
        String host;
        // url: header name, default "Authorization"
        String header;
        // url: text before the token, default "Bearer"; "" = the token alone
        String scheme;
    }
}
