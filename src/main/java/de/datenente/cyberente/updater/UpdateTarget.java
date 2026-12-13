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
import java.nio.file.Path;

/**
 * A plugin the updater keeps up to date.
 *
 * @param name plugin name for messages and logs
 * @param repository GitHub repository {@code owner/name} whose releases are checked
 * @param assetName release file with the plugin jar
 * @param current the running version
 * @param jar the running jar; the update gets its file name
 */
public record UpdateTarget(String name, String repository, String assetName, Version current, Path jar) {

    static final String API = "https://api.github.com/repos/";

    /** Releases per request; enough to find the newest of the current and the next major version. */
    static final int RELEASES_PER_PAGE = 30;

    public URI releasesUri() {
        return URI.create(API + this.repository + "/releases?per_page=" + RELEASES_PER_PAGE);
    }
}
