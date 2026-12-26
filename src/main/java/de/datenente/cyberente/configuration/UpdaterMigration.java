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
import de.datenente.cyberente.updater.UpdateTargets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Brings the content of an older {@code updater.json} to {@link UpdaterConfig#CONFIG_VERSION}. */
final class UpdaterMigration {

    /**
     * Default entries that had {@code installMissing: true} in version 8 (3.4.0) and default to false since 9 (User,
     * 2026-12-16).
     */
    static final List<String> OPTIONAL_DEFAULT_PLUGINS =
            List.of("viarewind", "interactionvisualizer", "nbtapi", "plan", "bluemap");

    /** {@code countdownSeconds} of the template up to version 6. */
    static final int OLD_DEFAULT_COUNTDOWN_SECONDS = 300;

    private UpdaterMigration() {}

    /** All steps after version {@code from}, in order. */
    static void migrate(UpdaterObject storage, int from) {
        if (from < 3) migrateToVersionThree(storage);
        if (from < 4) migrateToVersionFour(storage);
        if (from < 7) migrateToVersionSeven(storage);
        if (from < 8) migrateToVersionEight(storage);
        if (from < 9) migrateToVersionNine(storage);
        if (from < 12) migrateToVersionTwelve(storage);
    }

    /** To 12: CyberEnte-Space joins {@code cyberente}, unless the file already has an entry for it anywhere. */
    static void migrateToVersionTwelve(UpdaterObject storage) {
        if (storage.getCyberente() == null) return;
        boolean known = UpdaterConfig.allEntries(storage).stream()
                .anyMatch(options -> UpdateTargets.SPACE_NAME.equalsIgnoreCase(options.getPlugin()));
        if (known) return;
        List<UpdaterObject.PluginOptions> own = new ArrayList<>(storage.getCyberente());
        own.add(UpdaterObject.PluginOptions.space());
        storage.setCyberente(own);
    }

    /**
     * To 9: the optional plugins of the default list ({@link #OPTIONAL_DEFAULT_PLUGINS}, same plugin name in any case)
     * get {@code installMissing: false}; 3.4.0 set them to true without anyone choosing it (User, 2026-12-16). Other
     * entries stay as they are.
     */
    static void migrateToVersionNine(UpdaterObject storage) {
        if (storage.getPlugins() == null) return;
        for (UpdaterObject.PluginOptions options : storage.getPlugins()) {
            if (options == null || options.getPlugin() == null) continue;
            if (OPTIONAL_DEFAULT_PLUGINS.contains(options.getPlugin().toLowerCase(Locale.ROOT))) {
                options.setInstallMissing(false);
            }
        }
    }

    /**
     * To 8: the entries of {@code plugins} that have {@code installMissing: true} in the default list
     * ({@link UpdaterObject.PluginOptions#defaults}, same plugin name) get {@code true}, every other entry
     * {@code false} (User, 2026-12-16). A value that is already set stays.
     */
    static void migrateToVersionEight(UpdaterObject storage) {
        if (storage.getPlugins() == null) return;
        List<String> defaults = UpdaterObject.PluginOptions.defaults().stream()
                .filter(options -> Boolean.TRUE.equals(options.getInstallMissing()))
                .map(options -> options.getPlugin().toLowerCase(Locale.ROOT))
                .toList();
        for (UpdaterObject.PluginOptions options : storage.getPlugins()) {
            if (options == null || options.getInstallMissing() != null) continue;
            String plugin = options.getPlugin();
            options.setInstallMissing(plugin != null && defaults.contains(plugin.toLowerCase(Locale.ROOT)));
        }
    }

    /**
     * To 7: the countdown of the old template (300 s) becomes the new default 180 s (User, 2026-12-15); any other
     * value stays. {@code emptyDelaySeconds} comes as a missing key with its default.
     */
    static void migrateToVersionSeven(UpdaterObject storage) {
        UpdaterObject.AutoRestartOptions options = storage.getAutoRestart();
        if (options != null && options.getCountdownSeconds() == OLD_DEFAULT_COUNTDOWN_SECONDS) {
            options.setCountdownSeconds(AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS);
        }
    }

    /**
     * From 2 to 3: {@code autoRestart.enabled} + {@code when} become two switches. {@code when: empty} = only
     * {@code emptyServer}, {@code when: countdown} = {@code emptyServer} and {@code countdown}; off stays off.
     */
    static void migrateToVersionThree(UpdaterObject storage) {
        UpdaterObject.AutoRestartOptions options = storage.getAutoRestart();
        if (options == null) return;
        if (Boolean.TRUE.equals(options.getEnabled())) {
            boolean countdown = "countdown"
                    .equalsIgnoreCase(String.valueOf(options.getWhen()).trim());
            options.setEmptyServer(true);
            options.setCountdown(countdown);
        }
        options.setEnabled(null);
        options.setWhen(null);
    }

    /** From 3 to 4: {@code enabled} of the entries and of the resource pack becomes {@code notify}. */
    static void migrateToVersionFour(UpdaterObject storage) {
        for (UpdaterObject.PluginOptions options : UpdaterConfig.allEntries(storage)) {
            if (options.getEnabled() != null) {
                if (options.getNotify() == null) options.setNotify(options.getEnabled());
                options.setEnabled(null);
            }
        }
        UpdaterObject.ResourcePackOptions pack = storage.getResourcePack();
        if (pack != null && pack.getEnabled() != null) {
            pack.setNotify(pack.getEnabled());
            pack.setEnabled(null);
        }
    }

    /**
     * Writes every missing switch with its default, so the file shows all of them at every entry; set values stay.
     * Sections missing as a whole are added with their defaults.
     */
    static void fillDefaults(UpdaterObject storage) {
        for (UpdaterObject.PluginOptions options : UpdaterConfig.allEntries(storage)) options.fillDefaults();
        if (storage.getPlugins() != null) {
            for (UpdaterObject.PluginOptions options : storage.getPlugins()) {
                if (options != null) options.fillInstallMissing();
            }
        }
        if (storage.getResourcePack() == null) storage.setResourcePack(new UpdaterObject.ResourcePackOptions());
        UpdaterObject.ResourcePackOptions pack = storage.getResourcePack();
        if (pack.getJava() == null) pack.setJava(new UpdaterObject.JavaOptions());
        if (pack.getBedrock() == null) pack.setBedrock(new UpdaterObject.BedrockOptions());
        if (pack.getPreReleases() == null) pack.setPreReleases(new ArrayList<>());
        if (storage.getServer() == null) storage.setServer(new UpdaterObject.ServerOptions());
        if (storage.getServer().getPreReleases() == null) storage.getServer().setPreReleases(new ArrayList<>());
        if (storage.getAutoRestart() == null) storage.setAutoRestart(new UpdaterObject.AutoRestartOptions());
    }
}
