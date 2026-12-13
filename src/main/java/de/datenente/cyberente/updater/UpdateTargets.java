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

import java.net.URISyntaxException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

/** The plugins the updater looks after: CyberEnte itself and, if installed, CyberEnte-Extended. */
public final class UpdateTargets {

    public static final String PLUGIN_REPOSITORY = "keksgauner/minecraft-cyberente";
    public static final String PLUGIN_ASSET = "CyberEnte-paper.jar";

    public static final String EXTENDED_NAME = "CyberEnte-Extended";
    public static final String EXTENDED_REPOSITORY = "keksgauner/minecraft-cyberente-extended";
    public static final String EXTENDED_ASSET = "CyberEnte-Extended-paper.jar";

    private UpdateTargets() {}

    /**
     * @param plugin CyberEnte
     * @param pluginJar its jar ({@code JavaPlugin#getFile()} is only visible to the plugin itself)
     */
    public static List<UpdateTarget> of(Plugin plugin, Path pluginJar, PluginManager plugins, Logger logger) {
        List<UpdateTarget> targets = new ArrayList<>();
        target(plugin, pluginJar, PLUGIN_REPOSITORY, PLUGIN_ASSET, logger).ifPresent(targets::add);
        Plugin extended = plugins.getPlugin(EXTENDED_NAME);
        if (extended == null) {
            logger.warning("Updater: " + EXTENDED_NAME + " not found, it is not updated");
        } else {
            jarOf(extended, logger)
                    .flatMap(jar -> target(extended, jar, EXTENDED_REPOSITORY, EXTENDED_ASSET, logger))
                    .ifPresent(targets::add);
        }
        return List.copyOf(targets);
    }

    static Optional<UpdateTarget> target(Plugin plugin, Path jar, String repository, String asset, Logger logger) {
        String version = plugin.getPluginMeta().getVersion();
        Optional<Version> current = Version.parse(version);
        if (current.isEmpty()) {
            logger.warning("Updater: version '" + version + "' of " + plugin.getName() + " is not readable, skipped");
            return Optional.empty();
        }
        return Optional.of(new UpdateTarget(plugin.getName(), repository, asset, current.get(), jar));
    }

    /** The jar another plugin was loaded from, found through the code source of its main class. */
    static Optional<Path> jarOf(Plugin plugin, Logger logger) {
        CodeSource source = plugin.getClass().getProtectionDomain().getCodeSource();
        if (source == null || source.getLocation() == null) {
            logger.warning("Updater: jar of " + plugin.getName() + " not found, it is not updated");
            return Optional.empty();
        }
        try {
            return Optional.of(Path.of(source.getLocation().toURI()));
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException ex) {
            logger.warning("Updater: jar of " + plugin.getName() + " not usable (" + ex.getMessage() + "), skipped");
            return Optional.empty();
        }
    }
}
