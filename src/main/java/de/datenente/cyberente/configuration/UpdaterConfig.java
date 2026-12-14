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
import de.datenente.cyberente.updater.GitHubSource;
import de.datenente.cyberente.updater.PluginEntry;
import de.datenente.cyberente.updater.UpdaterSettings;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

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

    /** {@code enabled}: the whole updater (default false). */
    public boolean isEnabled() {
        return this.getStorage().isEnabled();
    }

    /** The switches at the top of the file. */
    public UpdaterSettings getSettings() {
        return new UpdaterSettings(isEnabled(), isNotify(), isCheckOnStart(), getCheckInterval());
    }

    /** {@code checkOnStart}: check on the plugin start. */
    public boolean isCheckOnStart() {
        return this.getStorage().isCheckOnStart();
    }

    /** {@code checkIntervalMinutes}; zero (and, logged, negative values) = no periodic check. */
    public Duration getCheckInterval() {
        int minutes = this.getStorage().getCheckIntervalMinutes();
        if (minutes < 0) {
            this.getPluginLogger()
                    .warning(
                            "checkIntervalMinutes " + minutes + " in " + FILE_NAME + " is negative, no periodic check");
            return Duration.ZERO;
        }
        return Duration.ofMinutes(minutes);
    }

    /** The usable entries of {@code cyberente} (CyberEnte, CyberEnte-Extended). */
    public List<PluginEntry> getOwnEntries() {
        return entries(this.getStorage().getCyberente(), "cyberente");
    }

    /** The usable entries of {@code plugins}; broken ones are logged and skipped. */
    public List<PluginEntry> getPluginEntries() {
        return entries(this.getStorage().getPlugins(), "plugins");
    }

    List<PluginEntry> entries(@Nullable List<UpdaterObject.PluginOptions> group, String groupName) {
        List<PluginEntry> entries = new ArrayList<>();
        if (group == null) return entries;
        for (UpdaterObject.PluginOptions options : group) {
            // "enabled": false = ignored
            if (options == null || Boolean.FALSE.equals(options.getEnabled())) continue;
            try {
                entries.add(PluginEntry.of(
                        options.getPlugin(),
                        options.getSource(),
                        options.getProject(),
                        options.getRepo(),
                        options.getAsset(),
                        options.getLoaders(),
                        options.getVersionTypes(),
                        options.getAutoUpdate(),
                        options.getPage(),
                        options.getFileName(),
                        new PluginEntry.Access(
                                options.getUseSecret(),
                                options.getSecretKey(),
                                options.getUrl(),
                                options.getChecksumUrl(),
                                options.getChecksum(),
                                options.getRequireChecksum())));
            } catch (IllegalArgumentException ex) {
                this.getPluginLogger()
                        .warning("Skipping entry '" + options.getPlugin() + "' of " + groupName + " in " + FILE_NAME
                                + ": " + ex.getMessage());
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
        String repository = options.getRepo();
        if (repository == null || !GitHubSource.REPOSITORY.matcher(repository).matches()) {
            this.getPluginLogger().warning("resourcePack.repo in " + FILE_NAME + " is invalid, using the default");
            repository = defaults.getRepo();
        }
        UpdaterObject.JavaOptions java = options.getJava() == null ? defaults.getJava() : options.getJava();
        UpdaterObject.BedrockOptions bedrock =
                options.getBedrock() == null ? defaults.getBedrock() : options.getBedrock();
        return new ResourcePackSettings(
                options.isEnabled(),
                repository,
                new ResourcePackSettings.Java(
                        java.isEnabled(),
                        java.isAutoUpdate(),
                        java.isRequired(),
                        java.getPrompt() == null ? List.of() : java.getPrompt()),
                new ResourcePackSettings.Bedrock(
                        bedrock.isEnabled(),
                        bedrock.isAutoUpdate(),
                        geyserFolder(bedrock.getGeyserFolder(), defaults.getBedrock())));
    }

    Path geyserFolder(@Nullable String folder, UpdaterObject.BedrockOptions defaults) {
        try {
            if (folder != null && !folder.isBlank()) return Path.of(folder);
        } catch (InvalidPathException ex) {
            this.getPluginLogger()
                    .warning("resourcePack.bedrock.geyserFolder in " + FILE_NAME + " is invalid, using the default");
        }
        return Path.of(defaults.getGeyserFolder());
    }
}
