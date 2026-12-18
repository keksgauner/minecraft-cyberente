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

import de.datenente.cyberente.configuration.SecretsConfig;
import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.configuration.UpdaterState;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.restart.AutoRestart;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.updater.pack.ActivePack;
import de.datenente.cyberente.updater.pack.ResourcePackSender;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import de.datenente.cyberente.updater.pack.ResourcePackTarget;
import de.datenente.cyberente.updater.server.FillApi;
import de.datenente.cyberente.updater.server.RunningJar;
import de.datenente.cyberente.updater.server.ServerCommands;
import de.datenente.cyberente.updater.server.ServerInstaller;
import de.datenente.cyberente.updater.server.ServerPlatform;
import de.datenente.cyberente.updater.server.ServerUpdates;
import de.datenente.cyberente.updater.server.ServerView;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.Getter;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Wires the updater (ADR-025/026/027/030): reads {@code updater.json}, {@code updater-lock.json} and
 * {@code updater.secrets}, builds the update targets (groups {@code cyberente} and {@code plugins} and the resource
 * pack) and creates the {@link Updater}, the {@link ResourcePackSender} and the {@link AutoRestart}. With the updater
 * off (default) there are no targets and no resource pack.
 *
 * <p>Listeners and commands talk to this module, not to the {@link Updater}: a change by command
 * ({@code /cyberente update enable|disable|notify|autoupdate|installmissing|prereleases|majorupdates|autorestart},
 * {@link #change}) is saved to
 * {@code updater.json} and applied at once by building a new {@link Updater} and {@link ResourcePackSender}
 * (async; the old updater finishes its run first). What waits for a restart ({@link PendingRestart}) is kept.
 *
 * <p>The server software (Paper/Folia, ADR-034) has its own {@link ServerCommands}: only by command, with its own
 * HTTP client, kept across changes.
 */
public final class UpdaterModule {

    /** Copies of replaced jars, inside the plugin folder. */
    static final String BACKUP_FOLDER = "backup";

    /** Permission for changing the updater's switches by command. */
    public static final String MANAGE_PERMISSION = "cyberente.update.manage";

    final Plugin plugin;
    final Path selfJar;
    final TaskScheduler scheduler;
    final Messages messages;
    final BedrockPlayers bedrockPlayers;
    final CriticalWork critical;
    final UpdateOutput output;

    @Getter
    final UpdaterConfig config;

    final UpdaterState state;
    final PendingRestart pendingRestart = new PendingRestart();

    @Getter
    final AutoRestart autoRestart;

    /** {@code /cyberente update server} (ADR-034); not rebuilt by changes, it reads the file at every run. */
    final ServerCommands server;

    /** Changes by command run one at a time. */
    final Object changeLock = new Object();

    volatile boolean stopped;
    volatile Updater updater;
    volatile ResourcePackSender resourcePackSender;
    /** {@link UpdaterConfig#entryKeys()}, kept here: commands read it while a change re-reads the file. */
    volatile List<String> entryKeys;
    /** {@link UpdaterConfig#installMissingKeys()}, kept here like {@link #entryKeys}. */
    volatile List<String> installMissingKeys;

    /**
     * @param plugin CyberEnte
     * @param selfJar CyberEnte's jar ({@code JavaPlugin#getFile()} is only visible to the plugin itself)
     */
    public UpdaterModule(
            Plugin plugin,
            Path selfJar,
            TaskScheduler scheduler,
            Messages messages,
            BedrockPlayers bedrockPlayers,
            ServerRestart restart,
            CriticalWork critical) {
        this.plugin = plugin;
        this.selfJar = selfJar;
        this.scheduler = scheduler;
        this.messages = messages;
        this.bedrockPlayers = bedrockPlayers;
        this.critical = critical;
        this.output = new UpdateOutput(scheduler, messages, () -> this.stopped, bedrockPlayers::isBedrock);
        Logger logger = plugin.getLogger();
        Path dataDirectory = plugin.getDataFolder().toPath();
        this.config = new UpdaterConfig(logger, dataDirectory);
        // secrets.json -> updater.secrets also while the updater is off (it is read only when it is on)
        SecretsConfig.renameOldFile(logger, dataDirectory);
        this.state = new UpdaterState(logger, dataDirectory);
        Server server = plugin.getServer();
        this.autoRestart = new AutoRestart(
                logger,
                scheduler,
                restart,
                this.config.getAutoRestartSettings(),
                this.pendingRestart::names,
                () -> server.getOnlinePlayers().size());
        this.entryKeys = this.config.entryKeys();
        this.installMissingKeys = this.config.installMissingKeys();
        this.server = serverCommands();
        build();
        this.resourcePackSender.warnAboutServerPack(server.getResourcePack(), logger);
    }

    /** Builds the updater and the pack sender from {@link #config}. */
    void build() {
        Logger logger = this.plugin.getLogger();
        ResourcePackSettings configuredPack = this.config.getResourcePackSettings();
        // Updater off (default): no pack either
        ResourcePackSettings packSettings = this.config.isEnabled() ? configuredPack : configuredPack.disabled();
        ResourcePackSender sender = new ResourcePackSender(packSettings, this.state, this.bedrockPlayers);

        UpdateHttp http = new JavaUpdateHttp();
        FileInstaller installer = new FileInstaller(
                logger, http, this.plugin.getDataFolder().toPath().resolve(BACKUP_FOLDER));
        List<UpdateTarget> targets = new ArrayList<>();
        // Updater off (default): no targets, nothing is looked up, no secrets file
        if (this.config.isEnabled()) {
            targets.addAll(pluginTargets(http, installer));
        }
        if (packSettings.enabled()) {
            Version.parse(this.plugin.getPluginMeta().getVersion())
                    .map(version ->
                            new ResourcePackTarget(logger, packSettings, http, installer, this.state, version.major()))
                    .ifPresent(targets::add);
        }
        this.resourcePackSender = sender;
        this.updater = new Updater(
                logger,
                this.scheduler,
                this.messages,
                http,
                installer,
                this.pendingRestart,
                this.state,
                targets,
                this.config.getSettings(),
                this.autoRestart,
                this.critical,
                this.bedrockPlayers::isBedrock);
    }

    /** The server software update: platform from the server API, own HTTP client and installer. */
    ServerCommands serverCommands() {
        Logger logger = this.plugin.getLogger();
        Path backupFolder = this.plugin.getDataFolder().toPath().resolve(BACKUP_FOLDER);
        UpdateHttp http = new JavaUpdateHttp();
        Optional<ServerPlatform> platform = ServerPlatform.detect();
        ServerUpdates updates = new ServerUpdates(
                logger,
                platform.orElse(null),
                new FillApi(http, platform.map(ServerPlatform::project).orElse(FillApi.PAPER)),
                new ServerInstaller(logger, new FileInstaller(logger, http, backupFolder)),
                this.critical,
                () -> new ServerUpdates.Settings(this.config.getServerPreReleases()),
                RunningJar::find);
        return new ServerCommands(
                updates,
                this.scheduler,
                this.output,
                new ServerView(this.messages),
                this.config::isEnabled,
                ServerPlatform.brand(),
                () -> new Backups(logger, backupFolder),
                this.config::getBackupRetention);
    }

    /** Group {@code cyberente} (own plugins) and group {@code plugins} from {@code updater.json}. */
    List<UpdateTarget> pluginTargets(UpdateHttp http, FileInstaller installer) {
        Logger logger = this.plugin.getLogger();
        Server server = this.plugin.getServer();
        Credentials credentials =
                new SecretsConfig(logger, this.plugin.getDataFolder().toPath()).getCredentials();
        if (!credentials.names().isEmpty()) logger.info("Updater: secrets " + String.join(", ", credentials.names()));
        UpdateTargets factory = new UpdateTargets(
                logger,
                server.getPluginManager(),
                http,
                installer,
                server.getUpdateFolderFile().toPath(),
                server.getPluginsFolder().toPath(),
                credentials);
        String gameVersion = server.getMinecraftVersion();
        List<UpdateTarget> targets =
                new ArrayList<>(factory.own(this.config.getOwnEntries(), this.plugin, this.selfJar, gameVersion));
        Set<String> own = targets.stream().map(UpdateTarget::name).collect(Collectors.toSet());
        targets.addAll(factory.others(this.config.getPluginEntries(), own, gameVersion));
        return targets;
    }

    // region Lifecycle
    /**
     * Cleans up the backup folder ({@code backupRetentionDays}, also with the updater off) and starts the check on
     * start and the regular check (both only if configured).
     */
    public void start() {
        Updater current = this.updater;
        this.scheduler.runAsync(current::cleanUpBackups);
        current.start();
    }

    /** Cancels running checks and downloads; nothing is moved into the update folder afterwards. */
    public void stop() {
        this.stopped = true;
        this.autoRestart.stop();
        this.updater.stop();
        this.server.stop();
    }
    // endregion

    // region Used by listeners and commands
    public Updater updater() {
        return this.updater;
    }

    /** On join (player's thread): the Java resource pack. */
    public void sendResourcePack(Player player) {
        this.resourcePackSender.send(player);
    }

    /** On join of an OP: available updates and the restart notice. */
    public void notifyJoin(Player player) {
        this.updater.notifyJoin(player);
        this.server.notifyJoin(player);
    }

    /** {@code /cyberente update server …} and {@code info server}. */
    public ServerCommands server() {
        return this.server;
    }

    /** Every entry of {@code updater.json} for commands (lower case) and the resource pack. */
    public List<String> entryKeys() {
        return this.entryKeys;
    }

    /** The entries of {@code plugins} for {@code installmissing} (lower case). */
    public List<String> installMissingKeys() {
        return this.installMissingKeys;
    }
    // endregion

    // region Entry info
    /**
     * {@code /cyberente update info <entry>}: switches, source, versions of the last check (no new request) and
     * backups of one entry. Async; {@code show} runs on the sender's thread, with nothing for an unknown entry.
     */
    public void info(CommandSender sender, String key, Consumer<Optional<EntryInfo>> show) {
        this.scheduler.runAsync(() -> {
            Optional<EntryInfo> info;
            synchronized (this.changeLock) {
                if (this.stopped) return;
                info = this.config.entrySettings(key).map(this::info);
            }
            this.output.run(sender, () -> show.accept(info));
        });
    }

    EntryInfo info(EntrySettings settings) {
        Updater current = this.updater;
        Optional<UpdateStatus> status = current.status(settings.key());
        Optional<UpdateTarget> target = current.target(settings.key());
        Optional<Plugin> loaded = loaded(settings);
        String installed =
                status.map(found -> found.installed().text()).orElseGet(() -> installedVersion(settings, loaded));
        String available = status.map(UpdateStatus::available).orElse(UpdateStatus.NONE);
        MessageLine state = status.map(found -> MessageLine.of(found.stateKey()))
                .orElseGet(() -> notChecked(settings, target.isPresent(), loaded.isPresent()));
        List<String> files = target.map(UpdateTarget::backupFiles).orElseGet(() -> backupFiles(settings, loaded));
        Backups backups = new Backups(
                this.plugin.getLogger(), this.plugin.getDataFolder().toPath().resolve(BACKUP_FOLDER));
        return new EntryInfo(
                settings,
                installed,
                available,
                state,
                backups.summary(files),
                this.config.getBackupRetention(),
                this.state.lastCheck().orElse(null));
    }

    /** The plugin of an entry, if it is loaded; none for the resource pack. */
    Optional<Plugin> loaded(EntrySettings settings) {
        if (settings.group() == EntrySettings.Group.RESOURCE_PACK) return Optional.empty();
        if (settings.name().equalsIgnoreCase(this.plugin.getName())) return Optional.of(this.plugin);
        return Optional.ofNullable(this.plugin.getServer().getPluginManager().getPlugin(settings.name()));
    }

    /** Without a check: the version of the loaded plugin, the active Java pack or {@code -}. */
    String installedVersion(EntrySettings settings, Optional<Plugin> loaded) {
        if (settings.group() == EntrySettings.Group.RESOURCE_PACK) {
            return this.state.activePack().map(ActivePack::version).orElse(Installed.NOTHING);
        }
        return loaded.map(found -> found.getPluginMeta().getVersion()).orElse(Installed.NOTHING);
    }

    /** Why an entry has no status: updater off, ignored, not checked yet, not installed or skipped (log). */
    MessageLine notChecked(EntrySettings settings, boolean hasTarget, boolean installed) {
        if (!this.config.isEnabled()) return MessageLine.of("updater.info.state-off");
        if (settings.ignored()) return MessageLine.of("updater.info.state-ignored");
        if (hasTarget) return MessageLine.of(UpdateStatus.State.NOT_CHECKED.key);
        if (settings.group() != EntrySettings.Group.RESOURCE_PACK && !installed) {
            return MessageLine.of("updater.info.state-not-installed");
        }
        return MessageLine.of("updater.info.state-skipped");
    }

    /** The backed up files of an entry without a target: the jar of the loaded plugin or the Bedrock files. */
    List<String> backupFiles(EntrySettings settings, Optional<Plugin> loaded) {
        if (settings.group() == EntrySettings.Group.RESOURCE_PACK) return ResourcePackTarget.BACKUP_FILES;
        Optional<Path> jar = loaded.flatMap(
                found -> found == this.plugin ? Optional.of(this.selfJar) : UpdateTargets.jarPath(found));
        return jar.map(path -> List.of(path.getFileName().toString())).orElse(List.of());
    }
    // endregion

    // region Changes by command
    /** {@code /cyberente update enable|disable}: the whole updater. */
    public void setEnabled(CommandSender sender, boolean on) {
        change(
                sender,
                null,
                () -> this.config.setEnabled(on),
                MessageLine.of(on ? "updater.manage.enabled" : "updater.manage.disabled"));
    }

    /** {@code /cyberente update autorestart empty|countdown on|off}. */
    public void setAutoRestart(CommandSender sender, UpdaterConfig.RestartSwitch which, boolean on) {
        String done = switch (which) {
            case EMPTY_SERVER -> on ? "updater.manage.auto-restart-empty-on" : "updater.manage.auto-restart-empty-off";
            case COUNTDOWN ->
                on ? "updater.manage.auto-restart-countdown-on" : "updater.manage.auto-restart-countdown-off";
        };
        change(sender, null, () -> this.config.setAutoRestart(which, on), MessageLine.of(done));
    }

    /** {@code notify|autoupdate|prereleases|majorupdates <entry|all> on|off}. */
    public void setEntry(CommandSender sender, String key, UpdaterConfig.Setting setting, boolean on) {
        String done = switch (setting) {
            case NOTIFY -> on ? "updater.manage.notify-on" : "updater.manage.notify-off";
            case MAJOR_UPDATES -> on ? "updater.manage.major-updates-on" : "updater.manage.major-updates-off";
            case AUTO_UPDATE -> on ? "updater.manage.auto-update-on" : "updater.manage.auto-update-off";
        };
        change(
                sender,
                key,
                () -> this.config.change(key, setting, on) == UpdaterConfig.Change.CHANGED,
                MessageLine.of(done, key));
    }

    /** {@code server.preReleases}: the channels of server builds (ADR-034); saved, used by the next server run. */
    public void setServerPreReleases(CommandSender sender, PreReleases kinds) {
        MessageLine done = kinds.isEmpty()
                ? MessageLine.of("updater.manage.server-pre-releases-off")
                : MessageLine.of("updater.manage.server-pre-releases-on", String.join(", ", kinds.names()));
        change(sender, null, () -> this.config.setServerPreReleases(kinds), done);
    }

    /** {@code preReleases} of one entry or of every entry ({@code all}); saved and used at once. */
    public void setPreReleases(CommandSender sender, String key, PreReleases kinds) {
        MessageLine done = kinds.isEmpty()
                ? MessageLine.of("updater.manage.pre-releases-off", key)
                : MessageLine.of("updater.manage.pre-releases-on", key, String.join(", ", kinds.names()));
        change(sender, key, () -> this.config.setPreReleases(key, kinds) == UpdaterConfig.Change.CHANGED, done);
    }

    /**
     * {@code installmissing <plugin|all> on|off}: {@code installMissing} of one entry of {@code plugins} or of all of
     * them; saved and used at once.
     */
    public void setInstallMissing(CommandSender sender, String key, boolean on) {
        MessageLine done =
                MessageLine.of(on ? "updater.manage.install-missing-on" : "updater.manage.install-missing-off", key);
        change(
                sender,
                key,
                UpdaterConfig::installMissingKeys,
                () -> this.config.setInstallMissing(key, on) == UpdaterConfig.Change.CHANGED,
                done);
    }

    void change(CommandSender sender, @Nullable String entry, BooleanSupplier edit, MessageLine done) {
        change(sender, entry, UpdaterConfig::entryKeys, edit, done);
    }

    /**
     * Re-reads the file, applies {@code edit}, saves and rebuilds; async, one change at a time.
     *
     * @param entry the entry the change is about ({@code null} = a switch at the top); unknown ones are refused
     * @param known the entries the change is possible for (read after the file)
     * @param edit changes {@link #config}, true if something changed
     * @param done the answer after a change
     */
    void change(
            CommandSender sender,
            @Nullable String entry,
            Function<UpdaterConfig, List<String>> known,
            BooleanSupplier edit,
            MessageLine done) {
        this.scheduler.runAsync(() -> {
            synchronized (this.changeLock) {
                if (this.stopped) return;
                this.output.reply(sender, List.of(changeNow(sender, entry, known, edit, done)));
            }
        });
    }

    MessageLine changeNow(
            CommandSender sender,
            @Nullable String entry,
            Function<UpdaterConfig, List<String>> known,
            BooleanSupplier edit,
            MessageLine done) {
        try {
            this.config.reloadFromFile();
            this.entryKeys = this.config.entryKeys();
            this.installMissingKeys = this.config.installMissingKeys();
            List<String> keys = known.apply(this.config);
            if (entry != null
                    && !keys.contains(entry.toLowerCase(Locale.ROOT))
                    && !UpdaterConfig.ALL.equalsIgnoreCase(entry)) {
                return MessageLine.of("updater.manage.unknown-entry", entry, String.join(", ", keys));
            }
            if (!edit.getAsBoolean()) return MessageLine.of("updater.manage.unchanged");
            this.config.save();
            apply();
            this.plugin
                    .getLogger()
                    .info(sender.getName() + " changed " + UpdaterConfig.FILE_NAME + ": " + done.key()
                            + (entry == null ? "" : " " + entry));
            return done;
        } catch (RuntimeException ex) {
            this.plugin.getLogger().log(Level.WARNING, "Changing " + UpdaterConfig.FILE_NAME + " failed", ex);
            return MessageLine.of("updater.manage.failed");
        }
    }

    /** Uses the changed file at once: new updater and pack sender, the auto restart gets its settings. Async. */
    void apply() {
        Updater old = this.updater;
        old.retire();
        if (this.stopped) return;
        build();
        // What the last check found stays (info, join notices) until the next check
        this.updater.keepStatuses(old);
        this.autoRestart.update(this.config.getAutoRestartSettings());
        this.updater.start();
    }
    // endregion
}
