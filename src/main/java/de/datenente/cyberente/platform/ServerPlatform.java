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
package de.datenente.cyberente.platform;

import de.datenente.cyberente.utils.worlds.BukkitWorldUnloader;
import de.datenente.cyberente.utils.worlds.CanvasWorldUnloader;
import de.datenente.cyberente.utils.worlds.WorldUnloader;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Describes the server software the plugin runs on (Paper, Folia or Canvas). Detected once on
 * construction; Paper is the primary platform.
 */
public final class ServerPlatform {

    static final String FOLIA_CLASS = "io.papermc.paper.threadedregions.RegionizedServer";

    final boolean folia;
    /** Present on Paper and on Canvas (Folia fork with its own world unload API), empty on Folia. */
    final Optional<WorldUnloader> worldUnloader;

    public ServerPlatform(Logger logger) {
        this.folia = classExists(FOLIA_CLASS);
        this.worldUnloader = this.folia ? CanvasWorldUnloader.detect(logger) : Optional.of(new BukkitWorldUnloader());
    }

    public boolean isFolia() {
        return this.folia;
    }

    /** {@code true} on Canvas: a Folia fork that restores runtime world creation and unloading. */
    public boolean isCanvas() {
        return this.folia && this.worldUnloader.isPresent();
    }

    public String getName() {
        if (isCanvas()) return "Canvas";
        return this.folia ? "Folia" : "Paper";
    }

    /** Paper and Canvas support creating/unloading worlds at runtime, stock Folia does not. */
    public boolean supportsWorldManagement() {
        return this.worldUnloader.isPresent();
    }

    /** The platform specific unloader; only present if {@link #supportsWorldManagement()}. */
    public Optional<WorldUnloader> getWorldUnloader() {
        return this.worldUnloader;
    }

    /** Folia does not support the scoreboard API (teams, objectives). */
    public boolean supportsScoreboards() {
        return !this.folia;
    }

    /** Folia does not allow iterating all entities of a world from a single thread. */
    public boolean supportsWorldEntityIteration() {
        return !this.folia;
    }

    static boolean classExists(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException ex) {
            return false;
        }
    }
}
