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
package de.datenente.cyberente.updater.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.updater.FakeHttp;
import de.datenente.cyberente.updater.PreReleases;
import java.io.IOException;
import java.net.URI;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class FillApiTest {

    static final String SHA = "a".repeat(64);

    @Test
    void versionsAreNewestFirst() throws IOException {
        FakeHttp http = new FakeHttp();
        http.put(URI.create("https://fill.papermc.io/v3/projects/paper"), FillData.project("paper"));
        List<String> versions = new FillApi(http, "paper").versions();
        assertEquals(List.of("26.4", "26.4-rc-1", "26.3", "26.2", "26.2-rc-2", "1.21.11"), versions);
    }

    @Test
    void buildsWithChannelChecksumAndLink() throws IOException {
        FakeHttp http = new FakeHttp();
        http.put(
                URI.create("https://fill.papermc.io/v3/projects/folia/versions/26.3/builds"),
                FillData.builds(
                        FillData.build("folia", "26.3", 30, "STABLE", SHA),
                        FillData.build("folia", "26.3", 31, "BETA", "b".repeat(64)),
                        // no usable SHA-256: skipped
                        FillData.build("folia", "26.3", 32, "ALPHA", "kaputt"),
                        // unknown channel: skipped
                        FillData.build("folia", "26.3", 33, "NIGHTLY", SHA)));
        List<ServerBuild> builds = new FillApi(http, "folia").builds("26.3");
        assertEquals(List.of(31, 30), builds.stream().map(ServerBuild::id).toList());
        ServerBuild stable = builds.get(1);
        assertEquals(ServerChannel.STABLE, stable.channel());
        assertEquals("folia-26.3-30.jar", stable.file().name());
        assertEquals(SHA, stable.sha256().hex());
        assertEquals(
                URI.create("https://fill-data.papermc.io/v1/objects/" + SHA + "/folia-26.3-30.jar"),
                stable.file().download());
        assertEquals("26.3 Build 30", stable.text());

        assertEquals(
                30,
                FillApi.newest(builds, EnumSet.of(ServerChannel.STABLE))
                        .orElseThrow()
                        .id());
        assertEquals(
                31,
                FillApi.newest(builds, ServerChannel.allowed(PreReleases.of(PreReleases.Kind.BETA)))
                        .orElseThrow()
                        .id());
        assertTrue(FillApi.newest(builds, EnumSet.of(ServerChannel.RECOMMENDED)).isEmpty());
    }

    @Test
    void brokenAnswersAndVersionsAreRefused() {
        FakeHttp http = new FakeHttp();
        http.put(URI.create("https://fill.papermc.io/v3/projects/paper"), "{\"error\": \"nope\"}");
        FillApi api = new FillApi(http, "paper");
        assertThrows(IOException.class, api::versions);
        assertThrows(IllegalArgumentException.class, () -> api.builds("26.3/../x"));
        assertThrows(IllegalArgumentException.class, () -> new FillApi(http, "../paper"));
    }

    @Test
    void channelsFollowPreReleases() {
        assertEquals(
                EnumSet.of(ServerChannel.STABLE, ServerChannel.RECOMMENDED), ServerChannel.allowed(PreReleases.NONE));
        assertEquals(EnumSet.allOf(ServerChannel.class), ServerChannel.allowed(PreReleases.of(PreReleases.Kind.ANY)));
        assertEquals(
                EnumSet.of(ServerChannel.STABLE, ServerChannel.RECOMMENDED, ServerChannel.ALPHA),
                ServerChannel.allowed(PreReleases.of(PreReleases.Kind.ALPHA)));
        // rc and snapshot have no channel at PaperMC
        assertEquals(
                ServerChannel.allowed(PreReleases.NONE),
                ServerChannel.allowed(PreReleases.of(PreReleases.Kind.RC, PreReleases.Kind.SNAPSHOT)));
    }
}
