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

import de.datenente.cyberente.updater.UpdateTargets;
import de.datenente.cyberente.updater.Version;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.jspecify.annotations.Nullable;

/**
 * The oldest CyberEnte-Extended this plugin works with. Paper only knows that Extended is required, not which
 * version, so the version is checked at startup. A too old Extended only gives a warning: the plugin stays on, so the
 * updater can install the new Extended.
 */
public final class ExtendedVersion {

    /** 3.0.2 ships HikariCP for the database connection pool. */
    public static final Version MINIMUM = Version.of(3, 0, 2);

    private ExtendedVersion() {}

    /** Logs a warning if the loaded Extended is older than {@link #MINIMUM}. */
    public static void check(Logger logger, PluginManager pluginManager) {
        Plugin extended = pluginManager.getPlugin(UpdateTargets.EXTENDED_NAME);
        String installed = extended == null ? null : extended.getPluginMeta().getVersion();
        if (!isTooOld(installed)) return;
        logger.warning(UpdateTargets.EXTENDED_NAME + " " + installed + " is older than the required " + MINIMUM
                + ". Update it with /cyberente update install cyberente-extended and restart the server.");
    }

    /** True if {@code installed} is a version older than {@link #MINIMUM}; unreadable versions are not judged. */
    static boolean isTooOld(@Nullable String installed) {
        Optional<Version> version = Version.parse(installed);
        return version.isPresent() && MINIMUM.isNewerThan(version.get());
    }
}
