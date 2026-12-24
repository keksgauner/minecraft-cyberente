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
package de.datenente.cyberente.listeners;

import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ResourcePackPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.worlds.generators.MarsGenerator;
import de.datenente.cyberente.utils.worlds.generators.MoonGenerator;
import de.datenente.cyberente.vehicles.Car;
import de.datenente.cyberente.vehicles.CarModel;
import de.datenente.cyberente.vehicles.CarModels;
import de.datenente.cyberente.vehicles.CarOptions;
import de.datenente.cyberente.vehicles.CarServices;
import de.datenente.cyberente.vehicles.CarSettings;
import de.datenente.cyberente.vehicles.HornKind;
import de.datenente.cyberente.vehicles.HornSpeaker;
import de.datenente.cyberente.vehicles.HornTune;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Spawns and removes cars ({@link Car}). A car exists only while it has a driver: getting out
 * (shift), quitting, dying or teleporting removes it.
 */
public class VehicleListener implements Listener {

    /** Body colors for {@code /vehicle color <color>} (English names, shown in German), default {@link #DEFAULT_COLOR}. */
    public static final Map<String, Material> COLORS = Map.ofEntries(
            Map.entry("red", Material.RED_CONCRETE),
            Map.entry("blue", Material.BLUE_CONCRETE),
            Map.entry("light_blue", Material.LIGHT_BLUE_CONCRETE),
            Map.entry("green", Material.GREEN_CONCRETE),
            Map.entry("yellow", Material.YELLOW_CONCRETE),
            Map.entry("orange", Material.ORANGE_CONCRETE),
            Map.entry("purple", Material.PURPLE_CONCRETE),
            Map.entry("pink", Material.PINK_CONCRETE),
            Map.entry("black", Material.BLACK_CONCRETE),
            Map.entry("white", Material.WHITE_CONCRETE),
            Map.entry("gray", Material.GRAY_CONCRETE),
            Map.entry("cyan", Material.CYAN_CONCRETE));

    public static final String DEFAULT_COLOR = "red";
    public static final List<String> COLOR_NAMES =
            COLORS.keySet().stream().sorted().toList();

    final Plugin plugin;
    final ServerPlatform platform;
    final TaskScheduler scheduler;
    final BedrockPlayers bedrockPlayers;

    /**
     * Cars by the UUID of their seat and of their Bedrock stand-in body. Folia: cars tick on
     * different region threads.
     */
    final Map<UUID, Car> cars = new ConcurrentHashMap<>();

    final Messages messages;

    /** Top speeds and horns from config.json. */
    final CarSettings settings;

    /** Whether a player has loaded the resource pack: horn sounds and the car model come from it. */
    final ResourcePackPlayers resourcePackPlayers;

    /** Plays horns as pack sound or note blocks, depending on the listener. */
    final HornSpeaker hornSpeaker;

    final CarServices carServices;

    /** Players being put on a passenger seat right now (so {@link #onBodyEnter} lets them in). */
    final Set<UUID> boarding = ConcurrentHashMap.newKeySet();

    /** Knows the space worlds, where some models are faster. */
    final WorldsConfig worldsConfig;

    /** The car models from car-models.json. */
    final CarModels models;

    /** The player's horn ({@link HornKind#id}) in their PersistentDataContainer; applies to every car they spawn. */
    final NamespacedKey hornKey;

    /** The player's car colour (a key of {@link #COLORS}), like {@link #hornKey}. */
    final NamespacedKey colorKey;

    /** The player's car model ({@link CarModel#id}), like {@link #hornKey}. */
    final NamespacedKey modelKey;

    public VehicleListener(
            Plugin plugin,
            ServerPlatform platform,
            TaskScheduler scheduler,
            BedrockPlayers bedrockPlayers,
            Messages messages,
            CarSettings settings,
            CarModels models,
            WorldsConfig worldsConfig,
            ResourcePackPlayers resourcePackPlayers) {
        this.settings = settings;
        this.models = models;
        this.worldsConfig = worldsConfig;
        this.colorKey = new NamespacedKey(plugin, "car_color");
        this.modelKey = new NamespacedKey(plugin, "car_model");
        this.resourcePackPlayers = resourcePackPlayers;
        this.hornSpeaker = new HornSpeaker(resourcePackPlayers::hasPack);
        this.hornKey = new NamespacedKey(plugin, "car_horn");
        this.plugin = plugin;
        this.platform = platform;
        this.scheduler = scheduler;
        this.bedrockPlayers = bedrockPlayers;
        this.messages = messages;
        this.carServices = new CarServices(
                plugin, scheduler, bedrockPlayers, resourcePackPlayers::hasPack, messages, settings, this.hornSpeaker);
    }

