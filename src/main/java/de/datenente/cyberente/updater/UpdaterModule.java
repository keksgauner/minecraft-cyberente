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
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.updater.pack.ResourcePackSender;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import de.datenente.cyberente.updater.pack.ResourcePackTarget;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.Getter;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

/**
 * Wires the updater (ADR-025/026/027): reads {@code updater.json}, {@code updater-state.json} and
 * {@code secrets.json}, builds the update targets (groups {@code cyberente} and {@code plugins} and the resource
 * pack) and creates the {@link Updater} and the {@link ResourcePackSender}. With the updater off (default) there are
 * no targets and no resource pack.
 */
@Getter
public final class UpdaterModule {

    /** Copies of replaced jars, inside the plugin folder. */
    static final String BACKUP_FOLDER = "backup";

    final UpdaterConfig config;
    final UpdaterState state;
    final ResourcePackSender resourcePackSender;
    final Updater updater;

    /**
     * @param plugin CyberEnte
     * @param selfJar CyberEnte's jar ({@code JavaPlugin#getFile()} is only visible to the plugin itself)
     */
    public UpdaterModule(
            Plugin plugin, Path selfJar, TaskScheduler scheduler, Messages messages, BedrockPlayers bedrockPlayers) {
        Logger logger = plugin.getLogger();
        Path dataDirectory = plugin.getDataFolder().toPath();
        this.config = new UpdaterConfig(logger, dataDirectory);
        this.state = new UpdaterState(logger, dataDirectory);

        ResourcePackSettings configuredPack = this.config.getResourcePackSettings();
        // Updater off (default): no pack either
        ResourcePackSettings packSettings = this.config.isEnabled() ? configuredPack : configuredPack.disabled();
        this.resourcePackSender = new ResourcePackSender(packSettings, this.state, bedrockPlayers);
        this.resourcePackSender.warnAboutServerPack(plugin.getServer().getResourcePack(), logger);

        UpdateHttp http = new JavaUpdateHttp();
        FileInstaller installer = new FileInstaller(logger, http, dataDirectory.resolve(BACKUP_FOLDER));
        List<UpdateTarget> targets = new ArrayList<>();
        // Updater off (default): no targets, nothing is looked up, no secrets file
        if (this.config.isEnabled()) {
            targets.addAll(pluginTargets(plugin, selfJar, http, installer));
        }
        if (packSettings.enabled()) {
            Version.parse(plugin.getPluginMeta().getVersion())
                    .map(version ->
                            new ResourcePackTarget(logger, packSettings, http, installer, this.state, version.major()))
                    .ifPresent(targets::add);
        }
        this.updater = new Updater(
                logger,
                scheduler,
                messages,
                http,
                installer,
                new PendingRestart(),
                this.state,
                targets,
                this.config.getSettings());
    }

    /** Group {@code cyberente} (own plugins) and group {@code plugins} from {@code updater.json}. */
    List<UpdateTarget> pluginTargets(Plugin plugin, Path selfJar, UpdateHttp http, FileInstaller installer) {
        Logger logger = plugin.getLogger();
        Server server = plugin.getServer();
        Credentials credentials =
                new SecretsConfig(logger, plugin.getDataFolder().toPath()).getCredentials();
        if (!credentials.names().isEmpty()) logger.info("Updater: secrets " + String.join(", ", credentials.names()));
        UpdateTargets factory = new UpdateTargets(
                logger,
                server.getPluginManager(),
                http,
                installer,
                server.getUpdateFolderFile().toPath(),
                credentials);
        String gameVersion = server.getMinecraftVersion();
        List<UpdateTarget> targets =
                new ArrayList<>(factory.own(this.config.getOwnEntries(), plugin, selfJar, gameVersion));
        Set<String> own = targets.stream().map(UpdateTarget::name).collect(Collectors.toSet());
        targets.addAll(factory.others(this.config.getPluginEntries(), own, gameVersion));
        return targets;
    }

    /** Starts the check on start and the regular check (both only if configured). */
    public void start() {
        this.updater.start();
    }

    /** Cancels running checks and downloads; nothing is moved into the update folder afterwards. */
    public void stop() {
        this.updater.stop();
    }
}
