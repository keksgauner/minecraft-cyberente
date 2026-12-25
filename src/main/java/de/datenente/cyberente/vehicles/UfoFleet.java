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
package de.datenente.cyberente.vehicles;

import de.datenente.cyberente.moon.MoonRules;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.vehicles.UfoTrip.Phase;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jspecify.annotations.Nullable;

/**
 * All UFOs: turns the item into a {@link Ufo} and back, knows the way between the earth and the moon and carries the
 * players to the other world.
 *
 * <p>The earth is the main world of the server, the moon the first world with the moon generator. On the moon a UFO
 * lands next to the station, on the earth where the pilot started from (else at the spawn).
 *
 * <p>A UFO exists only while it has a pilot, like a car. The item is taken while it flies; a mark on the pilot says
 * that they get it back, also after a crash or a restart ({@link #giveBackOwed}).
 */
public final class UfoFleet {

    /**
     * Getting out or changing the world high in the air: the riders sink slowly for this long. Slow falling covers
     * about 170 blocks in 20 seconds, a UFO can be more than 400 blocks above the ground.
     */
    static final int SAFE_FALL_TICKS = 60 * 20;

    /** Higher above the ground than this, getting out would hurt. */
    static final double SAFE_GAP = 3;

    private final UfoServices services;
    private final UfoItem item;

    /** Where a UFO lands in a moon world, if that world has a station. On the global region. */
    private final Function<World, Optional<Location>> moonLanding;

    /** UFOs by the UUID of their seats and of their Bedrock stand-in. Folia: they tick on different regions. */
    private final Map<UUID, Ufo> ufos = new ConcurrentHashMap<>();

    /** Players being put on a passenger seat right now, see {@link #isBoarding}. */
    private final Set<UUID> boarding = ConcurrentHashMap.newKeySet();

    /** Pilots between two worlds: their UFO is gone, the next one not there yet. */
    private final Set<UUID> travelling = ConcurrentHashMap.newKeySet();

    /** Set on a pilot while their item is a flying UFO. */
    private final NamespacedKey owedKey;

    /** Where the pilot left the earth (block x and z), on the pilot. */
    private final NamespacedKey homeKey;

    public UfoFleet(UfoServices services, UfoItem item, Function<World, Optional<Location>> moonLanding) {
        this.services = services;
        this.item = item;
        this.moonLanding = moonLanding;
        this.owedKey = new NamespacedKey(services.plugin(), "ufo_owed");
        this.homeKey = new NamespacedKey(services.plugin(), "ufo_home");
    }

    // region Registry
    public @Nullable Ufo of(Entity entity) {
        return this.ufos.get(entity.getUniqueId());
    }

    public Set<Ufo> all() {
        return Set.copyOf(this.ufos.values());
    }

    private void register(Ufo ufo) {
        this.ufos.put(ufo.getSeat().getUniqueId(), ufo);
        this.ufos.put(ufo.getBedrockBody().getUniqueId(), ufo);
        ufo.getPassengerSeats().forEach(seat -> this.ufos.put(seat.getUniqueId(), ufo));
    }

    void forget(Ufo ufo) {
        this.ufos.values().removeIf(ufo::equals);
    }

    /**
     * Removes all UFOs (plugin disable); the pilots get their items when they join again. Folia: the UFOs belong to
     * different regions and cannot be removed from this thread, their entities are not saved anyway.
     */
    public void clean(ServerPlatform platform) {
        if (!platform.supportsWorldEntityIteration()) return;
        all().forEach(this::dissolve);
    }
    // endregion

    // region Item
    /** The player used the item in their main hand: it becomes a UFO with them as pilot. On the player's thread. */
    public void launchFromItem(Player player) {
        if (player.isInsideVehicle() || this.travelling.contains(player.getUniqueId())) {
            this.services.messages().send(player, "ufo.already-riding");
            return;
        }
        Ufo ufo = Ufo.spawn(player, Phase.MANUAL, this.services, this);
        if (ufo == null) return;
        register(ufo);
        player.getInventory().getItemInMainHand().subtract();
        player.getPersistentDataContainer().set(this.owedKey, PersistentDataType.BOOLEAN, true);
        Location location = player.getLocation();
        location.getWorld().playSound(location, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.5f);
        boolean bedrock = this.services.bedrockPlayers().isBedrock(player);
        this.services.messages().send(player, bedrock ? "ufo.controls.bedrock" : "ufo.controls");
    }

