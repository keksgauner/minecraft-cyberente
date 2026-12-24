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
import de.datenente.cyberente.restart.AutoRestartSettings;
import de.datenente.cyberente.restart.Countdown;
import de.datenente.cyberente.updater.GitHubSource;
import de.datenente.cyberente.updater.PluginEntry;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/** Turns the content of {@code updater.json} into settings; unusable values are logged and get their default. */
final class UpdaterReader {

    final Logger logger;

    UpdaterReader(Logger logger) {
        this.logger = logger;
    }

    /** {@code autoRestart}; an unusable countdown length or empty delay falls back to the default (logged). */
    AutoRestartSettings autoRestart(UpdaterObject storage) {
        UpdaterObject.AutoRestartOptions options = storage.getAutoRestart();
        if (options == null) return AutoRestartSettings.OFF;
        int seconds = options.getCountdownSeconds();
        if (seconds < Countdown.MIN_SECONDS || seconds > Countdown.MAX_SECONDS) {
            this.logger.warning("autoRestart.countdownSeconds in " + UpdaterConfig.FILE_NAME + " is out of range ("
                    + Countdown.MIN_SECONDS + "-" + Countdown.MAX_SECONDS + "), using "
                    + AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS);
            seconds = AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS;
        }
        int emptyDelay = options.getEmptyDelaySeconds();
        if (emptyDelay < 0 || emptyDelay > Countdown.MAX_SECONDS) {
            this.logger.warning("autoRestart.emptyDelaySeconds in " + UpdaterConfig.FILE_NAME + " is out of range (0-"
                    + Countdown.MAX_SECONDS + "), using " + AutoRestartSettings.DEFAULT_EMPTY_DELAY_SECONDS);
            emptyDelay = AutoRestartSettings.DEFAULT_EMPTY_DELAY_SECONDS;
        }
        return new AutoRestartSettings(options.isEmptyServer(), options.isCountdown(), seconds, emptyDelay);
    }

    /** {@code backupRetentionDays}; zero = never delete, negative values fall back to the default (logged). */
    Duration backupRetention(UpdaterObject storage) {
        int days = storage.getBackupRetentionDays();
        if (days < 0) {
            this.logger.warning("backupRetentionDays " + days + " in " + UpdaterConfig.FILE_NAME
                    + " is negative, using " + UpdaterObject.DEFAULT_BACKUP_RETENTION_DAYS);
            days = UpdaterObject.DEFAULT_BACKUP_RETENTION_DAYS;
        }
        return Duration.ofDays(days);
    }

    /** {@code checkIntervalMinutes}; zero (and, logged, negative values) = no periodic check. */
    Duration checkInterval(UpdaterObject storage) {
        int minutes = storage.getCheckIntervalMinutes();
        if (minutes < 0) {
            this.logger.warning("checkIntervalMinutes " + minutes + " in " + UpdaterConfig.FILE_NAME
                    + " is negative, no periodic check");
            return Duration.ZERO;
        }
        return Duration.ofMinutes(minutes);
    }

    List<PluginEntry> entries(@Nullable List<UpdaterObject.PluginOptions> group, String groupName) {
        List<PluginEntry> entries = new ArrayList<>();
        if (group == null) return entries;
        for (UpdaterObject.PluginOptions options : group) {
            // "notify": false = ignored
            if (options == null || Boolean.FALSE.equals(options.getNotify())) continue;
            try {
                PluginEntry entry = PluginEntry.of(
                        options.getPlugin(),
                        options.getSource(),
                        options.getProject(),
                        options.getRepo(),
                        options.getAsset(),
                        options.getLoaders(),
                        options.getVersionTypes(),
                        options.getAutoUpdate(),
                        options.getPreReleases(),
                        options.getMajorUpdates(),
                        options.getPage(),
                        options.getFileName(),
                        new PluginEntry.Access(
                                options.getUseSecret(),
                                options.getSecretKey(),
                                options.getUrl(),
                                options.getChecksumUrl(),
                                options.getChecksum(),
                                options.getRequireChecksum()));
                // missing = false (User, 2026-12-16)
                entries.add(entry.withInstallMissing(Boolean.TRUE.equals(options.getInstallMissing())));
            } catch (IllegalArgumentException ex) {
                this.logger.warning("Skipping entry '" + options.getPlugin() + "' of " + groupName + " in "
                        + UpdaterConfig.FILE_NAME + ": " + ex.getMessage());
            }
        }
        return entries;
    }

    /** {@code resourcePack}; unusable values fall back to the defaults (logged). */
    ResourcePackSettings resourcePack(UpdaterObject storage) {
        UpdaterObject.ResourcePackOptions defaults = new UpdaterObject.ResourcePackOptions();
        UpdaterObject.ResourcePackOptions options = storage.getResourcePack();
        // "resourcePack": null in the file -> defaults
        if (options == null) options = defaults;
        String repository = options.getRepo();
        if (repository == null || !GitHubSource.REPOSITORY.matcher(repository).matches()) {
            this.logger.warning("resourcePack.repo in " + UpdaterConfig.FILE_NAME + " is invalid, using the default");
            repository = defaults.getRepo();
        }
        UpdaterObject.JavaOptions java = options.getJava() == null ? defaults.getJava() : options.getJava();
        UpdaterObject.BedrockOptions bedrock =
                options.getBedrock() == null ? defaults.getBedrock() : options.getBedrock();
        return new ResourcePackSettings(
                options.isNotify(),
                repository,
                packPreReleases(options.getPreReleases()),
                options.isMajorUpdates(),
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

    /** {@code server.preReleases}; unknown kinds are logged and only stable builds are offered. */
    PreReleases serverPreReleases(UpdaterObject storage) {
        UpdaterObject.ServerOptions server = storage.getServer();
        try {
            return PreReleases.of(server == null ? null : server.getPreReleases());
        } catch (IllegalArgumentException ex) {
            this.logger.warning("server.preReleases in " + UpdaterConfig.FILE_NAME + ": " + ex.getMessage());
            return PreReleases.NONE;
        }
    }

    /** {@code resourcePack.preReleases}; unknown kinds are logged and the pack gets stable releases only. */
    PreReleases packPreReleases(@Nullable List<String> names) {
        try {
            return PreReleases.of(names);
        } catch (IllegalArgumentException ex) {
            this.logger.warning("resourcePack.preReleases in " + UpdaterConfig.FILE_NAME + ": " + ex.getMessage());
            return PreReleases.NONE;
        }
    }

    Path geyserFolder(@Nullable String folder, UpdaterObject.BedrockOptions defaults) {
        try {
            if (folder != null && !folder.isBlank()) return Path.of(folder);
        } catch (InvalidPathException ex) {
            this.logger.warning("resourcePack.bedrock.geyserFolder in " + UpdaterConfig.FILE_NAME
                    + " is invalid, using the default");
        }
        return Path.of(defaults.getGeyserFolder());
    }
}
