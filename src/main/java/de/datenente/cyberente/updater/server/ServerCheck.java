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

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * What {@code /cyberente update server check} found (ADR-034).
 *
 * @param jar the running launcher jar; {@code null} if it was not found (then only a manual update is possible)
 * @param channels the channels offered ({@code server.preReleases})
 * @param runningChannel the channel of the running build, if the API lists it
 * @param newestSame the newest build of the running Minecraft version in {@code channels}, if any
 * @param newer the newer Minecraft versions, newest first
 */
public record ServerCheck(
        ServerPlatform platform,
        @Nullable Path jar,
        Set<ServerChannel> channels,
        @Nullable ServerChannel runningChannel,
        @Nullable ServerBuild newestSame,
        List<Offer> newer,
        Instant time) {

    /**
     * A newer Minecraft version.
     *
     * @param build its newest build in the offered channels; {@code null} = only builds in other channels
     */
    public record Offer(String version, @Nullable ServerBuild build) {}

    public ServerCheck {
        channels = Set.copyOf(channels);
        newer = List.copyOf(newer);
    }

    /** True if a newer build of the running Minecraft version can be installed (unknown build: any build). */
    public boolean patchAvailable() {
        if (this.newestSame == null) return false;
        Integer running = this.platform.build();
        return running == null || this.newestSame.id() > running;
    }

    /** The newer versions that have a build in the offered channels (for tab completion). */
    public List<String> installableVersions() {
        return this.newer.stream()
                .filter(offer -> offer.build() != null)
                .map(Offer::version)
                .toList();
    }
}
