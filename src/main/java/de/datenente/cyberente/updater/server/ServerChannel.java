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

import de.datenente.cyberente.updater.PreReleases;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The release channel of a build in the PaperMC download API (Fill v3). {@code STABLE} and {@code RECOMMENDED} are
 * always offered; {@code BETA} and {@code ALPHA} only with those kinds in {@code server.preReleases} of
 * {@code updater.json} ({@code any} = both), see {@link #allowed}.
 */
public enum ServerChannel {
    ALPHA,
    BETA,
    STABLE,
    RECOMMENDED;

    /** The channel of the API name ({@code STABLE}, any case); empty for an unknown one. */
    public static Optional<ServerChannel> of(String name) {
        for (ServerChannel channel : values()) {
            if (channel.name().equals(name.trim().toUpperCase(Locale.ROOT))) return Optional.of(channel);
        }
        return Optional.empty();
    }

    /** True for builds PaperMC calls experimental (alpha, beta). */
    public boolean experimental() {
        return this == ALPHA || this == BETA;
    }

    /** The channels {@code preReleases} allows: stable always, beta and alpha by kind ({@code rc}/{@code snapshot} have none). */
    public static Set<ServerChannel> allowed(PreReleases preReleases) {
        Set<ServerChannel> channels = EnumSet.of(STABLE, RECOMMENDED);
        boolean any = preReleases.kinds().contains(PreReleases.Kind.ANY);
        if (any || preReleases.kinds().contains(PreReleases.Kind.BETA)) channels.add(BETA);
        if (any || preReleases.kinds().contains(PreReleases.Kind.ALPHA)) channels.add(ALPHA);
        return channels;
    }

    /** Lower case for messages, e.g. {@code stable}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