    /**
     * Gives a player the item of a UFO that no longer flies, if they are owed one: after getting out, and after
     * joining when the UFO was lost (quit, crash, restart). On the player's thread.
     */
    public void giveBackOwed(Player player) {
        if (!player.getPersistentDataContainer().has(this.owedKey)) return;
        // Still flying: the item comes back when they get out
        if (player.getVehicle() != null && of(player.getVehicle()) != null) return;
        player.getPersistentDataContainer().remove(this.owedKey);
        Location location = player.getLocation();
        if (player.isDead()) {
            location.getWorld().dropItemNaturally(location, this.item.create());
            return;
        }
        player.getInventory()
                .addItem(this.item.create())
                .values()
                .forEach(rest -> location.getWorld().dropItemNaturally(location, rest));
    }
    // endregion

    // region Getting in and out
    /** Puts a player on a free passenger seat. On the region of the UFO. */
    public boolean seat(Player player, Ufo ufo) {
        Pig seat = ufo.freeSeat();
        if (seat == null) return false;
        this.boarding.add(player.getUniqueId());
        try {
            return seat.addPassenger(player);
        } finally {
            this.boarding.remove(player.getUniqueId());
        }
    }

    /** Whether the fleet is seating this player right now: nobody else may get onto the seats. */
    public boolean isBoarding(Entity entity) {
        return this.boarding.contains(entity.getUniqueId());
    }

    /**
     * The pilot got out: the UFO becomes the item again. On the region of the UFO, after the dismount; the pilot may be
     * somewhere else by then (teleport, respawn), so what concerns them runs on their own thread. Offline pilots get
     * the item when they join again.
     */
    public void leave(Ufo ufo, Player pilot) {
        if (ufo.isRemoved()) return;
        boolean high = ufo.gap() > SAFE_GAP;
        dissolve(ufo);
        this.services
                .scheduler()
                .runOn(
                        pilot,
                        () -> {
                            if (high) fallSafely(pilot);
                            giveBackOwed(pilot);
                        },
                        null);
    }

    /** Removes a UFO; whoever still sits in it high above the ground sinks slowly. On the region of the UFO. */
    public void dissolve(Ufo ufo) {
        if (ufo.isRemoved()) return;
        List<Player> riders = ufo.riders();
        boolean high = ufo.gap() > SAFE_GAP;
        ufo.remove();
        if (high) riders.forEach(UfoFleet::fallSafely);
    }

    /** A passenger got out or quits. On the region of the UFO, which is the passenger's. */
    public void passengerLeft(Ufo ufo, Player passenger) {
        if (!ufo.isRemoved() && ufo.gap() > SAFE_GAP) fallSafely(passenger);
    }

    /**
     * A player joins: whoever lost a UFO by a crash or a restart gets the item back, and may still be high in the
     * air. On the player's thread.
     */
    public void rejoin(Player player) {
        if (!player.getPersistentDataContainer().has(this.owedKey)) return;
        fallSafely(player);
        giveBackOwed(player);
    }

    /** A player quits: a trip they were on is over, the item comes back when they join again. */
    public void quit(Player player) {
        this.travelling.remove(player.getUniqueId());
    }