    /** Removes all cars (plugin disable). */
    public void clean() {
        if (!this.platform.supportsWorldEntityIteration()) {
            // Folia: the cars belong to different regions and cannot be removed from this thread.
            // All their entities are non-persistent, so they are discarded on chunk unload/shutdown.
            this.plugin.getLogger().info("Skipping car cleanup on Folia (entities are non-persistent).");
            return;
        }
        for (Car car : Set.copyOf(this.cars.values())) {
            car.remove();
        }
        this.cars.clear();
    }

    /** Spawns a car with the player's model, colour and horn and seats them as driver. On the player's thread. */
    public void spawnCar(Player player) {
        if (player.isInsideVehicle()) {
            this.messages.send(player, "vehicle.already-riding");
            return;
        }
        String color = colorOf(player);
        Car car = Car.spawn(
                player,
                new CarOptions(
                        modelOf(player), color, COLORS.get(color), hornOf(player), isSpaceWorld(player.getWorld())),
                this.carServices,
                removed -> {
                    this.cars.remove(removed.getSeat().getUniqueId());
                    this.cars.remove(removed.getBedrockBody().getUniqueId());
                    removed.getPassengerSeats().forEach(seat -> this.cars.remove(seat.getUniqueId()));
                });
        if (car != null) {
            this.cars.put(car.getSeat().getUniqueId(), car);
            this.cars.put(car.getBedrockBody().getUniqueId(), car);
            car.getPassengerSeats().forEach(seat -> this.cars.put(seat.getUniqueId(), car));
        }
    }

    public CarModels models() {
        return this.models;
    }

    /** Top speed of a car model in km/h in the player's world, for the model lists. On the player's thread. */
    public long maxSpeedKmh(Player player, CarModel model) {
        return this.settings.maxSpeedKmh(model.id(), isSpaceWorld(player.getWorld()));
    }

    /** Space worlds of worlds.json, and moon and mars worlds from the bukkit.yml. */
    boolean isSpaceWorld(World world) {
        return world.getGenerator() instanceof MoonGenerator
                || world.getGenerator() instanceof MarsGenerator
                || this.worldsConfig.isSpaceWorld(world.getName());
    }

    /** The player's car colour, default {@link #DEFAULT_COLOR}. On the player's thread. */
    public String colorOf(Player player) {
        String stored = player.getPersistentDataContainer().get(this.colorKey, PersistentDataType.STRING);
        return stored != null && COLORS.containsKey(stored) ? stored : DEFAULT_COLOR;
    }

    /** Stores the player's colour and repaints the car they are driving. On the player's thread (= the car's region). */
    public void setColor(Player player, String color) {
        player.getPersistentDataContainer().set(this.colorKey, PersistentDataType.STRING, color);
        Car car = drivenCar(player);
        if (car != null) car.setColor(color, COLORS.get(color));
    }

    /** The player's car model, default {@link CarModel#DEFAULT_ID}. On the player's thread. */
    public CarModel modelOf(Player player) {
        String stored = player.getPersistentDataContainer().get(this.modelKey, PersistentDataType.STRING);
        return this.models.orDefault(stored == null ? CarModel.DEFAULT_ID : stored);
    }

    /**
     * Stores the player's model; it applies to the next car (the boxes of a model differ too much to swap them while
     * driving). On the player's thread.
     *
     * @return whether the player is driving a car right now
     */
    public boolean setModel(Player player, CarModel model) {
        player.getPersistentDataContainer().set(this.modelKey, PersistentDataType.STRING, model.id());
        return drivenCar(player) != null;
    }

    @Nullable Car drivenCar(Player player) {
        Entity vehicle = player.getVehicle();
        return vehicle == null ? null : carOf(vehicle);
    }

    /** The player's horn, default {@link HornKind#CLASSIC}. On the player's thread. */
    public HornKind hornOf(Player player) {
        String stored = player.getPersistentDataContainer().get(this.hornKey, PersistentDataType.STRING);
        return stored == null ? HornKind.CLASSIC : HornKind.parse(stored).orElse(HornKind.CLASSIC);
    }

    /** Stores the player's horn and switches the car he is driving. On the player's thread (= the car's region). */
    public void setHorn(Player player, HornKind kind) {
        player.getPersistentDataContainer().set(this.hornKey, PersistentDataType.STRING, kind.id());
        Car car = drivenCar(player);
        if (car != null) car.setHorn(kind);
    }

    /** Plays the horn once to the player only (after choosing it). On the player's thread. */
    public void previewHorn(Player player, HornKind kind) {
        HornTune tune = this.settings.horn(kind);
        for (int tick = 0; tick <= tune.length(); tick++) {
            List<HornTune.Note> notes = tune.notesAt(tick);
            if (notes.isEmpty()) continue;
            boolean first = tick == 0;
            // Delays start at 1 tick (0 throws on Folia)
            this.scheduler.runOnLater(
                    player,
                    () -> this.hornSpeaker.playTo(player, player.getLocation(), tune, notes, first),
                    null,
                    tick + 1L);
        }
    }

