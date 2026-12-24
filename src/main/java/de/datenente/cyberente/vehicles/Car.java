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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskHandle;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/**
 * A drivable car.
 *
 * <p>The car is an invisible, AI-less baby pig (the seat, it does the physics: gravity, block
 * collision and driving up single blocks via the step height) with the {@link CarModel} block
 * displays and the driver as passengers. Passengers are positioned by the client relative to the
 * seat, so the model never lags behind the driver.
 *
 * <p>The pig is not saddled, so the client never takes control of it: the server reads the
 * driver's keys ({@link Player#getCurrentInput()}) every tick and sets speed, direction and
 * rotation. Controls: W accelerate, S brake / reverse, A/D steer, space horn, shift get out.
 *
 * <p>Bedrock drivers steer with their view instead of A/D: with touch or a controller, Geyser sets
 * left/right as soon as the stick is off center at all (no dead zone), the car would always turn.
 * The car turns towards the direction the driver looks, as fast as A/D would turn it.
 *
 * <p>Java players with the resource pack see one item display with the whole car ({@code cyberente:car_<color>})
 * instead of the block displays: it is hidden by default, {@link #showTo} swaps the two for a player.
 *
 * <p>Bedrock players (Geyser) cannot see block displays. For them an invisible armor stand rides
 * along, wearing the item {@code cyberente:car_<color>} (base item paper) on its head. Geyser maps it
 * to a Bedrock item with an attachable from the resource pack, which draws the 3D car. The armor
 * stand is hidden from all Java players.
 *
 * <p>Runs on the seat's entity scheduler (Folia: the region owning the car; driver and displays
 * are passengers, so they are in the same region).
 */
public final class Car implements Consumer<TaskHandle> {

    // Physics, per tick (20 ticks = 1 second)
    // Top speeds come from config.json (CarSettings), default 0.6 = 12 blocks/s ≈ 43 km/h
    static final double ACCELERATION = 0.015;
    static final double REVERSE_ACCELERATION = 0.01;
    static final double BRAKE = 0.04;
    static final double ROLL_FRICTION = 0.008;
    /** Turning degrees per tick at full steering. */
    static final float MAX_TURN = 5f;
    /** Below this speed the steering is weaker (a standing car cannot turn). */
    static final double FULL_STEERING_SPEED = 0.15;
    /** Bedrock drivers: the car keeps its course while the view is less than this many degrees off. */
    static final float VIEW_DEAD_ZONE = 3f;
    /** Faster than this and (almost) stopped by a wall: crash. */
    static final double CRASH_SPEED = 0.3;
    /** Moved less than this part of the expected distance in one tick: hit a wall. */
    static final double CRASH_DISTANCE_RATIO = 0.25;
    /** Below this the car counts as standing (gear N). */
    static final double STANDSTILL_SPEED = 0.001;
    /** Exhaust pipe at the rear of the model ({@link CarModel#rear()}), this high. */
    static final double EXHAUST_HEIGHT = 0.35;
    /** Blocks per tick → km/h: 20 ticks per second, 1 block = 1 m, 3.6 km/h per m/s. */
    static final double BLOCKS_PER_TICK_TO_KMH = 20 * 3.6;

    static final int SPEEDOMETER_INTERVAL_TICKS = 4;

    final CarBody body;
    final Messages messages;
    final Consumer<Car> onRemove;
    final CarSettings settings;

    /** Top speed forward on land in blocks per tick: of the model, in the world the car was spawned in. */
    final double topSpeed;

    /** The driver plays Bedrock and steers with the view, see the class comment. */
    final boolean steerByView;

    TaskHandle task = TaskHandle.NONE;

    double speed;
    float yaw;
    int ticks;
    /** The horn sequence; busy while it plays and a short gap after it. */
    final HornPlayer horn = new HornPlayer();

    /** Plays the horn: pack sound or note blocks, per listener. */
    final HornSpeaker hornSpeaker;
    /** The driver's horn; switched with /vehicle horn (on the driver's thread, the car's region). */
    volatile HornKind hornKind;

    @Nullable Location lastLocation;

    double lastSpeed;
    volatile boolean removed;

    Car(
            CarBody body,
            CarOptions options,
            CarServices services,
            float yaw,
            boolean steerByView,
            Consumer<Car> onRemove) {
        this.body = body;
        this.messages = services.messages();
        this.settings = services.settings();
        this.hornSpeaker = services.hornSpeaker();
        this.hornKind = options.horn();
        this.topSpeed = this.settings.maxSpeed(options.model().id(), options.spaceWorld());
        this.steerByView = steerByView;
        this.yaw = yaw;
        this.onRemove = onRemove;
    }

