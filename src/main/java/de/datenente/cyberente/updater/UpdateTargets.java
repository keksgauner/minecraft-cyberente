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
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

/**
 * Builds the plugin targets from the running server (composition helper): CyberEnte, CyberEnte-Extended and the
 * installed plugins from {@code updater.json}. Plugins that are not installed are skipped.
 */
public final class UpdateTargets {

    public static final String PLUGIN_REPOSITORY = "keksgauner/minecraft-cyberente";
    public static final String PLUGIN_ASSET = "CyberEnte-paper.jar";

    public static final String EXTENDED_NAME = "CyberEnte-Extended";
    public static final String EXTENDED_REPOSITORY = "keksgauner/minecraft-cyberente-extended";
    public static final String EXTENDED_ASSET = "CyberEnte-Extended-paper.jar";

    final Logger logger;
    final PluginManager plugins;
    final UpdateHttp http;
    final FileInstaller installer;
    final Path updateFolder;

    public UpdateTargets(
            Logger logger, PluginManager plugins, UpdateHttp http, FileInstaller installer, Path updateFolder) {
        this.logger = logger;
        this.plugins = plugins;
        this.http = http;
        this.installer = installer;
        this.updateFolder = updateFolder;
    }

    /**
     * CyberEnte and, if installed, CyberEnte-Extended over their GitHub releases (strict versions).
     *
     * @param pluginJar CyberEnte's jar ({@code JavaPlugin#getFile()} is only visible to the plugin itself)
     * @param autoPlugin {@code cyberente.autoInstall}
     * @param autoExtended {@code extended.autoInstall}
     */
    public List<UpdateTarget> own(Plugin plugin, Path pluginJar, boolean autoPlugin, boolean autoExtended) {
        List<UpdateTarget> targets = new ArrayList<>();
        targets.add(github(plugin, pluginJar, PLUGIN_REPOSITORY, PLUGIN_ASSET, autoPlugin));
        Plugin extended = this.plugins.getPlugin(EXTENDED_NAME);
        if (extended == null) {
            this.logger.warning("Updater: " + EXTENDED_NAME + " not found, it is not updated");
        } else {
            jarOf(extended)
                    .ifPresent(jar ->
                            targets.add(github(extended, jar, EXTENDED_REPOSITORY, EXTENDED_ASSET, autoExtended)));
        }
        return targets;
    }

    PluginTarget github(Plugin plugin, Path jar, String repository, String asset, boolean autoInstall) {
        String text = plugin.getPluginMeta().getVersion();
        Optional<Version> version = Version.parse(text);
        if (version.isEmpty()) {
            this.logger.warning("Updater: version '" + text + "' of " + plugin.getName() + " is not readable, "
                    + "updates are only reported");
        }
        UpdateSource source = new GitHubSource(this.http, repository, List.of(asset));
        return new PluginTarget(
                plugin.getName(),
                Installed.plugin(text, version.orElse(null)),
                source,
                true,
                autoInstall,
                jar,
                this.updateFolder,
                this.installer);
    }

    /**
     * The installed plugins from {@code updater.json} (loose versions).
     *
     * @param skip names already handled (CyberEnte, CyberEnte-Extended)
     * @param gameVersion the running Minecraft version for Modrinth
     */
    public List<UpdateTarget> others(List<PluginEntry> entries, Set<String> skip, String gameVersion) {
        List<UpdateTarget> targets = new ArrayList<>();
        for (PluginEntry entry : entries) {
            Plugin plugin = this.plugins.getPlugin(entry.plugin());
            if (plugin == null || skip.contains(plugin.getName())) continue;
            Optional<Path> jar = jarOf(plugin);
            if (jar.isEmpty()) continue;
            String text = plugin.getPluginMeta().getVersion();
            UpdateSource source = entry.createSource(this.http, gameVersion);
            targets.add(new PluginTarget(
                    plugin.getName(),
                    Installed.plugin(text, Version.parseLoose(text).orElse(null)),
                    source,
                    entry.install(),
                    entry.autoInstall(),
                    jar.get(),
                    this.updateFolder,
                    this.installer));
        }
        return targets;
    }

    /** The jar another plugin was loaded from, found through the code source of its main class. */
    Optional<Path> jarOf(Plugin plugin) {
        CodeSource source = plugin.getClass().getProtectionDomain().getCodeSource();
        if (source == null || source.getLocation() == null) {
            this.logger.warning("Updater: jar of " + plugin.getName() + " not found, it is not updated");
            return Optional.empty();
        }
        try {
            return Optional.of(Path.of(source.getLocation().toURI()));
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException ex) {
            this.logger.warning(
                    "Updater: jar of " + plugin.getName() + " not usable (" + ex.getMessage() + "), skipped");
            return Optional.empty();
        }
    }
}
