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
 * Builds the plugin targets from the running server (composition helper): the groups {@code cyberente} and
 * {@code plugins} from {@code updater.json}. Plugins that are not installed are skipped, unless their entry has
 * {@code installMissing} ({@link MissingPluginTarget}).
 */
public final class UpdateTargets {

    public static final String PLUGIN_NAME = "CyberEnte";
    public static final String PLUGIN_REPOSITORY = "keksgauner/minecraft-cyberente";
    public static final String PLUGIN_ASSET = "CyberEnte-paper.jar";

    public static final String EXTENDED_NAME = "CyberEnte-Extended";
    public static final String EXTENDED_REPOSITORY = "keksgauner/minecraft-cyberente-extended";
    public static final String EXTENDED_ASSET = "CyberEnte-Extended-paper.jar";

    public static final String SPACE_NAME = "CyberEnte-Space";
    public static final String SPACE_REPOSITORY = "keksgauner/minecraft-cyberente-space";
    public static final String SPACE_ASSET = "CyberEnte-Space-paper.jar";

    final Logger logger;
    final PluginManager plugins;
    final UpdateHttp http;
    final FileInstaller installer;
    final Path updateFolder;
    /** Where missing plugins are installed. */
    final Path pluginsFolder;
    /** Secrets from updater.secrets. */
    final Credentials credentials;

    public UpdateTargets(
            Logger logger,
            PluginManager plugins,
            UpdateHttp http,
            FileInstaller installer,
            Path updateFolder,
            Path pluginsFolder,
            Credentials credentials) {
        this.logger = logger;
        this.pluginsFolder = pluginsFolder;
        this.credentials = credentials;
        this.plugins = plugins;
        this.http = http;
        this.installer = installer;
        this.updateFolder = updateFolder;
    }

    /**
     * The group {@code cyberente} (CyberEnte, CyberEnte-Extended, CyberEnte-Space; strict versions). An entry whose
     * plugin is not installed is skipped, it is never installed from here: CyberEnte-Space only runs on some servers.
     *
     * @param self CyberEnte itself
     * @param selfJar CyberEnte's jar ({@code JavaPlugin#getFile()} is only visible to the plugin itself)
     * @param gameVersion the running Minecraft version (for a Modrinth source)
     */
    public List<UpdateTarget> own(List<PluginEntry> entries, Plugin self, Path selfJar, String gameVersion) {
        List<UpdateTarget> targets = new ArrayList<>();
        for (PluginEntry entry : entries) {
            boolean isSelf = entry.plugin().equalsIgnoreCase(self.getName());
            Plugin plugin = isSelf ? self : this.plugins.getPlugin(entry.plugin());
            if (plugin == null) {
                this.logger.info("Updater: " + entry.plugin() + " is not installed, it is skipped");
                continue;
            }
            Optional<Path> jar = isSelf ? Optional.of(selfJar) : jarOf(plugin);
            jar.flatMap(path -> target(plugin, path, entry, true, gameVersion)).ifPresent(targets::add);
        }
        return targets;
    }

    /**
     * The installed plugins of the group {@code plugins} (loose versions) and the missing ones with
     * {@code installMissing}.
     *
     * @param skip names already handled (group {@code cyberente})
     * @param gameVersion the running Minecraft version for Modrinth
     */
    public List<UpdateTarget> others(List<PluginEntry> entries, Set<String> skip, String gameVersion) {
        List<UpdateTarget> targets = new ArrayList<>();
        for (PluginEntry entry : entries) {
            Plugin plugin = this.plugins.getPlugin(entry.plugin());
            if (plugin == null) {
                if (entry.installMissing() && !skip.contains(entry.plugin())) {
                    missing(entry, gameVersion).ifPresent(targets::add);
                }
                continue;
            }
            if (skip.contains(plugin.getName())) continue;
            jarOf(plugin)
                    .flatMap(jar -> target(plugin, jar, entry, false, gameVersion))
                    .ifPresent(targets::add);
        }
        return targets;
    }

    /**
     * One plugin target.
     *
     * @param strict versions as SemVer (own plugins) instead of only the leading numbers (other plugins)
     */
    Optional<PluginTarget> target(Plugin plugin, Path jar, PluginEntry entry, boolean strict, String gameVersion) {
        UpdateSource source;
        try {
            source = entry.createSource(this.http, gameVersion, this.credentials, jar);
        } catch (IllegalArgumentException ex) {
            // e.g. "secretKey" names a secret missing in updater.secrets
            this.logger.warning("Updater: " + entry.plugin() + " skipped: " + ex.getMessage());
            return Optional.empty();
        }
        String text = plugin.getPluginMeta().getVersion();
        Optional<Version> version = strict ? Version.parse(text) : Version.parseLoose(text);
        if (strict && version.isEmpty()) {
            this.logger.warning("Updater: version '" + text + "' of " + plugin.getName() + " is not readable, "
                    + "updates are only reported");
        }
        return Optional.of(new PluginTarget(
                plugin.getName(),
                Installed.plugin(text, version.orElse(null), entry.majorUpdates()),
                source,
                entry.autoUpdate(),
                entry.fileName(),
                jar,
                this.updateFolder,
                this.installer,
                entry.requireChecksum()));
    }

    /** A plugin that is not on the server and is installed from its source ({@code installMissing}). */
    Optional<MissingPluginTarget> missing(PluginEntry entry, String gameVersion) {
        UpdateSource source;
        try {
            source = entry.createSource(this.http, gameVersion, this.credentials, null);
        } catch (IllegalArgumentException ex) {
            this.logger.warning("Updater: " + entry.plugin() + " skipped: " + ex.getMessage());
            return Optional.empty();
        }
        return Optional.of(new MissingPluginTarget(
                entry.plugin(),
                source,
                entry.autoUpdate(),
                entry.fileName(),
                this.pluginsFolder,
                this.installer,
                entry.requireChecksum()));
    }

    /** The jar another plugin was loaded from, found through the code source of its main class. */
    Optional<Path> jarOf(Plugin plugin) {
        Optional<Path> jar = jarPath(plugin);
        if (jar.isEmpty()) {
            this.logger.warning("Updater: jar of " + plugin.getName() + " not found or not usable, it is not updated");
        }
        return jar;
    }

    /** The jar a plugin was loaded from, without logging; empty if it is not known. */
    public static Optional<Path> jarPath(Plugin plugin) {
        CodeSource source = plugin.getClass().getProtectionDomain().getCodeSource();
        if (source == null || source.getLocation() == null) return Optional.empty();
        try {
            return Optional.of(Path.of(source.getLocation().toURI()));
        } catch (URISyntaxException | IllegalArgumentException | FileSystemNotFoundException ex) {
            return Optional.empty();
        }
    }
}