    // region Spawning
    /**
     * Spawns a car at the player's position, facing the player's direction, and seats the player.
     *
     * @param onRemove called once when the car is removed (for the registry)
     * @return the car, or null if it could not be started (the entities are removed again)
     */
    public static @Nullable Car spawn(Player player, CarOptions options, CarServices services, Consumer<Car> onRemove) {
        BedrockPlayers bedrockPlayers = services.bedrockPlayers();
        Location location = player.getLocation();
        location.setPitch(0f);
        CarBody body = CarBody.spawn(location, options);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!bedrockPlayers.isBedrock(online)) online.hideEntity(services.plugin(), body.bedrockBody);
        }
        body.mount(player);

        Car car = new Car(body, options, services, location.getYaw(), bedrockPlayers.isBedrock(player), onRemove);
        TaskHandle task = services.scheduler().runOnTimer(body.seat, car, car::remove, 1L, 1L);
        if (task == null) {
            car.remove();
            return null;
        }
        car.task = task;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!bedrockPlayers.isBedrock(online) && services.hasPack().test(online)) {
                car.showTo(online, true, services.plugin());
            }
        }

        location.getWorld().playSound(location, Sound.BLOCK_IRON_DOOR_CLOSE, 1f, 1.2f);
        services.messages().send(player, "vehicle.controls");
        return car;
    }

    public Pig getSeat() {
        return this.body.seat;
    }

    public ArmorStand getBedrockBody() {
        return this.body.bedrockBody;
    }

    /**
     * Shows a Java player the pack model (one item display) or the block displays. On the car's region: hiding
     * touches the tracker of the hidden entity.
     */
    public void showTo(Player viewer, boolean packModel, Plugin plugin) {
        if (this.removed) return;
        this.body.showTo(viewer, packModel, plugin);
    }
    // endregion

    // region Driving
    @Override
    public void accept(TaskHandle handle) {
        if (this.removed || !this.body.seat.isValid()) {
            handle.cancel();
            this.remove();
            return;
        }
        this.ticks++;

        Player driver = driver();
        Input input = driver == null ? null : driver.getCurrentInput();
        boolean forward = input != null && input.isForward();
        boolean backward = input != null && input.isBackward();
        boolean left = input != null && input.isLeft();
        boolean right = input != null && input.isRight();
        boolean honking = input != null && input.isJump();

        detectCrash();
        accelerate(forward, backward);
        if (this.steerByView && driver != null) {
            this.yaw = steerTowards(this.yaw, driver.getYaw(), this.speed);
        } else {
            steer(left, right);
        }
        move();

        if (honking) honk();
        playHorn();
        if (forward && this.body.seat.isOnGround() && this.ticks % 2 == 0) exhaust();
        if (driver != null && this.ticks % SPEEDOMETER_INTERVAL_TICKS == 0) speedometer(driver);
    }

    /** A free passenger seat, or null if the car is full (or has none). */
    public @Nullable Pig freeSeat() {
        return this.body.freeSeat();
    }

    public boolean isPassengerSeat(Entity entity) {
        return this.body.passengerSeats.contains(entity);
    }

    /** The first player riding the seat. */
    @Nullable Player driver() {
        for (Entity passenger : this.body.seat.getPassengers()) {
            if (passenger instanceof Player player) return player;
        }
        return null;
    }

    void accelerate(boolean forward, boolean backward) {
        boolean onGround = this.body.seat.isOnGround();
        // Every model reaches its top speed in the same time: faster models pull away faster
        double acceleration = ACCELERATION * this.topSpeed / CarSettings.DEFAULT.maxSpeed();

        if (forward && !backward) {
            if (this.speed < 0) this.speed = Math.min(0, this.speed + BRAKE);
            else if (onGround) this.speed += acceleration;
        } else if (backward && !forward) {
            if (this.speed > 0) this.speed = Math.max(0, this.speed - BRAKE);
            else if (onGround) this.speed -= REVERSE_ACCELERATION;
        } else if (this.speed > 0) {
            this.speed = Math.max(0, this.speed - ROLL_FRICTION);
        } else if (this.speed < 0) {
            this.speed = Math.min(0, this.speed + ROLL_FRICTION);
        }

        double max =
                this.body.seat.isInWater() ? Math.min(this.settings.maxWaterSpeed(), this.topSpeed) : this.topSpeed;
        this.speed = Math.clamp(this.speed, -Math.min(max, this.settings.maxReverseSpeed()), max);
    }

    /** Like a real car: a standing car cannot turn, reversing turns the other way round. */
    void steer(boolean left, boolean right) {
        int direction = (right ? 1 : 0) - (left ? 1 : 0);
        if (direction == 0) return;
        double factor = Math.clamp(this.speed / FULL_STEERING_SPEED, -1.0, 1.0);
        this.yaw = wrap(this.yaw + direction * MAX_TURN * (float) factor);
    }

    /**
     * Turns the car towards the driver's view by at most the A/D turn of this speed, also when
     * reversing. A standing car does not turn; inside the dead zone the car keeps its course.
     */
    static float steerTowards(float yaw, float view, double speed) {
        float difference = wrap(view - yaw);
        if (Math.abs(difference) < VIEW_DEAD_ZONE) return yaw;
        float maxTurn = MAX_TURN * (float) Math.min(1.0, Math.abs(speed) / FULL_STEERING_SPEED);
        return wrap(yaw + Math.clamp(difference, -maxTurn, maxTurn));
    }

    void move() {
        double radians = Math.toRadians(this.yaw);
        Vector velocity = new Vector(
                -Math.sin(radians) * this.speed, this.body.seat.getVelocity().getY(), Math.cos(radians) * this.speed);
        this.body.seat.setVelocity(velocity);
        this.body.seat.setRotation(this.yaw, 0f);
        this.body.moveSeats(velocity, this.yaw);
        this.body.turn(this.yaw);
    }

    public List<Pig> getPassengerSeats() {
        return this.body.passengerSeats;
    }

    /** Compares the distance driven since the last tick with the speed: a wall stops the car. */
    void detectCrash() {
        Location now = this.body.seat.getLocation();
        Location last = this.lastLocation;
        if (last != null && Math.abs(this.lastSpeed) > CRASH_SPEED) {
            double dx = now.getX() - last.getX();
            double dz = now.getZ() - last.getZ();
            double moved = Math.sqrt(dx * dx + dz * dz);
            if (moved < Math.abs(this.lastSpeed) * CRASH_DISTANCE_RATIO) {
                this.speed = 0;
                World world = now.getWorld();
                world.playSound(now, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 0.8f, 0.8f);
                world.spawnParticle(Particle.POOF, now.clone().add(0, 0.6, 0), 8, 0.4, 0.3, 0.4, 0.02);
            }
        }
        this.lastLocation = now;
        this.lastSpeed = this.speed;
    }
    // endregion

    // region Effects
    /** Starts the horn sequence; while it plays (and a short gap after it) the space bar does nothing. */
    void honk() {
        this.horn.press(this.settings.horn(this.hornKind));
    }

    /** Plays the notes of the current tick of the horn sequence; runs every tick of the car. */
    void playHorn() {
        HornTune tune = this.horn.playing;
        boolean first = this.horn.tick == 0;
        List<HornTune.Note> notes = this.horn.next();
        if (tune == null || notes.isEmpty()) return;
        this.hornSpeaker.play(this.body.seat, tune, notes, first);
    }

    /** Repaints the body (block displays, pack model and the Bedrock item). On the car's region. */
    public void setColor(String color, Material bodyMaterial) {
        this.body.setColor(color, bodyMaterial);
    }

    /** Switches the horn of this car (the next press of the space bar uses it). */
    public void setHorn(HornKind kind) {
        this.hornKind = kind;
    }

    void exhaust() {
        Vector2f exhaust = this.body.model.exhaust();
        Location rear = this.body
                .seat
                .getLocation()
                .add(CarBody.offset(this.yaw, exhaust.x, exhaust.y))
                .add(0, EXHAUST_HEIGHT, 0);
        rear.getWorld().spawnParticle(Particle.SMOKE, rear, 1, 0.05, 0.05, 0.05, 0.01);
    }

    void speedometer(Player driver) {
        long kmh = Math.round(Math.abs(this.speed) * BLOCKS_PER_TICK_TO_KMH);
        String gear = this.speed < -STANDSTILL_SPEED ? "R" : this.speed > STANDSTILL_SPEED ? "D" : "N";
        driver.sendActionBar(this.messages.text("vehicle.speedometer", gear, kmh));
    }

    static float wrap(float yaw) {
        float wrapped = yaw % 360f;
        if (wrapped >= 180f) wrapped -= 360f;
        if (wrapped < -180f) wrapped += 360f;
        return wrapped;
    }
    // endregion

    // region Removal
    /**
     * Removes the car: stops the task, removes the displays and the seat. The driver is ejected.
     * Must run on the car's region (Folia) or the main thread (Paper). Safe to call more than once.
     */
    public void remove() {
        if (this.removed) return;
        this.removed = true;
        this.task.cancel();
        this.body.remove();
        this.onRemove.accept(this);
    }
    // endregion
}
