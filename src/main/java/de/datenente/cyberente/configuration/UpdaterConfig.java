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
import de.datenente.cyberente.updater.EntrySettings;
import de.datenente.cyberente.updater.GitHubSource;
import de.datenente.cyberente.updater.PluginEntry;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.UpdaterSettings;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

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
     * default list ({@link #OPTIONAL_DEFAULT_PLUGINS} set to false). 10: {@code backupRetentionDays} (a missing key
     * gets its default 7). 11: {@code server} with {@code preReleases} for the server software (ADR-034).
     */
    public static final int CONFIG_VERSION = 11;

    /**
     * Default entries that had {@code installMissing: true} in version 8 (3.4.0) and default to false since 9 (User,
     * 2026-12-16).
     */
    static final List<String> OPTIONAL_DEFAULT_PLUGINS =
            List.of("viarewind", "interactionvisualizer", "nbtapi", "plan", "bluemap");

    /** {@code countdownSeconds} of the template up to version 6. */
    static final int OLD_DEFAULT_COUNTDOWN_SECONDS = 300;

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

    public UpdaterConfig(Logger pluginLogger, Path dataDirectory) {
        super(pluginLogger, dataDirectory, UpdaterObject.class, FILE_NAME);
    }

    @Override
    public void loadContent() {
        // Default values are set in UpdaterObject. Save once so keys added in newer versions show up.
        if (this.getStorage() == null) return;
        migrate();
        fillDefaults(this.getStorage());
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
        fillDefaults(this.getStorage());
    }

    // region Migration
    /**
     * Brings an older file to {@link #CONFIG_VERSION}. Only renamed keys are converted and missing keys added
     * ({@link #fillDefaults}); values that are set stay as they are (User, 2026-12-15).
     */
    void migrate() {
        UpdaterObject storage = this.getStorage();
        int from = storage.getConfigVersion();
        if (from >= CONFIG_VERSION) return;
        this.getPluginLogger()
                .info("Migrating " + FILE_NAME + " from version " + Math.max(from, 1) + " to " + CONFIG_VERSION
                        + " (missing keys get their default)");
        if (from < 3) migrateToVersionThree(storage);
        if (from < 4) migrateToVersionFour(storage);
        if (from < 7) migrateToVersionSeven(storage);
        if (from < 8) migrateToVersionEight(storage);
        if (from < 9) migrateToVersionNine(storage);
        storage.setConfigVersion(CONFIG_VERSION);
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
        for (UpdaterObject.PluginOptions options : allEntries(storage)) {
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
        for (UpdaterObject.PluginOptions options : allEntries(storage)) options.fillDefaults();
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
        return change(key, options -> set(options, setting, on), pack -> set(pack, setting, on));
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

    static boolean set(UpdaterObject.PluginOptions options, Setting setting, boolean on) {
        // Missing values: true (fillDefaults writes them on start)
        return switch (setting) {
            case NOTIFY -> {
                boolean before = !Boolean.FALSE.equals(options.getNotify());
                options.setNotify(on);
                yield before != on;
            }
            case MAJOR_UPDATES -> {
                boolean before = !Boolean.FALSE.equals(options.getMajorUpdates());
                options.setMajorUpdates(on);
                yield before != on;
            }
            case AUTO_UPDATE -> {
                boolean before = !Boolean.FALSE.equals(options.getAutoUpdate());
                options.setAutoUpdate(on);
                yield before != on;
            }
        };
    }

    static boolean set(UpdaterObject.ResourcePackOptions pack, Setting setting, boolean on) {
        return switch (setting) {
            case NOTIFY -> {
                boolean before = pack.isNotify();
                pack.setNotify(on);
                yield before != on;
            }
            case MAJOR_UPDATES -> {
                boolean before = pack.isMajorUpdates();
                pack.setMajorUpdates(on);
                yield before != on;
            }
            case AUTO_UPDATE -> {
                if (pack.getJava() == null) pack.setJava(new UpdaterObject.JavaOptions());
                if (pack.getBedrock() == null) pack.setBedrock(new UpdaterObject.BedrockOptions());
                boolean before =
                        pack.getJava().isAutoUpdate() && pack.getBedrock().isAutoUpdate();
                boolean beforeAny =
                        pack.getJava().isAutoUpdate() || pack.getBedrock().isAutoUpdate();
                pack.getJava().setAutoUpdate(on);
                pack.getBedrock().setAutoUpdate(on);
                yield on ? !before : beforeAny;
            }
        };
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

    /** {@code autoRestart}; an unusable countdown length or empty delay falls back to the default (logged). */
    public AutoRestartSettings getAutoRestartSettings() {
        UpdaterObject.AutoRestartOptions options = this.getStorage().getAutoRestart();
        if (options == null) return AutoRestartSettings.OFF;
        int seconds = options.getCountdownSeconds();
        if (seconds < Countdown.MIN_SECONDS || seconds > Countdown.MAX_SECONDS) {
            this.getPluginLogger()
                    .warning("autoRestart.countdownSeconds in " + FILE_NAME + " is out of range ("
                            + Countdown.MIN_SECONDS + "-" + Countdown.MAX_SECONDS + "), using "
                            + AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS);
            seconds = AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS;
        }
        int emptyDelay = options.getEmptyDelaySeconds();
        if (emptyDelay < 0 || emptyDelay > Countdown.MAX_SECONDS) {
            this.getPluginLogger()
                    .warning("autoRestart.emptyDelaySeconds in " + FILE_NAME + " is out of range (0-"
                            + Countdown.MAX_SECONDS + "), using " + AutoRestartSettings.DEFAULT_EMPTY_DELAY_SECONDS);
            emptyDelay = AutoRestartSettings.DEFAULT_EMPTY_DELAY_SECONDS;
        }
        return new AutoRestartSettings(options.isEmptyServer(), options.isCountdown(), seconds, emptyDelay);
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
        return new UpdaterSettings(isEnabled(), isNotify(), isCheckOnStart(), getCheckInterval(), getBackupRetention());
    }

    /** {@code backupRetentionDays}; zero = never delete, negative values fall back to the default (logged). */
    public Duration getBackupRetention() {
        int days = this.getStorage().getBackupRetentionDays();
        if (days < 0) {
            this.getPluginLogger()
                    .warning("backupRetentionDays " + days + " in " + FILE_NAME + " is negative, using "
                            + UpdaterObject.DEFAULT_BACKUP_RETENTION_DAYS);
            days = UpdaterObject.DEFAULT_BACKUP_RETENTION_DAYS;
        }
        return Duration.ofDays(days);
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
    public PreReleases getServerPreReleases() {
        UpdaterObject.ServerOptions server = this.getStorage().getServer();
        try {
            return PreReleases.of(server == null ? null : server.getPreReleases());
        } catch (IllegalArgumentException ex) {
            this.getPluginLogger().warning("server.preReleases in " + FILE_NAME + ": " + ex.getMessage());
            return PreReleases.NONE;
        }
    }

    /** {@code resourcePack.preReleases}; unknown kinds are logged and the pack gets stable releases only. */
    PreReleases packPreReleases(@Nullable List<String> names) {
        try {
            return PreReleases.of(names);
        } catch (IllegalArgumentException ex) {
            this.getPluginLogger().warning("resourcePack.preReleases in " + FILE_NAME + ": " + ex.getMessage());
            return PreReleases.NONE;
        }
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