    /** Also on the moon: its own slow falling is missing where the world change is not noticed (Folia). */
    private static void fallSafely(Player player) {
        if (!player.isOnline()) return;
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, SAFE_FALL_TICKS, 0));
    }
    // endregion

    // region Trip
    /** Finds where the trip of a UFO goes and tells it ({@link Ufo#cleared} or {@link Ufo#refused}). */
    void route(Ufo ufo, Player pilot) {
        World from = pilot.getWorld();
        int[] home = pilot.getPersistentDataContainer().get(this.homeKey, PersistentDataType.INTEGER_ARRAY);
        // Worlds and the mark of the station belong to the global region
        this.services.scheduler().runGlobal(() -> {
            World earth = Bukkit.getWorlds().getFirst();
            Location target;
            String messageKey;
            if (MoonRules.isMoon(from)) {
                target = home != null && home.length == 2
                        ? new Location(earth, home[0] + 0.5, 0, home[1] + 0.5)
                        : earth.getSpawnLocation();
                messageKey = "ufo.trip.to-earth";
            } else if (from.equals(earth)) {
                World moon = Bukkit.getWorlds().stream()
                        .filter(MoonRules::isMoon)
                        .findFirst()
                        .orElse(null);
                if (moon == null) {
                    tell(ufo, () -> ufo.refused("ufo.trip.no-moon"));
                    return;
                }
                target = this.moonLanding.apply(moon).orElseGet(moon::getSpawnLocation);
                messageKey = "ufo.trip.to-moon";
            } else {
                tell(ufo, () -> ufo.refused("ufo.trip.no-route"));
                return;
            }
            target.setY(target.getWorld().getMaxHeight() - UfoTrip.ARRIVE_BELOW_TOP);
            tell(ufo, () -> ufo.cleared(target, messageKey));
        });
    }

    private void tell(Ufo ufo, Runnable message) {
        this.services.scheduler().runOn(ufo.getSeat(), message, null);
    }

    /**
     * The UFO is above the sky: it disappears here, the pilot changes the world and gets a new one there, which takes
     * the passengers in again. Entities with riders cannot change the world. On the region of the UFO.
     */
    void depart(Ufo ufo) {
        Player pilot = ufo.pilot();
        Location target = ufo.destination();
        List<Player> passengers = ufo.passengers();
        Location from = ufo.getSeat().getLocation();
        if (pilot == null || target == null) {
            ufo.remove();
            return;
        }
        if (!MoonRules.isMoon(from.getWorld())) {
            int[] home = {from.getBlockX(), from.getBlockZ()};
            pilot.getPersistentDataContainer().set(this.homeKey, PersistentDataType.INTEGER_ARRAY, home);
        }
        target.setYaw(from.getYaw());
        from.getWorld().spawnParticle(Particle.END_ROD, from, 120, 1.5, 1.5, 1.5, 0.3);
        from.getWorld().playSound(from, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 2f, 0.6f);
        ufo.remove();
        fallSafely(pilot);
        passengers.forEach(UfoFleet::fallSafely);
        this.travelling.add(pilot.getUniqueId());

        pilot.teleportAsync(target)
                .thenAccept(arrived -> this.services
                        .scheduler()
                        .runOn(
                                pilot,
                                () -> arrive(pilot, passengers, Boolean.TRUE.equals(arrived)),
                                () -> this.travelling.remove(pilot.getUniqueId())));
    }

    /** On the pilot's thread, in the other world if the teleport worked. */
    private void arrive(Player pilot, List<Player> passengers, boolean arrived) {
        this.travelling.remove(pilot.getUniqueId());
        fallSafely(pilot);
        Ufo ufo = arrived ? Ufo.spawn(pilot, Phase.DESCENT, this.services, this) : null;
        if (ufo == null) {
            giveBackOwed(pilot);
            return;
        }
        register(ufo);
        Location place = pilot.getLocation();
        place.getWorld().playSound(place, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 2f, 0.9f);
        for (Player passenger : passengers) {
            if (!passenger.isOnline()) continue;
            passenger.teleportAsync(place).thenAccept(followed -> {
                if (!Boolean.TRUE.equals(followed)) return;
                this.services
                        .scheduler()
                        .runOn(
                                passenger,
                                () -> {
                                    fallSafely(passenger);
                                    if (!ufo.isRemoved()) seat(passenger, ufo);
                                },
                                null);
            });
        }
    }
    // endregion
}
