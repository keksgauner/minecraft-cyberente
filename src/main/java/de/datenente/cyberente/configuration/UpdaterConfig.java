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
import de.datenente.cyberente.updater.EntrySettings;
import de.datenente.cyberente.updater.PluginEntry;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.UpdaterSettings;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * {@code plugins/CyberEnte/updater.json}: other plugins and the resource pack for the updater (ADR-026). Read on
 * start; broken entries are logged and skipped. Older layouts are migrated ({@link #migrate}); the switches can be
 * changed with {@code /cyberente update ...} ({@link #change}).
 */
public class UpdaterConfig extends JsonDocument<UpdaterObject> {

    public static final String FILE_NAME = "updater.json";

    /**
     * Layout of the file. 1 (3.2.0, no {@code configVersion}): {@code autoUpdate} missing = true. 2: missing =
     * false, {@code preReleases}, {@code autoRestart} with {@code enabled} and {@code when}. 3: {@code autoRestart}
     * with the two switches {@code emptyServer} and {@code countdown}. 4: entries have {@code notify} in place of
     * {@code enabled} and {@code majorUpdates}. 5: every switch is written at every entry. 6: {@code preReleases} is a
     * list of kinds ({@code true} = alpha, beta, rc, snapshot; {@code false} = none; read by
     * {@code PreReleasesAdapter}). 7: {@code autoRestart.emptyDelaySeconds}, countdown 180 s instead of 300 s. 8:
     * {@code installMissing} at the entries of {@code plugins}. 9: {@code installMissing} only at the core of the
     * default list ({@link UpdaterMigration#OPTIONAL_DEFAULT_PLUGINS} set to false). 10: {@code backupRetentionDays} (a missing key
     * gets its default 7). 11: {@code server} with {@code preReleases} for the server software (ADR-034). 12:
     * CyberEnte-Space in {@code cyberente}.
     */
    public static final int CONFIG_VERSION = 12;

    /** Key of the resource pack in commands. */
    public static final String RESOURCE_PACK_KEY = "resourcepack";

    /** Between the parts of a nested key, e.g. {@code java.autoUpdate}. */
    static final String PATH_SEPARATOR = ".";

    /** {@code autoupdate}/{@code prereleases} for every entry. */
    public static final String ALL = "all";

    /** A switch the command can change. */
    public enum Setting {
        /** {@code notify} of an entry or of the resource pack: check and report it at all. */
        NOTIFY,
        /** {@code autoUpdate} (resource pack: Java and Bedrock). */
        AUTO_UPDATE,
        /** {@code majorUpdates}. */
        MAJOR_UPDATES
    }

    /** A switch of {@code autoRestart}. */
    public enum RestartSwitch {
        /** {@code emptyServer}. */
        EMPTY_SERVER,
        /** {@code countdown}. */
        COUNTDOWN
    }

    /** Result of {@link #change}. */
    public enum Change {
        CHANGED,
        UNCHANGED,
        UNKNOWN_ENTRY
    }

    private final UpdaterReader reader;

    public UpdaterConfig(Logger pluginLogger, Path dataDirectory) {
        super(pluginLogger, dataDirectory, UpdaterObject.class, FILE_NAME);
        this.reader = new UpdaterReader(pluginLogger);
    }

    @Override
    public void loadContent() {
        // Default values are set in UpdaterObject. Save once so keys added in newer versions show up.
        if (this.getStorage() == null) return;
        migrate();
        UpdaterMigration.fillDefaults(this.getStorage());
        this.save();
    }

    /** New files (and the defaults for a broken one) have the current layout. */
    @Override
    protected UpdaterObject newStorage() {
        UpdaterObject storage = super.newStorage();
        storage.setConfigVersion(CONFIG_VERSION);
        return storage;
    }

    /** Re-reads the file (before a command changes it) and migrates it; blocking I/O. */
    public void reloadFromFile() {
        this.reload();
        if (this.getStorage() == null) this.storage = this.newStorage();
        migrate();
        UpdaterMigration.fillDefaults(this.getStorage());
    }

    // region Migration
    /**
     * Brings an older file to {@link #CONFIG_VERSION}. Only renamed keys are converted and missing keys added
     * ({@link UpdaterMigration#fillDefaults}); values that are set stay as they are (User, 2026-12-15).
     */
    void migrate() {
        UpdaterObject storage = this.getStorage();
        int from = storage.getConfigVersion();
        if (from >= CONFIG_VERSION) return;
        this.getPluginLogger()
                .info("Migrating " + FILE_NAME + " from version " + Math.max(from, 1) + " to " + CONFIG_VERSION
                        + " (missing keys get their default)");
        UpdaterMigration.migrate(storage, from);
        storage.setConfigVersion(CONFIG_VERSION);
    }
    // endregion

    // region Changes by command
    /** {@code enabled} of the whole updater; true if it changed. Save with {@link #save()}. */
    public boolean setEnabled(boolean on) {
        boolean changed = this.getStorage().isEnabled() != on;
        this.getStorage().setEnabled(on);
        return changed;
    }

    /** {@code autoRestart.emptyServer} or {@code autoRestart.countdown}; true if it changed. */
    public boolean setAutoRestart(RestartSwitch which, boolean on) {
        UpdaterObject.AutoRestartOptions options = autoRestartOptions();
        boolean before = which == RestartSwitch.EMPTY_SERVER ? options.isEmptyServer() : options.isCountdown();
        if (which == RestartSwitch.EMPTY_SERVER) {
            options.setEmptyServer(on);
        } else {
            options.setCountdown(on);
        }
        return before != on;
    }

    /**
     * Sets a switch of one entry ({@code plugin} name in any case, {@link #RESOURCE_PACK_KEY}) or of every entry
     * ({@link #ALL}). Save with {@link #save()}.
     */
    public Change change(String key, Setting setting, boolean on) {
        return change(
                key,
                options -> UpdaterSwitches.set(options, setting, on),
                pack -> UpdaterSwitches.set(pack, setting, on));
    }

    /** Sets {@code preReleases} of one entry or of every entry ({@link #ALL}). Save with {@link #save()}. */
    public Change setPreReleases(String key, PreReleases kinds) {
        List<String> names = kinds.names();
        return change(
                key,
                options -> {
                    boolean changed = !names.equals(options.getPreReleases());
                    options.setPreReleases(new ArrayList<>(names));
                    return changed;
                },
                pack -> {
                    boolean changed = !names.equals(pack.getPreReleases());
                    pack.setPreReleases(new ArrayList<>(names));
                    return changed;
                });
    }

    /**
     * Sets {@code installMissing} of one entry of {@code plugins} or of all of them ({@link #ALL}); CyberEnte,
     * Extended and the resource pack have no such switch ({@link Change#UNKNOWN_ENTRY}). Save with {@link #save()}.
     */
    public Change setInstallMissing(String key, boolean on) {
        String wanted = key.toLowerCase(Locale.ROOT);
        boolean all = ALL.equals(wanted);
        boolean found = false;
        boolean changed = false;
        for (UpdaterObject.PluginOptions options : pluginEntries(this.getStorage())) {
            if (!all && !options.getPlugin().equalsIgnoreCase(wanted)) continue;
            found = true;
            changed |= !Boolean.valueOf(on).equals(options.getInstallMissing());
            options.setInstallMissing(on);
        }
        if (!found) return Change.UNKNOWN_ENTRY;
        return changed ? Change.CHANGED : Change.UNCHANGED;
    }

    /** {@code server.preReleases}: the channels of server builds besides stable ones; true if it changed. */
    public boolean setServerPreReleases(PreReleases kinds) {
        UpdaterObject.ServerOptions server = serverOptions();
        List<String> names = kinds.names();
        boolean changed = !names.equals(server.getPreReleases());
        server.setPreReleases(new ArrayList<>(names));
        return changed;
    }

    UpdaterObject.ServerOptions serverOptions() {
        if (this.getStorage().getServer() == null) this.getStorage().setServer(new UpdaterObject.ServerOptions());
        return this.getStorage().getServer();
    }

    /** The keys for {@code installmissing}: the names of the entries of {@code plugins} in lower case. */
    public List<String> installMissingKeys() {
        List<String> keys = new ArrayList<>();
        for (UpdaterObject.PluginOptions options : pluginEntries(this.getStorage())) {
            String key = options.getPlugin().toLowerCase(Locale.ROOT);
            if (!keys.contains(key)) keys.add(key);
        }
        return keys;
    }

    /** The entries of {@code plugins} with a plugin name. */
    static List<UpdaterObject.PluginOptions> pluginEntries(UpdaterObject storage) {
        List<UpdaterObject.PluginOptions> entries = new ArrayList<>();
        for (UpdaterObject.PluginOptions options :
                Optional.ofNullable(storage.getPlugins()).orElse(List.of())) {
            if (options != null && options.getPlugin() != null) entries.add(options);
        }
        return entries;
    }

    Change change(
            String key,
            Predicate<UpdaterObject.PluginOptions> entryChange,
            Predicate<UpdaterObject.ResourcePackOptions> packChange) {
        String wanted = key.toLowerCase(Locale.ROOT);
        boolean all = ALL.equals(wanted);
        boolean found = false;
        boolean changed = false;
        for (UpdaterObject.PluginOptions options : allEntries(this.getStorage())) {
            if (options.getPlugin() == null) continue;
            if (!all && !options.getPlugin().equalsIgnoreCase(wanted)) continue;
            found = true;
            changed |= entryChange.test(options);
        }
        if (all || RESOURCE_PACK_KEY.equals(wanted)) {
            found = true;
            changed |= packChange.test(resourcePackOptions());
        }
        if (!found) return Change.UNKNOWN_ENTRY;
        return changed ? Change.CHANGED : Change.UNCHANGED;
    }

    /** The keys of every entry for commands: plugin names in lower case and {@link #RESOURCE_PACK_KEY}. */
    public List<String> entryKeys() {
        List<String> keys = new ArrayList<>();
        for (UpdaterObject.PluginOptions options : allEntries(this.getStorage())) {
            if (options.getPlugin() == null) continue;
            String key = options.getPlugin().toLowerCase(Locale.ROOT);
            if (!keys.contains(key)) keys.add(key);
        }
        keys.add(RESOURCE_PACK_KEY);
        return keys;
    }

    static List<UpdaterObject.PluginOptions> allEntries(UpdaterObject storage) {
        List<UpdaterObject.PluginOptions> entries = new ArrayList<>();
        for (List<UpdaterObject.PluginOptions> group : List.of(
                Optional.ofNullable(storage.getCyberente()).orElse(List.of()),
                Optional.ofNullable(storage.getPlugins()).orElse(List.of()))) {
            for (UpdaterObject.PluginOptions options : group) {
                if (options != null) entries.add(options);
            }
        }
        return entries;
    }

    UpdaterObject.ResourcePackOptions resourcePackOptions() {
        if (this.getStorage().getResourcePack() == null) {
            this.getStorage().setResourcePack(new UpdaterObject.ResourcePackOptions());
        }
        return this.getStorage().getResourcePack();
    }

    UpdaterObject.AutoRestartOptions autoRestartOptions() {
        if (this.getStorage().getAutoRestart() == null) {
            this.getStorage().setAutoRestart(new UpdaterObject.AutoRestartOptions());
        }
        return this.getStorage().getAutoRestart();
    }
    // endregion

    // region Entry info
    /**
     * One entry as it is in the file ({@code plugin} name in any case or {@link #RESOURCE_PACK_KEY}), for
     * {@code /cyberente update info}; also entries with {@code notify: false}. Empty for an unknown key.
     */
    public Optional<EntrySettings> entrySettings(String key) {
        String wanted = key.toLowerCase(Locale.ROOT);
        if (RESOURCE_PACK_KEY.equals(wanted))
            return Optional.of(EntrySettingsReader.pack(resourcePackOptions(), RESOURCE_PACK_KEY));
        for (UpdaterObject.PluginOptions options :
                Optional.ofNullable(this.getStorage().getCyberente()).orElse(List.of())) {
            if (options != null
                    && options.getPlugin() != null
                    && options.getPlugin().equalsIgnoreCase(wanted)) {
                return Optional.of(EntrySettingsReader.entry(options, EntrySettings.Group.CYBERENTE));
            }
        }
        for (UpdaterObject.PluginOptions options : pluginEntries(this.getStorage())) {
            if (options.getPlugin().equalsIgnoreCase(wanted)) {
                return Optional.of(EntrySettingsReader.entry(options, EntrySettings.Group.PLUGINS));
            }
        }
        return Optional.empty();
    }
    // endregion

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
        return new UpdaterSettings(isEnabled(), isNotify(), isCheckOnStart(), getCheckInterval(), getBackupRetention());
    }

    /** {@code checkOnStart}: check on the plugin start. */
    public boolean isCheckOnStart() {
        return this.getStorage().isCheckOnStart();
    }

    /** {@code autoRestart}; unusable values fall back to the default (logged). */
    public AutoRestartSettings getAutoRestartSettings() {
        return this.reader.autoRestart(this.getStorage());
    }

    /** {@code backupRetentionDays}; zero = never delete. */
    public Duration getBackupRetention() {
        return this.reader.backupRetention(this.getStorage());
    }

    /** {@code checkIntervalMinutes}; zero = no periodic check. */
    public Duration getCheckInterval() {
        return this.reader.checkInterval(this.getStorage());
    }

    /** {@code resourcePack}; unusable values fall back to the defaults (logged). */
    public ResourcePackSettings getResourcePackSettings() {
        return this.reader.resourcePack(this.getStorage());
    }

    /** {@code server.preReleases}; unknown kinds are logged and only stable builds are offered. */
    public PreReleases getServerPreReleases() {
        return this.reader.serverPreReleases(this.getStorage());
    }

    /** The usable entries of {@code cyberente} (CyberEnte, CyberEnte-Extended, CyberEnte-Space). */
    public List<PluginEntry> getOwnEntries() {
        return this.reader.entries(this.getStorage().getCyberente(), "cyberente");
    }

    /** The usable entries of {@code plugins}; broken ones are logged and skipped. */
    public List<PluginEntry> getPluginEntries() {
        return this.reader.entries(this.getStorage().getPlugins(), "plugins");
    }
}
