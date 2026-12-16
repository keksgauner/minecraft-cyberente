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

import io.papermc.paper.ServerBuildInfo;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.jspecify.annotations.Nullable;

/**
 * The running server software as the server API reports it ({@link ServerBuildInfo}): Paper or Folia, Minecraft
 * version and build number. Other brands (Purpur, Canvas …) are not supported ({@link #of} is empty); their builds
 * are not in the PaperMC download API.
 *
 * @param project the project in the PaperMC download API: {@code paper} or {@code folia}
 * @param name the brand name for messages, e.g. {@code Paper}
 * @param minecraftVersion e.g. {@code 26.3}
 * @param build the build number; {@code null} for a build without one (built locally)
 */
public record ServerPlatform(
        String project,
        String name,
        String minecraftVersion,
        @Nullable Integer build) {

    /** Brand id ({@code namespace:value}) to project in the download API. */
    static final Map<String, String> PROJECTS = Map.of("papermc:paper", "paper", "papermc:folia", "folia");

    /**
     * The platform of a brand; empty for a brand that is not Paper or Folia.
     *
     * @param brandId e.g. {@code papermc:folia}
     */
    public static Optional<ServerPlatform> of(
            String brandId, String brandName, String minecraftVersion, OptionalInt build) {
        String project = PROJECTS.get(brandId);
        if (project == null) return Optional.empty();
        Integer number = build.isPresent() ? build.getAsInt() : null;
        return Optional.of(new ServerPlatform(project, brandName, minecraftVersion, number));
    }

    /** The running server; empty if it is not Paper or Folia. */
    public static Optional<ServerPlatform> detect() {
        ServerBuildInfo info = ServerBuildInfo.buildInfo();
        return of(info.brandId().asString(), info.brandName(), info.minecraftVersionId(), info.buildNumber());
    }

    /** The brand of the running server for messages, also when it is not supported. */
    public static String brand() {
        ServerBuildInfo info = ServerBuildInfo.buildInfo();
        return info.brandName() + " " + info.minecraftVersionId();
    }

    /** The build for messages: the number or {@code ?}. */
    public String buildText() {
        return this.build == null ? "?" : String.valueOf(this.build);
    }

    /** The version of a backup copy, e.g. {@code 26.3-277}. */
    public String backupVersion() {
        return this.minecraftVersion + "-" + (this.build == null ? "unknown" : this.build);
    }
}
