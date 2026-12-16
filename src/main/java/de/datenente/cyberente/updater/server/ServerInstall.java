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

import org.jspecify.annotations.Nullable;

/**
 * The outcome of {@code /cyberente update server install [<version> [confirm]]}.
 *
 * @param build the build it is about, if one was found
 * @param versions the known versions, for {@link Kind#UNKNOWN_VERSION}
 */
public record ServerInstall(
        Kind kind, String version, @Nullable ServerBuild build, String versions) {

    /** What happened. */
    public enum Kind {
        /** Installed; active after the next start. */
        INSTALLED,
        /** Verified, but the running jar is locked; waits as {@code <name>.new}. */
        LOCKED,
        /** The running jar already is the newest build. */
        UP_TO_DATE,
        /** Another Minecraft version: shown with a warning, installed only with {@code confirm}. */
        CONFIRM,
        /** The API does not know the version. */
        UNKNOWN_VERSION,
        /** An older Minecraft version than the running one: refused (worlds cannot go back). */
        OLDER,
        /** No build of the version in the offered channels. */
        NO_BUILD,
        /** The running jar was not found or is no Paperclip jar: only a manual update. */
        NO_JAR,
        /** The download did not match its SHA-256. */
        CHECKSUM_MISMATCH,
        /** The plugin was disabled meanwhile. */
        STOPPED
    }

    public static ServerInstall of(Kind kind, String version, @Nullable ServerBuild build) {
        return new ServerInstall(kind, version, build, "");
    }
}
