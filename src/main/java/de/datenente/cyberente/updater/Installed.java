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

import org.jspecify.annotations.Nullable;

/**
 * What is installed of a plugin or the resource pack.
 *
 * @param text the version as shown in the overview ({@code -} if nothing is installed)
 * @param version the readable version; {@code null} if unknown or not installed
 * @param compatibleMajor the major version that may be installed; {@code null} means "none" (then updates are
 *     only reported). For plugins the major of {@code version}, for the resource pack the one of CyberEnte.
 * @param majorUpdates a newer major version may be installed as well ({@code majorUpdates} of the entry)
 */
public record Installed(
        String text, @Nullable Version version, @Nullable Integer compatibleMajor, boolean majorUpdates) {

    /** Only the compatible major version is installable. */
    public Installed(String text, @Nullable Version version, @Nullable Integer compatibleMajor) {
        this(text, version, compatibleMajor, false);
    }

    /** Shown when nothing is installed yet. */
    public static final String NOTHING = "-";

    /**
     * A plugin that is not on the server ({@code installMissing}): no version to keep, so the newest version on offer
     * is installable.
     */
    public static Installed missing() {
        return new Installed(NOTHING, null, 0, true);
    }

    /** A plugin: the same major version may be installed; an unreadable version only gets notices. */
    public static Installed plugin(String text, @Nullable Version version) {
        return plugin(text, version, false);
    }

    /** A plugin; with {@code majorUpdates} a newer major version is installable too. */
    public static Installed plugin(String text, @Nullable Version version, boolean majorUpdates) {
        return new Installed(text, version, version == null ? null : version.major(), majorUpdates);
    }
}
