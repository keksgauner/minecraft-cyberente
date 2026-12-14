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
package de.datenente.cyberente.configuration;

import de.datenente.cyberente.configuration.mappings.UpdaterObject;
import de.datenente.cyberente.updater.AutoUpdate;
import de.datenente.cyberente.updater.GitHubSource;
import de.datenente.cyberente.updater.PluginEntry;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * {@code plugins/CyberEnte/updater.json}: other plugins and the resource pack for the updater (ADR-026). Read on
 * start; broken entries are logged and skipped.
 */
public class UpdaterConfig extends JsonDocument<UpdaterObject> {

    public static final String FILE_NAME = "updater.json";

    public UpdaterConfig(Logger pluginLogger, Path dataDirectory) {
        super(pluginLogger, dataDirectory, UpdaterObject.class, FILE_NAME);
    }

    @Override
    public void loadContent() {
        // Default values are set in UpdaterObject. Save once so keys added in newer versions show up.
        if (this.getStorage() != null) this.save();
    }

    /** OPs get update notices on join. */
    public boolean isNotify() {
        return this.getStorage().isNotify();
    }

    /** {@code autoInstall} and {@code checkIntervalHours}; a negative interval means "only on start" (logged). */
    public AutoUpdate getAutoUpdate() {
        UpdaterObject storage = this.getStorage();
        List<String> keys = storage.getAutoInstall();
        int hours = storage.getCheckIntervalHours();
        if (hours < 0) {
            this.getPluginLogger()
                    .warning("checkIntervalHours " + hours + " in " + FILE_NAME
                            + " is negative, checking only on start");
            hours = 0;
        }
        return AutoUpdate.of(keys == null ? List.of() : keys, Duration.ofHours(hours));
    }

    /** The usable entries of {@code plugins}; broken ones are logged and skipped. */
    public List<PluginEntry> getPluginEntries() {
        List<UpdaterObject.PluginOptions> plugins = this.getStorage().getPlugins();
        List<PluginEntry> entries = new ArrayList<>();
        if (plugins == null) return entries;
        for (UpdaterObject.PluginOptions options : plugins) {
            if (options == null) continue;
            try {
                entries.add(PluginEntry.of(
                        options.getPlugin(),
                        options.getSource(),
                        options.getProject(),
                        options.getRepo(),
                        options.getAsset(),
                        options.getLoaders(),
                        options.getVersionTypes(),
                        options.getInstall(),
                        options.getPage()));
            } catch (IllegalArgumentException ex) {
                this.getPluginLogger()
                        .warning("Skipping plugin entry '" + options.getPlugin() + "' in " + FILE_NAME + ": "
                                + ex.getMessage());
            }
        }
        return entries;
    }

    /** {@code resourcePack}; unusable values fall back to the defaults (logged). */
    public ResourcePackSettings getResourcePackSettings() {
        UpdaterObject.ResourcePackOptions defaults = new UpdaterObject.ResourcePackOptions();
        UpdaterObject.ResourcePackOptions options = this.getStorage().getResourcePack();
        // "resourcePack": null in the file -> defaults
        if (options == null) options = defaults;
        boolean enabled = options.isEnabled();
        String repository = options.getRepo();
        if (repository == null || !GitHubSource.REPOSITORY.matcher(repository).matches()) {
            this.getPluginLogger().warning("resourcePack.repo in " + FILE_NAME + " is invalid, using the default");
            repository = defaults.getRepo();
        }
        String java = options.getJava();
        ResourcePackSettings.JavaDelivery delivery = ResourcePackSettings.JavaDelivery.parse(java)
                .orElseGet(() -> {
                    this.getPluginLogger()
                            .warning("resourcePack.java '" + java + "' in " + FILE_NAME + " is unknown, using join");
                    return ResourcePackSettings.JavaDelivery.JOIN;
                });
        return new ResourcePackSettings(
                enabled, repository, delivery, options.isRequired(), geyserFolder(options.getGeyserFolder(), defaults));
    }

    Path geyserFolder(String folder, UpdaterObject.ResourcePackOptions defaults) {
        try {
            if (folder != null && !folder.isBlank()) return Path.of(folder);
        } catch (InvalidPathException ex) {
            this.getPluginLogger()
                    .warning("resourcePack.geyserFolder in " + FILE_NAME + " is invalid, using the default");
        }
        return Path.of(defaults.getGeyserFolder());
    }
}
