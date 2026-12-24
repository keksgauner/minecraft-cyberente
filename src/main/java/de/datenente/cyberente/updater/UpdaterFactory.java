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
import de.datenente.cyberente.scheduler.TaskScheduler;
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
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

/** Builds the {@link Updater} with its targets and the {@link ServerCommands} from the configuration. */
final class UpdaterFactory {

    /** Copies of replaced jars, inside the plugin folder. */
    static final String BACKUP_FOLDER = "backup";

    final Plugin plugin;
    final Path selfJar;
    final TaskScheduler scheduler;
    final Messages messages;
    final BedrockPlayers bedrockPlayers;
    final CriticalWork critical;
    final UpdaterConfig config;
    final UpdaterState state;
    final PendingRestart pendingRestart;
    final AutoRestart autoRestart;

    UpdaterFactory(
            Plugin plugin,
            Path selfJar,
            TaskScheduler scheduler,
            Messages messages,
            BedrockPlayers bedrockPlayers,
            CriticalWork critical,
            UpdaterConfig config,
            UpdaterState state,
            PendingRestart pendingRestart,
            AutoRestart autoRestart) {
        this.plugin = plugin;
        this.selfJar = selfJar;
        this.scheduler = scheduler;
        this.messages = messages;
        this.bedrockPlayers = bedrockPlayers;
        this.critical = critical;
        this.config = config;
        this.state = state;
        this.pendingRestart = pendingRestart;
        this.autoRestart = autoRestart;
    }

    /** The pack sender with the current configuration. */
    ResourcePackSender resourcePackSender() {
        return new ResourcePackSender(packSettings(), this.state, this.bedrockPlayers);
    }

    /** Updater off (default): no pack either. */
    ResourcePackSettings packSettings() {
        ResourcePackSettings configured = this.config.getResourcePackSettings();
        return this.config.isEnabled() ? configured : configured.disabled();
    }

    /** The updater with the targets of the current configuration. */
    Updater updater() {
        Logger logger = this.plugin.getLogger();
        ResourcePackSettings packSettings = packSettings();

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
        return new Updater(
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
    ServerCommands serverCommands(UpdateOutput output) {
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
                output,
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
}