    Car carOf(Entity entity) {
        return this.cars.get(entity.getUniqueId());
    }

    /** The driver got out (shift, teleport, death ...): the car disappears. A passenger getting out changes nothing. */
    @EventHandler
    public void onEntityDismount(EntityDismountEvent dismountEvent) {
        Car car = carOf(dismountEvent.getDismounted());
        if (car == null || car.isPassengerSeat(dismountEvent.getDismounted())) return;
        // The driver, or the Bedrock model (else Bedrock players would see a car standing still)
        boolean driver = dismountEvent.getEntity() instanceof Player;
        if (!driver && dismountEvent.getEntity() != car.getBedrockBody()) return;
        // Remove after the dismount has finished
        this.scheduler.runOn(car.getSeat(), car::remove, null);
    }

    /** Java players joining later must not see the Bedrock stand-in bodies either. */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent joinEvent) {
        Player player = joinEvent.getPlayer();
        // One line per join: shows on the live server whether Bedrock players are detected
        this.plugin.getLogger().info("Join " + player.getName() + ": " + this.bedrockPlayers.describe(player));
        if (this.bedrockPlayers.isBedrock(player)) return;
        for (Car car : Set.copyOf(this.cars.values())) {
            // On the car's region: hiding touches the tracker of the hidden entity
            this.scheduler.runOn(car.getSeat(), () -> player.hideEntity(this.plugin, car.getBedrockBody()), null);
        }
    }

    /**
     * Loaded the resource pack: the player sees the cars as one item model; declined or failed: as block displays
     * again. Other states (accepted, downloaded) are still on the way.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent statusEvent) {
        Player player = statusEvent.getPlayer();
        if (this.bedrockPlayers.isBedrock(player)) return;
        Boolean packModel = switch (statusEvent.getStatus()) {
            case SUCCESSFULLY_LOADED -> true;
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> false;
            default -> null;
        };
        if (packModel == null) return;
        for (Car car : Set.copyOf(this.cars.values())) {
            this.scheduler.runOn(car.getSeat(), () -> car.showTo(player, packModel, this.plugin), null);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent quitEvent) {
        Entity vehicle = quitEvent.getPlayer().getVehicle();
        if (vehicle == null) return;
        Car car = carOf(vehicle);
        // A passenger leaving the server is only ejected
        if (car != null && !car.isPassengerSeat(vehicle)) car.remove();
    }

    /**
     * The invisible seats must not be leashed or otherwise used. A right click on a car (a seat, or the driver or a
     * passenger in it) puts the player on a free passenger seat. On the clicker's thread; the car is next to them, so
     * on Folia in the same region.
     */
    @EventHandler(ignoreCancelled = true)
    public void onSeatInteract(PlayerInteractEntityEvent interactEvent) {
        Entity clicked = interactEvent.getRightClicked();
        Car car = carOf(clicked);
        if (car == null && clicked instanceof Player rider && rider.getVehicle() != null) {
            car = carOf(rider.getVehicle());
        }
        if (car == null) return;
        interactEvent.setCancelled(true);
        Player player = interactEvent.getPlayer();
        if (player.isInsideVehicle()) return;
        Pig seat = car.freeSeat();
        if (seat == null) {
            this.messages.send(player, car.getPassengerSeats().isEmpty() ? "vehicle.no-seats" : "vehicle.full");
            return;
        }
        this.boarding.add(player.getUniqueId());
        try {
            if (seat.addPassenger(player)) this.messages.send(player, "vehicle.boarded");
        } finally {
            this.boarding.remove(player.getUniqueId());
        }
    }

    /** Bedrock players see the armor stand with the car model: they must not take the model off. */
    @EventHandler(ignoreCancelled = true)
    public void onBedrockBodyManipulate(PlayerArmorStandManipulateEvent manipulateEvent) {
        if (carOf(manipulateEvent.getRightClicked()) != null) manipulateEvent.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSeatDamage(EntityDamageEvent damageEvent) {
        if (carOf(damageEvent.getEntity()) != null) damageEvent.setCancelled(true);
    }

    /** Nobody else may get into the car (the seats are vehicles), except passengers getting in by right click. */
    @EventHandler(ignoreCancelled = true)
    public void onBodyEnter(VehicleEnterEvent enterEvent) {
        if (carOf(enterEvent.getVehicle()) == null) return;
        if (this.boarding.contains(enterEvent.getEntered().getUniqueId())) return;
        enterEvent.setCancelled(true);
    }
}
