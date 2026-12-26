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
import de.datenente.cyberente.commands.help.HelpTopics;
import de.datenente.cyberente.commands.staff.FeedCommand;
import de.datenente.cyberente.commands.staff.GodCommand;
import de.datenente.cyberente.commands.staff.HealCommand;
import de.datenente.cyberente.commands.staff.VanishCommand;
import de.datenente.cyberente.commands.stats.DeathCommand;
import de.datenente.cyberente.commands.stats.InfoCommand;
import de.datenente.cyberente.commands.stats.InvseeCommand;
import de.datenente.cyberente.commands.stats.PlaytimeCommand;
import de.datenente.cyberente.commands.stats.SeenCommand;
import de.datenente.cyberente.commands.teleport.SetSpawnCommand;
import de.datenente.cyberente.commands.teleport.SpawnCommand;
import de.datenente.cyberente.commands.teleport.TeleportCommand;
import de.datenente.cyberente.commands.teleport.TeleportWarmup;
import de.datenente.cyberente.commands.teleport.TpaAnswerCommand;
import de.datenente.cyberente.commands.teleport.TpaCommand;
import de.datenente.cyberente.commands.teleport.TpaService;
import de.datenente.cyberente.commands.worlds.WorldsCommand;
import de.datenente.cyberente.configuration.MySQLConfig;
import de.datenente.cyberente.configuration.PluginConfig;
import de.datenente.cyberente.configuration.VehicleConfig;
import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.deathmessages.DeathMessages;
import de.datenente.cyberente.flags.BedrockFlagModel;
import de.datenente.cyberente.flags.FlagDesigns;
import de.datenente.cyberente.flags.FlagItem;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.inventories.GroupInventories;
import de.datenente.cyberente.inventories.GroupInventoryListener;
import de.datenente.cyberente.inventories.LockedItemsListener;
import de.datenente.cyberente.listeners.*;
import de.datenente.cyberente.listeners.UfoListener;
import de.datenente.cyberente.listeners.chicken.ChickenReward;
import de.datenente.cyberente.listeners.chicken.RandomChickenReward;
import de.datenente.cyberente.menu.HelpMenu;
import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.menu.MenuItem;
import de.datenente.cyberente.menu.QuickActionsDatapack;
import de.datenente.cyberente.menu.QuickMenu;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.moon.MoonCows;
import de.datenente.cyberente.moon.MoonRules;
import de.datenente.cyberente.moon.laser.LaserItem;
import de.datenente.cyberente.moon.laser.LaserListener;
import de.datenente.cyberente.moon.laser.MoonLasers;
import de.datenente.cyberente.moon.meteor.Meteoroids;
import de.datenente.cyberente.moon.station.MoonStation;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ExtendedVersion;
import de.datenente.cyberente.platform.ResourcePackPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.recipes.BreadRecipe;
import de.datenente.cyberente.recipes.PotionRecipe;
import de.datenente.cyberente.recipes.RandomRecipeListener;
import de.datenente.cyberente.recipes.RandomRecipes;
import de.datenente.cyberente.recipes.RecipeDiscoveries;
import de.datenente.cyberente.recipes.RecipesCommand;
import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.scheduler.PaperFoliaTaskScheduler;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.sitting.StairSittingListener;
import de.datenente.cyberente.special.AFKDetector;
import de.datenente.cyberente.special.DayNight;
import de.datenente.cyberente.special.PlayTime;
import de.datenente.cyberente.special.WorldLoader;
import de.datenente.cyberente.staff.GodMode;
import de.datenente.cyberente.staff.SilentContainers;
import de.datenente.cyberente.staff.Vanish;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.utils.worlds.WorldType;
import de.datenente.cyberente.utils.worlds.WorldTypes;
import de.datenente.cyberente.vehicles.CarModels;
import de.datenente.cyberente.vehicles.CarSettings;
import de.datenente.cyberente.vehicles.UfoFleet;
import de.datenente.cyberente.vehicles.UfoItem;
import de.datenente.cyberente.vehicles.UfoServices;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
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

    /** Kinds of worlds; plugins that build on this one add theirs. Also needed before {@link #onEnable()}. */
    final WorldTypes worldTypes = WorldTypes.bundled();

    Instant startTime;

    ServerPlatform platform;
    TaskScheduler taskScheduler;

    MySQLConfig mySQLConfig;
    PluginConfig pluginConfig;
    VehicleConfig vehicleConfig;
    WorldsConfig worldsConfig;
    Databases databases;

    AFKDetector afkDetector;
    DayNight dayNight;
    PlayTime playTime;
    WorldLoader worldLoader;

    BedrockPlayers bedrockPlayers;
    ResourcePackPlayers resourcePackPlayers;
    FlagDesigns flagDesigns;
    FlagItem flagItem;
    FlagRegistry flagRegistry;
    DeathMessages deathMessages;
    Messages messages;
    QuickMenu quickMenu;
    HelpTopics helpTopics;
    CyberEnteCommand cyberEnteCommand;
    RandomRecipes randomRecipes;
    RecipeDiscoveries recipeDiscoveries;
    UpdaterModule updaterModule;
    ServerRestart serverRestart;
    final CriticalWork criticalWork = new CriticalWork();

    StairSittingListener stairSittingListener;
    VehicleListener vehicleListener;
    UfoFleet ufoFleet;
    DeathSkullListener deathSkullListener;
    SignColorListener signColorListener;
    GodMode godMode;
    SilentContainers silentContainers;
    Vanish vanish;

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
        ExtendedVersion.check(logger, getServer().getPluginManager());
        this.taskScheduler = new PaperFoliaTaskScheduler(this);

        // Configuration
        this.mySQLConfig = new MySQLConfig(logger, dataDirectory);
        // Order matters: vehicle.json takes the vehicle section of config.json (up to 3.9.0) before config.json drops
        // it; config.json takes the settings of storage.json (up to 3.7.0) before that becomes worlds.json
        this.vehicleConfig = new VehicleConfig(logger, dataDirectory);
        this.pluginConfig = new PluginConfig(logger, dataDirectory);
        this.worldsConfig = new WorldsConfig(logger, dataDirectory, this.worldTypes);
        // All texts players see (messages.json); needed by almost everything below
        this.messages = new Messages(logger, dataDirectory);
        this.messages.load();

        // Hibernate
        this.databases = new Databases(logger, this.mySQLConfig, this.taskScheduler);
        this.databases.openDatabaseConnection();
        this.databases.startDatabaseConnectTask();

        // Features
        this.afkDetector = new AFKDetector(
                this.taskScheduler, this.platform, this.messages, this.pluginConfig.getAfkTimeoutSeconds());
        this.dayNight = new DayNight(this.taskScheduler, this.messages);
        this.playTime = new PlayTime(logger, this.taskScheduler, this.databases);
        this.worldLoader = new WorldLoader(logger, this.platform, this.worldsConfig, this.worldTypes);
        this.bedrockPlayers = new BedrockPlayers(logger);

        // Flags
        this.flagDesigns = new FlagDesigns(
                logger,
                dataDirectory,
                this.pluginConfig.getFlagMaxDisplays(),
                this.pluginConfig.getFlagMaxDesignSize());
        this.flagDesigns.load();
        this.flagItem = new FlagItem(this, this.messages);
        this.flagRegistry = new FlagRegistry(
                logger,
                this.taskScheduler,
                this.databases.getFlagDatabase(),
                this.flagDesigns,
                this.flagItem,
                new BedrockFlagModel(this, this.bedrockPlayers),
                this.pluginConfig.getFlagMaxPerChunk(),
                this.pluginConfig.getFlagUpdatePeriod(),
                this.messages);

        this.deathMessages = new DeathMessages(logger, dataDirectory);
        this.deathMessages.load();

        this.randomRecipes = new RandomRecipes(logger, this.worldsConfig);
        this.recipeDiscoveries = new RecipeDiscoveries(this);

        // Restart (ADR-026): never during critical work (installations, world management)
        this.serverRestart = new ServerRestart(
                logger,
                this.taskScheduler,
                this.messages,
                this.pluginConfig.getRestartMode(),
                this.pluginConfig.getRestartCountdownSeconds(),
                this.criticalWork);
        // Updater (ADR-025/026/027/030): checks on start and every checkIntervalMinutes, installs per command or
        // autoUpdate, restarts on its own only with autoRestart
        this.updaterModule = new UpdaterModule(
                this,
                getFile().toPath(),
                this.taskScheduler,
                this.messages,
                this.bedrockPlayers,
                this.serverRestart,
                this.criticalWork);

        registerListeners();
        registerCommands();

        // Special Features
        BreadRecipe.register(this, this.messages);
        PotionRecipe.register(this, this.messages);
        this.playTime.startPlayTimeTask();
        this.afkDetector.startAFKCheckTask();
        this.dayNight.startDayNightCycleTask();
        this.updaterModule.start();

        this.taskScheduler.runGlobalLater(this.worldLoader::load, WORLD_LOAD_DELAY_TICKS);
        this.taskScheduler.runGlobalLater(this::installQuickActions, WORLD_LOAD_DELAY_TICKS);
        // After the start, so the recipes of all plugins count
        this.taskScheduler.runGlobalLater(
                () -> this.randomRecipes.load(getServer().recipeIterator()), WORLD_LOAD_DELAY_TICKS);
        this.flagRegistry.load();
    }

    @Override
    public void onDisable() {
        getLogger().info("Plugin CyberEnte wird deaktiviert!");

        // 1. Stop all tasks first, so nothing touches state that is torn down below
        //    (includes the DB watchdog, the AFK check and the DayNight cycle)
        if (this.taskScheduler != null) safely("scheduler shutdown", this.taskScheduler::shutdown);
        // Running update downloads are cancelled, nothing is moved into the update folder afterwards
        if (this.updaterModule != null) safely("updater stop", this.updaterModule::stop);

        // 2. Entity / player state cleanup
        if (this.deathSkullListener != null) {
            safely("death inventory save", this.deathSkullListener::saveOpenInventories);
        }
        if (this.stairSittingListener != null) safely("seat cleanup", this.stairSittingListener::clean);
        if (this.vehicleListener != null) safely("car cleanup", this.vehicleListener::clean);
        if (this.ufoFleet != null) safely("ufo cleanup", () -> this.ufoFleet.clean(this.platform));
        if (this.flagRegistry != null && this.platform.supportsWorldEntityIteration()) {
            // Folia: flags belong to different regions; they are not persistent and vanish with their chunks
            safely("flag cleanup", this.flagRegistry::despawnAll);
        }
        if (this.silentContainers != null && this.platform.supportsWorldEntityIteration()) {
            // Paper: close the silent container copies after a last sync (Folia: players are on other threads)
            safely("silent container close", this.silentContainers::closeAll);
        }
        if (this.afkDetector != null) safely("AFK cleanup", this.afkDetector::removeAll);
        if (this.dayNight != null) safely("DayNight cleanup", this.dayNight::removeAll);

        // 3. Database
        if (this.databases != null) safely("database close", this.databases::close);

        // 4. Recipes
        safely("recipe reset", getServer()::resetRecipes);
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
        WorldType type = this.worldTypes.find(id).orElse(null);
        if (type == null) {
            getLogger().warning("Unknown generator id '" + id + "' for world " + worldName + ", using default.");
            return null;
        }
        return type.generator();
    }
    // endregion

    // region Registration
    void registerListeners() {
        PluginManager pluginManager = getServer().getPluginManager();

        this.resourcePackPlayers = new ResourcePackPlayers(this.bedrockPlayers);
        pluginManager.registerEvents(this.resourcePackPlayers, this);
        this.stairSittingListener = new StairSittingListener(this, this.platform, this.taskScheduler);
        this.vehicleListener = new VehicleListener(
                this,
                this.platform,
                this.taskScheduler,
                this.bedrockPlayers,
                this.messages,
                CarSettings.of(this.vehicleConfig),
                CarModels.bundled(getLogger()),
                this.worldsConfig,
                this.resourcePackPlayers);
        this.deathSkullListener = new DeathSkullListener(this, this.messages);

        pluginManager.registerEvents(new ChatListener(this.taskScheduler, this.messages), this);
        ChickenReward chickenReward = this.pluginConfig.isChickenRewardEnabled()
                ? new RandomChickenReward(this.messages)
                : ChickenReward.NONE;
        pluginManager.registerEvents(new ChickenPlantListener(this.taskScheduler, chickenReward, this.messages), this);
        pluginManager.registerEvents(new DeathListener(this.databases, this.messages), this);
        pluginManager.registerEvents(this.deathSkullListener, this);
        pluginManager.registerEvents(
                new DeathMessageListener(
                        this, this.deathMessages, this.worldsConfig, this.pluginConfig.isDeathMessagesEnabled()),
                this);
        pluginManager.registerEvents(new DropChestListener(this.pluginConfig.getDropChestRange()), this);
        // Off by default (config.json features.cheatBlock): it cancels every non-survival game mode
        // change, which breaks the creative mode in mars worlds and /gm, and blocks all game rules.
        if (this.pluginConfig.isCheatBlockEnabled()) {
            pluginManager.registerEvents(new CheatBlockListener(this.messages), this);
        }
        pluginManager.registerEvents(new JoinLeaveListener(this.messages), this);
        pluginManager.registerEvents(new UpdateNotifyListener(this.updaterModule), this);
        pluginManager.registerEvents(new ResourcePackListener(this.updaterModule), this);
        pluginManager.registerEvents(new PlayerSessionListener(this.databases, this.afkDetector, this.dayNight), this);
        // Own inventory per world group
        GroupInventories inventories =
                new GroupInventories(this, this.databases, this.taskScheduler, this.worldsConfig, this.messages);
        pluginManager.registerEvents(new GroupInventoryListener(inventories), this);
        pluginManager.registerEvents(new LockedItemsListener(inventories), this);
        inventories.start();
        pluginManager.registerEvents(new MoveListener(this.afkDetector), this);
        pluginManager.registerEvents(new ReplantListener(), this);
        pluginManager.registerEvents(this.stairSittingListener, this);
        pluginManager.registerEvents(this.vehicleListener, this);
        // The moon: survival with low gravity, cows with helmets, the space station, meteoroids and lasers
        MoonRules moonRules = new MoonRules(this);
        pluginManager.registerEvents(moonRules, this);
        pluginManager.registerEvents(new WorldChangeListener(moonRules, this.messages), this);
        MoonCows moonCows = new MoonCows(this, this.taskScheduler, this.bedrockPlayers);
        pluginManager.registerEvents(moonCows, this);
        moonCows.start();
        LaserItem laserItem = new LaserItem(this, this.messages);
        laserItem.registerRecipe(this);
        MoonLasers lasers =
                new MoonLasers(this, this.taskScheduler, laserItem, this.resourcePackPlayers, this.bedrockPlayers);
        pluginManager.registerEvents(new LaserListener(lasers, laserItem, this.taskScheduler, this.messages), this);
        MoonStation moonStation = new MoonStation(this, getLogger(), this.taskScheduler, lasers);
        pluginManager.registerEvents(moonStation, this);

        UfoItem ufoItem = new UfoItem(this, this.messages);
        ufoItem.registerRecipe(this);
        this.ufoFleet = new UfoFleet(
                new UfoServices(
                        this,
                        this.taskScheduler,
                        this.bedrockPlayers,
                        this.resourcePackPlayers::hasPack,
                        this.messages),
                ufoItem,
                moonStation::landingPlace);
        pluginManager.registerEvents(
                new UfoListener(this, this.ufoFleet, ufoItem, this.taskScheduler, this.bedrockPlayers, this.messages),
                this);
        new Meteoroids(this.taskScheduler, lasers).start();
        this.signColorListener = new SignColorListener(this, this.taskScheduler);
        pluginManager.registerEvents(this.signColorListener, this);
        pluginManager.registerEvents(
                new FlagListener(this.flagRegistry, this.flagDesigns, this.flagItem, this.messages), this);
        pluginManager.registerEvents(
                new RandomRecipeListener(this.randomRecipes, this.recipeDiscoveries, this.messages), this);

        // Staff tools (/god, /vanish)
        this.godMode = new GodMode(this);
        pluginManager.registerEvents(this.godMode, this);
        this.silentContainers = new SilentContainers(this.taskScheduler, this.getLogger());
        pluginManager.registerEvents(this.silentContainers, this);
        this.vanish = new Vanish(
                this,
                this.taskScheduler,
                new Vanish.Settings(
                        this.pluginConfig.isVanishItemPickup(),
                        this.pluginConfig.isVanishSilentContainers(),
                        this.pluginConfig.isVanishGlow()),
                this.silentContainers,
                this.messages);
        pluginManager.registerEvents(this.vanish, this);
    }

    void registerCommands() {
        List<Command> commands = new ArrayList<>();

        commands.add(new PingCommand(this.bedrockPlayers, this.messages));
        commands.add(new ClearChatCommand(this.messages));
        commands.add(new ChatImageCommand(
                getLogger(),
                this.taskScheduler,
                this.messages,
                this.pluginConfig.getChatImageCooldownSeconds(),
                this.pluginConfig.getChatImageMaxWidth(),
                this.pluginConfig.getChatImageMaxHeight()));
        commands.add(new WorldsCommand(
                getLogger(),
                this.worldsConfig,
                this.worldTypes,
                this.platform,
                this.taskScheduler,
                this.flagRegistry,
                this.criticalWork,
                this.messages));
        commands.add(new RecipesCommand(this.randomRecipes, this.recipeDiscoveries, this.messages));
        commands.add(new TrashCommand(this.messages));
        commands.add(new GameModeCommand(this.taskScheduler, this.messages));
        commands.add(new AFKCommand(this.afkDetector, this.messages));
        commands.add(
                new HomeCommand(this.databases, this.taskScheduler, this.messages, this.pluginConfig.getMaxHomes()));
        PlayerDatabase playerDatabase = this.databases.getPlayerDatabase();
        commands.add(new SeenCommand(playerDatabase, this.taskScheduler, this.afkDetector, this.messages));
        commands.add(new PlaytimeCommand(
                playerDatabase, this.taskScheduler, this.messages, this.pluginConfig.getStatsTopLimit()));
        commands.add(new DeathCommand(
                playerDatabase, this.taskScheduler, this.messages, this.pluginConfig.getStatsTopLimit()));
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

        SignCommand signCommand =
                new SignCommand(this.signColorListener, this.messages, this.pluginConfig.getSignRange());
        commands.add(signCommand);
        getServer().getPluginManager().registerEvents(signCommand, this);
        commands.add(new FlagCommand(
                this.flagRegistry,
                this.flagDesigns,
                this.flagItem,
                this.taskScheduler,
                this.messages,
                new FlagItem.Limits(this.pluginConfig.getFlagMaxLength(), this.pluginConfig.getFlagMaxHeight())));

        MenuDialogs dialogs = new MenuDialogs(this.taskScheduler, this.messages);
        this.quickMenu = new QuickMenu(
                dialogs,
                this.messages,
                this.databases.getHomeDatabase(),
                this.flagDesigns,
                signCommand,
                this.vehicleListener);
        MenuItem menuItem = new MenuItem(this, this.messages);
        commands.add(new MenuCommand(this.quickMenu, menuItem, this.messages));
        commands.add(new VehicleCommand(this.vehicleListener, this.quickMenu, this.bedrockPlayers, this.messages));
        getServer()
                .getPluginManager()
                .registerEvents(new QuickMenuListener(this.taskScheduler, this.quickMenu, menuItem), this);

        // Teleports and staff tools
        TeleportWarmup teleportWarmup = new TeleportWarmup(this.taskScheduler, this.messages);
        getServer().getPluginManager().registerEvents(teleportWarmup, this);
        commands.add(new SpawnCommand(
                this.taskScheduler, this.messages, teleportWarmup, this.pluginConfig.getSpawnWarmupSeconds()));
        commands.add(new SetSpawnCommand(this.taskScheduler, this.messages));
        commands.add(new TeleportCommand(this.taskScheduler, this.messages));
        TpaService tpaService = new TpaService(
                this.taskScheduler,
                this.messages,
                this.bedrockPlayers,
                dialogs,
                teleportWarmup,
                new TpaService.Settings(
                        this.pluginConfig.getTpaTimeoutSeconds(),
                        this.pluginConfig.getTpaCooldownSeconds(),
                        this.pluginConfig.getTpaWarmupSeconds()));
        getServer().getPluginManager().registerEvents(tpaService, this);
        commands.add(TpaCommand.tpa(tpaService, this.messages));
        commands.add(TpaCommand.tpaHere(tpaService, this.messages));
        commands.add(TpaAnswerCommand.accept(tpaService, this.messages));
        commands.add(TpaAnswerCommand.deny(tpaService, this.messages));
        commands.add(new HealCommand(this.taskScheduler, this.messages));
        commands.add(new FeedCommand(this.taskScheduler, this.messages));
        commands.add(new GodCommand(this.godMode, this.taskScheduler, this.messages));
        commands.add(new VanishCommand(this.vanish, this.taskScheduler, this.messages));

        // The help lists all commands above, so it is created last
        this.helpTopics = HelpTopics.bundled(getLogger());
        HelpMenu helpMenu = new HelpMenu(dialogs, this.messages, this.helpTopics);
        this.cyberEnteCommand = new CyberEnteCommand(
                commands,
                this.helpTopics,
                helpMenu,
                this.bedrockPlayers,
                this.updaterModule,
                this.serverRestart,
                this.messages);
        commands.add(this.cyberEnteCommand);
        // Brigadier: the client gets the whole command tree (Bedrock via Geyser as choice lists)
        getLifecycleManager()
                .registerEventHandler(
                        LifecycleEvents.COMMANDS, event -> BrigadierCommands.register(event.registrar(), commands));
    }
    // endregion
}
