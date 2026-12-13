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
import java.util.ArrayList;
import java.util.List;

/** Test data: releases like the release workflow creates them. */
final class Releases {

    static final String JAR = "CyberEnte-paper.jar";
    static final String BASE = "https://github.com/keksgauner/minecraft-cyberente/releases";

    private Releases() {}

    static Release stable(String tag) {
        return release(tag, false, false, JAR, Checksums.FILE_NAME);
    }

    static Release release(String tag, boolean draft, boolean prerelease, String... assetNames) {
        List<Release.Asset> assets = new ArrayList<>();
        for (String name : assetNames) {
            assets.add(new Release.Asset(name, asset(tag, name), 1L));
        }
        return new Release(tag, draft, prerelease, URI.create(BASE + "/tag/" + tag), assets);
    }

    static URI asset(String tag, String name) {
        return URI.create(BASE + "/download/" + tag + "/" + name);
    }
}
