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

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.vehicles.UfoFlight.Controls;
import de.datenente.cyberente.vehicles.UfoTrip.Phase;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.jspecify.annotations.Nullable;

/**
 * A flying saucer for up to four players. The pilot flies it like a {@link Car} (W/S, A/D), with the jump key up and
 * the sprint key down; it hovers without keys. Its underside always turns.
 *
 * <p>It also flies on its own between the earth and the moon ({@link UfoTrip}): the pilot starts the trip with the key
 * for swapping hands, or by flying above the sky. The {@link UfoFleet} knows where it goes and carries the players
 * to the other world, where a new UFO takes them down.
 *
 * <p>Runs on the seat's entity scheduler (Folia: the region owning the UFO), like a car.
 */
public final class Ufo implements Consumer<TaskHandle> {

    static final int STATUS_INTERVAL_TICKS = 4;
    static final int HUM_INTERVAL_TICKS = 40;
    static final int COUNTDOWN_INTERVAL_TICKS = 20;

    /** Without an answer where to fly after this many ticks, the start is called off. */
    static final int ROUTE_TIMEOUT_TICKS = 2 * UfoTrip.WARMUP_TICKS;

    /** The light below the UFO during the warm-up reaches this far down. */
    static final int BEAM_LENGTH = 6;

    /** From the feet of the seat to the top of the dome. */
    static final double HEIGHT = 2.5;

    private static final Vector DOWN = new Vector(0, -1, 0);

    private final UfoBody body;
    private final UfoServices services;
    private final UfoFleet fleet;
    private final UfoFlight flight;

    /** The pilot plays Bedrock and steers with the view, see {@link Car}. */
    private final boolean steerByView;

    private TaskHandle task = TaskHandle.NONE;
    private Phase phase;
    private int phaseTicks;
    private int ticks;

    /** The angle of the underside. */
    private float spin;

    /** Where the trip goes, once the fleet has found it. */
    private @Nullable Location destination;

    /** Above the sky a trip was refused or called off: it starts again only after the UFO was below. */
    private boolean noTripUpThere;

    /** The height in the last tick of the ascent, and for how many ticks the UFO has not risen. */
    private double lastHeight;

    private int blockedTicks;

    private volatile boolean removed;

    private Ufo(UfoBody body, UfoServices services, UfoFleet fleet, float yaw, boolean steerByView, Phase phase) {
        this.body = body;
        this.services = services;
        this.fleet = fleet;
        this.flight = new UfoFlight(yaw);
        this.steerByView = steerByView;
        this.phase = phase;
    }

