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
package de.datenente.cyberente;

import de.datenente.cyberente.commands.*;
import de.datenente.cyberente.commands.brigadier.BrigadierCommands;
import de.datenente.cyberente.commands.stats.DeathCommand;
import de.datenente.cyberente.commands.stats.InfoCommand;
import de.datenente.cyberente.commands.stats.InvseeCommand;
import de.datenente.cyberente.commands.stats.PlaytimeCommand;
import de.datenente.cyberente.commands.stats.SeenCommand;
import de.datenente.cyberente.commands.worlds.WorldsCommand;
import de.datenente.cyberente.configuration.MySQLConfig;
import de.datenente.cyberente.configuration.StorageConfig;
import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.configuration.UpdaterState;
import de.datenente.cyberente.configuration.UpdaterTokensConfig;
import de.datenente.cyberente.deathmessages.DeathMessages;
import de.datenente.cyberente.flags.BedrockFlagModel;
import de.datenente.cyberente.flags.FlagDesigns;
import de.datenente.cyberente.flags.FlagItem;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.listeners.*;
import de.datenente.cyberente.listeners.chicken.ChickenReward;
import de.datenente.cyberente.listeners.chicken.RandomChickenReward;
import de.datenente.cyberente.menu.HelpMenu;
import de.datenente.cyberente.menu.MenuItem;
import de.datenente.cyberente.menu.QuickActionsDatapack;
import de.datenente.cyberente.menu.QuickMenu;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.recipes.BreadRecipe;
import de.datenente.cyberente.recipes.PotionRecipe;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.scheduler.PaperFoliaTaskScheduler;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.special.AFKDetector;
import de.datenente.cyberente.special.DayNight;
import de.datenente.cyberente.special.PlayTime;
import de.datenente.cyberente.special.WorldLoader;
import de.datenente.cyberente.updater.Credentials;
import de.datenente.cyberente.updater.FileInstaller;
import de.datenente.cyberente.updater.JavaUpdateHttp;
import de.datenente.cyberente.updater.PendingRestart;
import de.datenente.cyberente.updater.UpdateHttp;
import de.datenente.cyberente.updater.UpdateTarget;
import de.datenente.cyberente.updater.UpdateTargets;
import de.datenente.cyberente.updater.Updater;
import de.datenente.cyberente.updater.Version;
import de.datenente.cyberente.updater.pack.ResourcePackSender;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import de.datenente.cyberente.updater.pack.ResourcePackTarget;
import de.datenente.cyberente.utils.worlds.CustomGenerator;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.Getter;
import org.bukkit.command.Command;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Composition root: creates all services in {@link #onEnable()} and hands them to listeners,
 * commands and features via their constructors. There is no static plugin accessor.
 */
@Getter
public final class CyberEnte extends JavaPlugin {

    /** Own worlds are loaded shortly after startup, once the default worlds are ready. */
    static final long WORLD_LOAD_DELAY_TICKS = 2L;

    /** Copies of replaced jars, inside the plugin folder. */
    static final String UPDATE_BACKUP_FOLDER = "backup";

    Instant startTime;

    ServerPlatform platform;
    TaskScheduler taskScheduler;

    MySQLConfig mySQLConfig;
    StorageConfig storageConfig;
    UpdaterConfig updaterConfig;
    UpdaterState updaterState;
    Databases databases;

    AFKDetector afkDetector;
    DayNight dayNight;
    PlayTime playTime;
    WorldLoader worldLoader;

    BedrockPlayers bedrockPlayers;
    FlagDesigns flagDesigns;
    FlagItem flagItem;
    FlagRegistry flagRegistry;
    DeathMessages deathMessages;
    Messages messages;
    QuickMenu quickMenu;
    Updater updater;
    ResourcePackSender resourcePackSender;
    ServerRestart serverRestart;

    StairSittingListener stairSittingListener;
    VehicleListener vehicleListener;
    DeathSkullListener deathSkullListener;
    SignColorListener signColorListener;

    // region Lifecycle
    @Override
    public void onLoad() {
        getLogger().info("Plugin CyberEnte wird geladen!");
    }

    @Override
    public void onEnable() {
        getLogger().info("Plugin CyberEnte wird aktiviert!");
        this.startTime = Instant.now();

        Logger logger = getLogger();
        Path dataDirectory = getDataFolder().toPath();

        // Platform & scheduling
        this.platform = new ServerPlatform(logger);
        logger.info("Server-Type: " + this.platform.getName());
        this.taskScheduler = new PaperFoliaTaskScheduler(this);

        // Configuration
        this.mySQLConfig = new MySQLConfig(logger, dataDirectory);
        this.storageConfig = new StorageConfig(logger, dataDirectory);
        // All texts players see (messages.json); needed by almost everything below
        this.messages = new Messages(logger, dataDirectory);
        this.messages.load();

        // Hibernate
        this.databases = new Databases(logger, this.mySQLConfig, this.taskScheduler);
        this.databases.openDatabaseConnection();
        this.databases.startDatabaseConnectTask();

        // Features
        this.afkDetector = new AFKDetector(this.taskScheduler, this.platform, this.messages);
        this.dayNight = new DayNight(this.taskScheduler, this.messages);
        this.playTime = new PlayTime(logger, this.taskScheduler, this.databases);
        this.worldLoader = new WorldLoader(logger, this.platform, this.storageConfig);
        this.bedrockPlayers = new BedrockPlayers(logger);

        // Flags
        this.flagDesigns = new FlagDesigns(logger, dataDirectory, this.storageConfig.getFlagMaxDisplays());
        this.flagDesigns.load();
        this.flagItem = new FlagItem(this, this.messages);
        this.flagRegistry = new FlagRegistry(
                logger,
                this.taskScheduler,
                this.databases.getFlagDatabase(),
                this.flagDesigns,
                this.flagItem,
                new BedrockFlagModel(this, this.bedrockPlayers),
                this.storageConfig.getFlagMaxPerChunk(),
                this.storageConfig.getFlagUpdatePeriod(),
                this.messages);

        this.deathMessages = new DeathMessages(logger, dataDirectory);
        this.deathMessages.load();

        // Updater (ADR-025/026/027): checks on start and every checkIntervalMinutes, installs per command or
        // autoUpdate
        this.updaterConfig = new UpdaterConfig(logger, dataDirectory);
        this.updaterState = new UpdaterState(logger, dataDirectory);
        ResourcePackSettings configuredPack = this.updaterConfig.getResourcePackSettings();
        // Updater off (default): no pack either
        ResourcePackSettings packSettings = this.updaterConfig.isEnabled() ? configuredPack : configuredPack.disabled();
        this.resourcePackSender =
                new ResourcePackSender(packSettings, this.updaterState, this.messages, this.bedrockPlayers);
        this.resourcePackSender.warnAboutServerPack(getServer().getResourcePack(), logger);
        this.updater = createUpdater(logger, dataDirectory, packSettings);
        this.serverRestart =
                new ServerRestart(logger, this.taskScheduler, this.messages, this.storageConfig.getRestartMode());

        registerListeners();
        registerCommands();

        // Special Features
        BreadRecipe.register(this, this.messages);
        PotionRecipe.register(this, this.messages);
        this.playTime.startPlayTimeTask();
        this.afkDetector.startAFKCheckTask();
        this.dayNight.startDayNightCycleTask();
        this.updater.start();

        this.taskScheduler.runGlobalLater(this.worldLoader::load, WORLD_LOAD_DELAY_TICKS);
        this.taskScheduler.runGlobalLater(this::installQuickActions, WORLD_LOAD_DELAY_TICKS);
        this.flagRegistry.load();
    }

    @Override
    public void onDisable() {
        getLogger().info("Plugin CyberEnte wird deaktiviert!");

        // 1. Stop all tasks first, so nothing touches state that is torn down below
        //    (includes the DB watchdog, the AFK check and the DayNight cycle)
        if (this.taskScheduler != null) safely("scheduler shutdown", this.taskScheduler::shutdown);
        // Running update downloads are cancelled, nothing is moved into the update folder afterwards
        if (this.updater != null) safely("updater stop", this.updater::stop);

        // 2. Entity / player state cleanup
        if (this.deathSkullListener != null) {
            safely("death inventory save", this.deathSkullListener::saveOpenInventories);
        }
        if (this.stairSittingListener != null) safely("seat cleanup", this.stairSittingListener::clean);
        if (this.vehicleListener != null) safely("car cleanup", this.vehicleListener::clean);
        if (this.flagRegistry != null && this.platform.supportsWorldEntityIteration()) {
            // Folia: flags belong to different regions; they are not persistent and vanish with their chunks
            safely("flag cleanup", this.flagRegistry::despawnAll);
        }
        if (this.afkDetector != null) safely("AFK cleanup", this.afkDetector::removeAll);
        if (this.dayNight != null) safely("DayNight cleanup", this.dayNight::removeAll);

        // 3. Database
        if (this.databases != null) safely("database close", this.databases::close);

        // 4. Recipes
        safely("recipe reset", getServer()::resetRecipes);
    }

    /** The updater with its targets: groups cyberente and plugins from updater.json and the resource pack. */
    Updater createUpdater(Logger logger, Path dataDirectory, ResourcePackSettings packSettings) {
        UpdateHttp http = new JavaUpdateHttp();
        FileInstaller installer = new FileInstaller(logger, http, dataDirectory.resolve(UPDATE_BACKUP_FOLDER));
        List<UpdateTarget> targets = new ArrayList<>();
        // Updater off (default): no targets, nothing is looked up, no token file
        if (this.updaterConfig.isEnabled()) {
            Credentials credentials = new UpdaterTokensConfig(logger, dataDirectory).getCredentials();
            if (!credentials.names().isEmpty())
                logger.info("Updater: tokens " + String.join(", ", credentials.names()));
            UpdateTargets factory = new UpdateTargets(
                    logger,
                    getServer().getPluginManager(),
                    http,
                    installer,
                    getServer().getUpdateFolderFile().toPath(),
                    credentials);
            String gameVersion = getServer().getMinecraftVersion();
            targets.addAll(factory.own(
                    this.updaterConfig.getOwnEntries(), this, getFile().toPath(), gameVersion));
            Set<String> own = targets.stream().map(UpdateTarget::name).collect(Collectors.toSet());
            targets.addAll(factory.others(this.updaterConfig.getPluginEntries(), own, gameVersion));
        }
        if (packSettings.enabled()) {
            Version.parse(getPluginMeta().getVersion())
                    .map(version -> new ResourcePackTarget(
                            logger, packSettings, http, installer, this.updaterState, version.major()))
                    .ifPresent(targets::add);
        }
        return new Updater(
                logger,
                this.taskScheduler,
                this.messages,
                http,
                installer,
                new PendingRestart(),
                this.updaterState,
                targets,
                this.updaterConfig.getSettings());
    }

    /** Writes the quick actions datapack into the main world (async; active after the next restart). */
    void installQuickActions() {
        Path datapacks = getServer().getLevelDirectory().resolve("datapacks");
        this.taskScheduler.runAsync(() -> QuickActionsDatapack.install(datapacks, this.messages, getLogger()));
    }

    void safely(String step, Runnable runnable) {
        try {
            runnable.run();
        } catch (RuntimeException ex) {
            getLogger().log(Level.WARNING, "Error during " + step + " on disable", ex);
        }
    }

    @Override
    public @Nullable ChunkGenerator getDefaultWorldGenerator(@NotNull String worldName, @Nullable String id) {
        if (id == null) return null;
        CustomGenerator generator;
        try {
            generator = CustomGenerator.valueOf(id.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            getLogger().warning("Unknown generator id '" + id + "' for world " + worldName + ", using default.");
            return null;
        }
        return generator.getChunkGenerator();
    }
    // endregion

    // region Registration
    void registerListeners() {
        PluginManager pluginManager = getServer().getPluginManager();

        this.stairSittingListener = new StairSittingListener(this, this.platform, this.taskScheduler);
        this.vehicleListener =
                new VehicleListener(this, this.platform, this.taskScheduler, this.bedrockPlayers, this.messages);
        this.deathSkullListener = new DeathSkullListener(this, this.messages);

        pluginManager.registerEvents(new ChatListener(this.taskScheduler, this.messages), this);
        ChickenReward chickenReward = this.storageConfig.isChickenRewardEnabled()
                ? new RandomChickenReward(this.messages)
                : ChickenReward.NONE;
        pluginManager.registerEvents(new ChickenPlantListener(this.taskScheduler, chickenReward, this.messages), this);
        pluginManager.registerEvents(new DeathListener(this.databases, this.messages), this);
        pluginManager.registerEvents(this.deathSkullListener, this);
        pluginManager.registerEvents(new DeathMessageListener(this, this.deathMessages, this.storageConfig), this);
        pluginManager.registerEvents(new DropChestListener(), this);
        // Off by default (storage.json "cheatBlockEnabled"): it cancels every non-survival game mode
        // change, which breaks the creative mode in moon/mars worlds and /gm, and blocks all game rules.
        if (this.storageConfig.isCheatBlockEnabled()) {
            pluginManager.registerEvents(new CheatBlockListener(this.messages), this);
        }
        pluginManager.registerEvents(new JoinLeaveListener(this.messages), this);
        pluginManager.registerEvents(new UpdateNotifyListener(this.updater), this);
        pluginManager.registerEvents(new ResourcePackListener(this.resourcePackSender), this);
        pluginManager.registerEvents(new PlayerSessionListener(this.databases, this.afkDetector, this.dayNight), this);
        pluginManager.registerEvents(new MoveListener(this.afkDetector), this);
        pluginManager.registerEvents(new ReplantListener(), this);
        pluginManager.registerEvents(this.stairSittingListener, this);
        pluginManager.registerEvents(this.vehicleListener, this);
        pluginManager.registerEvents(new WorldChangeListener(this, this.storageConfig, this.messages), this);
        this.signColorListener = new SignColorListener(this, this.taskScheduler);
        pluginManager.registerEvents(this.signColorListener, this);
        pluginManager.registerEvents(
                new FlagListener(this.flagRegistry, this.flagDesigns, this.flagItem, this.messages), this);
    }

    void registerCommands() {
        List<Command> commands = new ArrayList<>();

        commands.add(new PingCommand(this.bedrockPlayers, this.messages));
        commands.add(new ClearChatCommand(this.messages));
        commands.add(new ChatImageCommand(getLogger(), this.taskScheduler, this.messages));
        commands.add(new VehicleCommand(this.vehicleListener, this.messages));
        commands.add(new WorldsCommand(
                getLogger(), this.storageConfig, this.platform, this.taskScheduler, this.flagRegistry, this.messages));
        commands.add(new TrashCommand(this.messages));
        commands.add(new GameModeCommand(this.taskScheduler, this.messages));
        commands.add(new AFKCommand(this.afkDetector, this.messages));
        commands.add(new HomeCommand(this.databases, this.taskScheduler, this.messages));
        PlayerDatabase playerDatabase = this.databases.getPlayerDatabase();
        commands.add(new SeenCommand(playerDatabase, this.taskScheduler, this.afkDetector, this.messages));
        commands.add(new PlaytimeCommand(playerDatabase, this.taskScheduler, this.messages));
        commands.add(new DeathCommand(playerDatabase, this.taskScheduler, this.messages));
        commands.add(new InfoCommand(
                this,
                this.databases,
                this.taskScheduler,
                this.platform,
                this.afkDetector,
                this.bedrockPlayers,
                this.messages));
        commands.add(new DeathMessagesCommand(this, this.messages));
        InvseeCommand invseeCommand = new InvseeCommand(this.taskScheduler, this.platform, this.messages);
        commands.add(invseeCommand);
        getServer().getPluginManager().registerEvents(invseeCommand, this);

        SignCommand signCommand = new SignCommand(this.signColorListener, this.messages);
        commands.add(signCommand);
        getServer().getPluginManager().registerEvents(signCommand, this);
        commands.add(
                new FlagCommand(this.flagRegistry, this.flagDesigns, this.flagItem, this.taskScheduler, this.messages));

        this.quickMenu = new QuickMenu(
                this.taskScheduler, this.messages, this.databases.getHomeDatabase(), this.flagDesigns, signCommand);
        MenuItem menuItem = new MenuItem(this, this.messages);
        commands.add(new MenuCommand(this.quickMenu, menuItem, this.messages));
        getServer()
                .getPluginManager()
                .registerEvents(new QuickMenuListener(this.taskScheduler, this.quickMenu, menuItem), this);

        // The help lists all commands above, so it is created last
        HelpMenu helpMenu = new HelpMenu(this.quickMenu, this.messages);
        commands.add(new CyberEnteCommand(
                commands, helpMenu, this.bedrockPlayers, this.updater, this.serverRestart, this.messages));
        // Brigadier: the client gets the whole command tree (Bedrock via Geyser as choice lists)
        getLifecycleManager()
                .registerEventHandler(
                        LifecycleEvents.COMMANDS, event -> BrigadierCommands.register(event.registrar(), commands));
    }
    // endregion
}