    // region Spawning
    /**
     * Spawns a UFO around the player and seats them as pilot. On the player's thread.
     *
     * @param phase {@link Phase#MANUAL} on the ground, {@link Phase#DESCENT} after a trip
     * @return the UFO, or null if it could not be started (the entities are removed again)
     */
    static @Nullable Ufo spawn(Player pilot, Phase phase, UfoServices services, UfoFleet fleet) {
        Location location = pilot.getLocation();
        location.setPitch(0f);
        UfoBody body = new UfoBody(location);
        Plugin plugin = services.plugin();
        boolean bedrockPilot = services.bedrockPlayers().isBedrock(pilot);
        Ufo ufo = new Ufo(body, services, fleet, location.getYaw(), bedrockPilot, phase);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!services.bedrockPlayers().isBedrock(online)) online.hideEntity(plugin, body.bedrockBody);
        }
        TaskHandle task =
                body.mount(pilot) ? services.scheduler().runOnTimer(body.seat, ufo, ufo::remove, 1L, 1L) : null;
        if (task == null) {
            ufo.remove();
            return null;
        }
        ufo.task = task;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!services.bedrockPlayers().isBedrock(online)
                    && services.hasPack().test(online)) {
                ufo.showTo(online, true);
            }
        }
        return ufo;
    }

    /** Shows a Java player the pack models or the boxes. On the region of the UFO. */
    public void showTo(Player viewer, boolean packModel) {
        if (!this.removed) this.body.showTo(viewer, packModel, this.services.plugin());
    }
    // endregion

    // region Who and where
    public Pig getSeat() {
        return this.body.seat;
    }

    public ArmorStand getBedrockBody() {
        return this.body.bedrockBody;
    }

    public List<Pig> getPassengerSeats() {
        return this.body.passengerSeats;
    }

    public boolean isPassengerSeat(Entity entity) {
        return this.body.passengerSeats.contains(entity);
    }

    public @Nullable Pig freeSeat() {
        return this.body.freeSeat();
    }

    @Nullable Player pilot() {
        return this.body.pilot();
    }

    List<Player> passengers() {
        return this.body.passengers();
    }

    /** Pilot and passengers. */
    List<Player> riders() {
        List<Player> riders = new ArrayList<>(passengers());
        Player pilot = pilot();
        if (pilot != null) riders.add(pilot);
        return riders;
    }

    @Nullable Location destination() {
        return this.destination;
    }

    /** Blocks between the UFO and the ground below it. */
    double gap() {
        Location location = this.body.seat.getLocation();
        World world = location.getWorld();
        double open = location.getY() - (world.getHighestBlockYAt(location.getBlockX(), location.getBlockZ()) + 1);
        if (open >= 0) return open;
        // Below a roof, in a cave or under a tree: look for the floor
        double depth = location.getY() - world.getMinHeight();
        if (depth <= 0) return 0;
        RayTraceResult floor = world.rayTraceBlocks(location, DOWN, depth, FluidCollisionMode.ALWAYS, true);
        return floor == null ? depth : location.getY() - floor.getHitPosition().getY();
    }

    /** Whether there is room for the dome, this far further up. */
    private boolean freeAbove(double climb) {
        return this.body.seat.getLocation().add(0, HEIGHT + climb, 0).getBlock().isPassable();
    }

    private int leaveHeight() {
        return this.body.seat.getWorld().getMaxHeight() + UfoTrip.LEAVE_ABOVE_TOP;
    }
    // endregion

    // region Flying
    @Override
    public void accept(TaskHandle handle) {
        if (this.removed || !this.body.seat.isValid()) {
            handle.cancel();
            remove();
            return;
        }
        this.ticks++;
        this.phaseTicks++;
        Player pilot = pilot();
        switch (this.phase) {
            case MANUAL -> manual(pilot);
            case WARMUP -> warmUp(pilot);
            case ASCENT -> {
                if (ascend(pilot)) return;
            }
            case DESCENT -> descend(pilot);
        }
        move();
        turnUnderside();
        effects();
    }

    private void manual(@Nullable Player pilot) {
        Input input = pilot == null ? null : pilot.getCurrentInput();
        if (input == null) {
            this.flight.steer(Controls.NONE);
            return;
        }
        boolean byKeys = !this.steerByView;
        this.flight.steer(new Controls(
                input.isForward(),
                input.isBackward(),
                byKeys && input.isLeft(),
                byKeys && input.isRight(),
                input.isJump(),
                input.isSprint()));
        if (this.steerByView) this.flight.steerTowards(pilot.getYaw());

        boolean aboveSky = this.body.seat.getLocation().getY() >= leaveHeight();
        if (!aboveSky) {
            this.noTripUpThere = false;
        } else if (this.noTripUpThere) {
            this.flight.ceiling();
        } else {
            startTrip(pilot);
        }
        if (this.ticks % STATUS_INTERVAL_TICKS == 0) status(pilot);
    }

    private void warmUp(@Nullable Player pilot) {
        this.flight.autopilot(UfoTrip.WARMUP_CLIMB);
        if (pilot != null && this.phaseTicks % COUNTDOWN_INTERVAL_TICKS == 1) {
            pilot.sendActionBar(
                    this.services.messages().text("ufo.trip.countdown", UfoTrip.secondsLeft(this.phaseTicks)));
        }
        if (this.phaseTicks < UfoTrip.WARMUP_TICKS) return;
        if (this.destination != null) {
            enter(Phase.ASCENT);
            this.lastHeight = this.body.seat.getLocation().getY();
            this.blockedTicks = 0;
            sound(Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.5f, 0.6f);
        } else if (this.phaseTicks > ROUTE_TIMEOUT_TICKS) {
            callOff(pilot, "ufo.trip.no-route");
        }
    }

    /**
     * @return whether the UFO left this world
     */
    private boolean ascend(@Nullable Player pilot) {
        double height = this.body.seat.getLocation().getY();
        if (height >= leaveHeight()) {
            this.fleet.depart(this);
            return true;
        }
        // A roof or a cave ceiling: the UFO would push against it forever
        this.blockedTicks = height - this.lastHeight < UfoTrip.BLOCKED_CLIMB ? this.blockedTicks + 1 : 0;
        this.lastHeight = height;
        if (this.blockedTicks > UfoTrip.BLOCKED_TICKS) {
            callOff(pilot, "ufo.trip.blocked");
            return false;
        }
        this.flight.autopilot(UfoTrip.ascent(this.flight.climb()));
        return false;
    }

    private void descend(@Nullable Player pilot) {
        double gap = gap();
        if (!this.body.seat.isOnGround() && gap > UfoTrip.LANDED_GAP) {
            this.flight.autopilot(UfoTrip.descent(gap));
            return;
        }
        enter(Phase.MANUAL);
        this.flight.stop();
        Location location = this.body.seat.getLocation();
        location.getWorld().spawnParticle(Particle.POOF, location, 40, 1.5, 0.1, 1.5, 0.05);
        sound(Sound.BLOCK_BEACON_DEACTIVATE, 1.2f, 1.2f);
        if (pilot != null) this.services.messages().send(pilot, "ufo.trip.landed");
    }

    private void move() {
        // Only the small seat collides: without this the riders would be pushed into the ceiling
        if (this.flight.climb() > 0 && !freeAbove(this.flight.climb())) this.flight.ceiling();
        float yaw = this.flight.yaw();
        double radians = Math.toRadians(yaw);
        Vector velocity = new Vector(
                -Math.sin(radians) * this.flight.speed(), this.flight.climb(), Math.cos(radians) * this.flight.speed());
        this.body.seat.setVelocity(velocity);
        this.body.seat.setRotation(yaw, 0f);
        this.body.moveSeats(velocity, yaw);
        this.body.pose(yaw, this.flight.tilt());
    }

    private void turnUnderside() {
        float perTick = switch (this.phase) {
            case MANUAL -> this.flight.spin();
            case WARMUP -> UfoTrip.warmupSpin(this.phaseTicks);
            case ASCENT, DESCENT -> UfoTrip.TRIP_SPIN;
        };
        this.spin = Car.wrap(this.spin + perTick);
        if (this.ticks % UfoModel.INTERPOLATION_TICKS == 0) this.body.spin(this.spin);
    }

    private void enter(Phase next) {
        this.phase = next;
        this.phaseTicks = 0;
    }
    // endregion

    // region Trip
    /** The pilot pressed the key for the trip: starts it, or calls it off as long as the UFO is in this world. */
    public void toggleTrip(Player pilot) {
        switch (this.phase) {
            case MANUAL -> startTrip(pilot);
            case WARMUP, ASCENT -> callOff(pilot, "ufo.trip.aborted");
            case DESCENT -> {}
        }
    }

    /** Back to flying by hand; the UFO hovers where it is. */
    private void callOff(@Nullable Player pilot, String messageKey) {
        enter(Phase.MANUAL);
        this.flight.stop();
        this.noTripUpThere = true;
        if (pilot != null) this.services.messages().send(pilot, messageKey);
    }

    private void startTrip(Player pilot) {
        enter(Phase.WARMUP);
        this.destination = null;
        sound(Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.4f);
        this.fleet.route(this, pilot);
    }

    /** The fleet found the way. On the region of the UFO. */
    void cleared(Location destination, String messageKey) {
        if (this.phase != Phase.WARMUP) return;
        this.destination = destination;
        Player pilot = pilot();
        if (pilot != null) this.services.messages().send(pilot, messageKey);
    }

    /** There is no way from here. On the region of the UFO. */
    void refused(String messageKey) {
        if (this.phase == Phase.WARMUP) callOff(pilot(), messageKey);
    }
    // endregion

    // region Effects
    private void effects() {
        Location below = this.body.seat.getLocation().add(0, 0.2, 0);
        World world = below.getWorld();
        switch (this.phase) {
            case MANUAL -> {
                if (this.ticks % HUM_INTERVAL_TICKS == 0) sound(Sound.BLOCK_BEACON_AMBIENT, 0.6f, 1.6f);
            }
            case WARMUP -> {
                // A beam of light that grows towards the ground
                int length = Math.max(1, BEAM_LENGTH * this.phaseTicks / UfoTrip.WARMUP_TICKS);
                for (int step = 0; step < length; step++) {
                    world.spawnParticle(Particle.END_ROD, below.clone().subtract(0, step, 0), 2, 0.5, 0.2, 0.5, 0);
                }
            }
            case ASCENT -> {
                world.spawnParticle(Particle.FIREWORK, below, 12, 0.8, 0.3, 0.8, 0.05);
                world.spawnParticle(Particle.END_ROD, below, 4, 0.6, 0.6, 0.6, 0.02);
            }
            case DESCENT -> world.spawnParticle(Particle.END_ROD, below, 3, 0.9, 0.1, 0.9, 0.01);
        }
    }

    private void sound(Sound sound, float volume, float pitch) {
        Location location = this.body.seat.getLocation();
        location.getWorld().playSound(location, sound, volume, pitch);
    }

    private void status(Player pilot) {
        long kmh = Math.round(Math.abs(this.flight.speed()) * Car.BLOCKS_PER_TICK_TO_KMH);
        long height = Math.max(0, Math.round(gap()));
        pilot.sendActionBar(this.services.messages().text("ufo.status", kmh, height));
    }
    // endregion

    // region Removal
    public boolean isRemoved() {
        return this.removed;
    }

    /**
     * Removes the UFO; pilot and passengers are ejected. The fleet forgets it first, so getting out by this is not
     * taken for the pilot leaving. On the region of the UFO; safe to call more than once.
     */
    public void remove() {
        if (this.removed) return;
        this.removed = true;
        this.task.cancel();
        this.fleet.forget(this);
        this.body.remove();
    }
    // endregion
}
