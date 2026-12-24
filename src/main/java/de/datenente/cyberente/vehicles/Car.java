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
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.CustomItem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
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
    /** Drives up single blocks without jumping, like a horse. */
    static final double STEP_HEIGHT = 1.0;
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

    /** Height of the passenger seat of a baby pig: vanilla pig 0.86875 × baby scale 0.5. */
    static final double BABY_PIG_PASSENGER_HEIGHT = 0.86875 * 0.5;
    /**
     * The driver sits this much higher than on a plain baby pig. Done by scaling the seat pig, the
     * passenger seat grows with it; the model is moved down by the same amount.
     */
    static final double SEAT_RAISE = 0.2;

    static final double SEAT_SCALE = 1.0 + SEAT_RAISE / BABY_PIG_PASSENGER_HEIGHT;
    /**
     * Passenger height of the scaled seat: the displays ride there, the model is moved down by it
     * so its wheels touch the ground. Computed, not measured: right after mounting, the server
     * still reports the spawn position of the displays, a measurement gave 0 and lifted the
     * model by the whole seat height (the car floated, the driver sat too low in it).
     */
    static final double PASSENGER_HEIGHT = BABY_PIG_PASSENGER_HEIGHT * SEAT_SCALE;

    static final int SPEEDOMETER_INTERVAL_TICKS = 4;

    /** A passenger seat further than this from its place is teleported there (blocks). */
    static final double MAX_SEAT_GAP = 3.0;

    final Pig seat;
    final Messages messages;
    final List<BlockDisplay> parts;

    /** The displays of the body, repainted by {@link #setColor}. */
    final List<BlockDisplay> bodyParts;

    final CarModel model;

    /** Seats for passengers (right click to get in), moved along with the car every tick. */
    final List<Pig> passengerSeats;

    /** The whole car as one item model for Java players with the resource pack, hidden from everyone else. */
    final ItemDisplay packBody;

    /** Stand-in body for Bedrock players (wears the car model), hidden from Java players. */
    final ArmorStand bedrockBody;

    final Consumer<Car> onRemove;

    final CarSettings settings;

    /** Top speed forward on land in blocks per tick: of the model, in the world the car was spawned in. */
    final double topSpeed;

    /** The driver plays Bedrock and steers with the view, see the class comment. */
    final boolean steerByView;

    TaskHandle task = TaskHandle.NONE;

    /** The entity yaw of the displays (kept); they turn through their transformation, see {@link CarModel#turn}. */
    final float spawnYaw;

    /** The yaw the displays show right now. */
    float shownYaw;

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
            Pig seat,
            CarModel model,
            List<Pig> passengerSeats,
            List<BlockDisplay> parts,
            List<BlockDisplay> bodyParts,
            ItemDisplay packBody,
            ArmorStand bedrockBody,
            float yaw,
            boolean steerByView,
            Messages messages,
            CarSettings settings,
            boolean spaceWorld,
            HornKind hornKind,
            HornSpeaker hornSpeaker,
            Consumer<Car> onRemove) {
        this.seat = seat;
        this.model = model;
        this.passengerSeats = passengerSeats;
        this.bodyParts = bodyParts;
        this.hornSpeaker = hornSpeaker;
        this.hornKind = hornKind;
        this.settings = settings;
        this.topSpeed = settings.maxSpeed(model.id(), spaceWorld);
        this.steerByView = steerByView;
        this.messages = messages;
        this.parts = parts;
        this.packBody = packBody;
        this.bedrockBody = bedrockBody;
        this.yaw = yaw;
        this.spawnYaw = yaw;
        this.shownYaw = yaw;
        this.onRemove = onRemove;
    }

    // region Spawning
    /**
     * Spawns a car at the player's position, facing the player's direction, and seats the player.
     *
     * @param spaceWorld the player is in a space world (moon, mars): some models are faster there
     * @param onRemove called once when the car is removed (for the registry)
     * @return the car, or null if it could not be started (the entities are removed again)
     */
    public static @Nullable Car spawn(
            Player player,
            CarModel model,
            String color,
            Material bodyMaterial,
            Plugin plugin,
            TaskScheduler scheduler,
            BedrockPlayers bedrockPlayers,
            Predicate<Player> hasPack,
            Messages messages,
            CarSettings settings,
            boolean spaceWorld,
            HornKind hornKind,
            HornSpeaker hornSpeaker,
            Consumer<Car> onRemove) {
        Location location = player.getLocation();
        float yaw = location.getYaw();
        location.setPitch(0f);
        World world = location.getWorld();

        Pig seat = spawnSeat(world, location);

        List<BlockDisplay> bodyParts = new ArrayList<>();
        List<BlockDisplay> parts = model.spawn(world, location, bodyMaterial, PASSENGER_HEIGHT, bodyParts);
        List<Pig> passengerSeats = spawnPassengerSeats(world, location, model);
        ItemDisplay packBody = spawnPackBody(world, location, model, color);
        ArmorStand bedrockBody = spawnBedrockBody(world, location, carItem(model, color));
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!bedrockPlayers.isBedrock(online)) online.hideEntity(plugin, bedrockBody);
        }

        // Displays first: the first passenger is never a player, so the client never takes control
        parts.forEach(seat::addPassenger);
        seat.addPassenger(packBody);
        seat.addPassenger(bedrockBody);
        seat.addPassenger(player);

        boolean steerByView = bedrockPlayers.isBedrock(player);
        Car car = new Car(
                seat,
                model,
                passengerSeats,
                parts,
                bodyParts,
                packBody,
                bedrockBody,
                yaw,
                steerByView,
                messages,
                settings,
                spaceWorld,
                hornKind,
                hornSpeaker,
                onRemove);

        TaskHandle task = scheduler.runOnTimer(seat, car, car::remove, 1L, 1L);
        if (task == null) {
            car.remove();
            return null;
        }
        car.task = task;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!bedrockPlayers.isBedrock(online) && hasPack.test(online)) car.showTo(online, true, plugin);
        }

        world.playSound(location, Sound.BLOCK_IRON_DOOR_CLOSE, 1f, 1.2f);
        messages.send(player, "vehicle.controls");
        return car;
    }

    static List<Pig> spawnPassengerSeats(World world, Location location, CarModel model) {
        List<Pig> seats = new ArrayList<>();
        for (int index = 0; index < model.passengers().size(); index++) {
            Vector2f offset = model.passengerOffset(index);
            seats.add(spawnSeat(world, location.clone().add(offset(location.getYaw(), offset.x, offset.y))));
        }
        return seats;
    }

    /** The model of the resource pack; shown only to Java players who have the pack ({@link #showTo}). */
    static ItemDisplay spawnPackBody(World world, Location location, CarModel model, String color) {
        return world.spawn(location, ItemDisplay.class, display -> {
            display.setItemStack(carItem(model, color));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTransformation(CarModel.packTransformation(PASSENGER_HEIGHT, model.driver(), 0f));
            display.setInterpolationDuration(CarModel.TURN_INTERPOLATION_TICKS);
            display.setPersistent(false);
            display.setRotation(location.getYaw(), 0f);
            display.setVisibleByDefault(false);
        });
    }

    /** The body for Bedrock players: an invisible armor stand that wears the car model. */
    static ArmorStand spawnBedrockBody(World world, Location location, ItemStack bedrockModel) {
        return world.spawn(location, ArmorStand.class, stand -> {
            // Bedrock still draws the equipment of invisible armor stands
            stand.setInvisible(true);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.setGravity(false);
            stand.setPersistent(false);
            stand.setBasePlate(false);
            // No hitbox: Bedrock players (driver included) would otherwise click the stand instead of
            // the blocks in front of the car. Geyser seats a marker 0.3375 blocks above the ground,
            // the resource pack moves the model down by that much (BEDROCK_Y_OFFSET)
            stand.setMarker(true);
            stand.setRotation(location.getYaw(), 0f);
            stand.getEquipment().setItem(EquipmentSlot.HEAD, bedrockModel);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (stand.canUseEquipmentSlot(slot)) {
                    stand.addEquipmentLock(slot, ArmorStand.LockType.ADDING_OR_CHANGING);
                    stand.addEquipmentLock(slot, ArmorStand.LockType.REMOVING_OR_CHANGING);
                }
            }
        });
    }

    /**
     * An invisible baby pig as seat: the driver's seat carries the car, the passenger seats follow it. Not
     * setAI(false): mobs without AI are not moved at all (no travel, velocity and gravity are ignored), the car would
     * stand still. Unaware mobs keep their physics, they only run no goals of their own.
     */
    static Pig spawnSeat(World world, Location location) {
        return world.spawn(location, Pig.class, pig -> {
            pig.setBaby();
            pig.setAgeLock(true);
            pig.setAware(false);
            pig.setSilent(true);
            pig.setInvulnerable(true);
            pig.setInvisible(true);
            pig.setCollidable(false);
            pig.setPersistent(false);
            AttributeInstance stepHeight = pig.getAttribute(Attribute.STEP_HEIGHT);
            if (stepHeight != null) stepHeight.setBaseValue(STEP_HEIGHT);
            AttributeInstance scale = pig.getAttribute(Attribute.SCALE);
            if (scale != null) scale.setBaseValue(SEAT_SCALE);
        });
    }

    /** A place relative to the car (x to the left, z to the front) as world offset at this yaw. */
    static Vector offset(float yaw, float x, float z) {
        double radians = Math.toRadians(yaw);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vector(x * cos - z * sin, 0, x * sin + z * cos);
    }

    public Pig getSeat() {
        return this.seat;
    }

    /** The car item of the resource pack (item display and Bedrock stand-in), see {@link CarModel#itemModel}. */
    static ItemStack carItem(CarModel model, String color) {
        return CustomItem.of(Material.PAPER).itemModel(model.itemModel(color)).asItemStack();
    }

    public ArmorStand getBedrockBody() {
        return this.bedrockBody;
    }

    /**
     * Shows a Java player the pack model (one item display) or the block displays. On the car's region: hiding
     * touches the tracker of the hidden entity.
     */
    public void showTo(Player viewer, boolean packModel, Plugin plugin) {
        if (this.removed) return;
        if (packModel) {
            viewer.showEntity(plugin, this.packBody);
            this.parts.forEach(part -> viewer.hideEntity(plugin, part));
        } else {
            viewer.hideEntity(plugin, this.packBody);
            this.parts.forEach(part -> viewer.showEntity(plugin, part));
        }
    }
    // endregion

    // region Driving
    @Override
    public void accept(TaskHandle handle) {
        if (this.removed || !this.seat.isValid()) {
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
        if (forward && this.seat.isOnGround() && this.ticks % 2 == 0) exhaust();
        if (driver != null && this.ticks % SPEEDOMETER_INTERVAL_TICKS == 0) speedometer(driver);
    }

    /** The first player riding the seat. */
    @Nullable Player driver() {
        for (Entity passenger : this.seat.getPassengers()) {
            if (passenger instanceof Player player) return player;
        }
        return null;
    }

    void accelerate(boolean forward, boolean backward) {
        boolean onGround = this.seat.isOnGround();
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

        double max = this.seat.isInWater() ? Math.min(this.settings.maxWaterSpeed(), this.topSpeed) : this.topSpeed;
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
                -Math.sin(radians) * this.speed, this.seat.getVelocity().getY(), Math.cos(radians) * this.speed);
        this.seat.setVelocity(velocity);
        this.seat.setRotation(this.yaw, 0f);
        moveSeats(velocity);
        if (this.yaw != this.shownYaw) {
            this.shownYaw = this.yaw;
            float turn = wrap(this.yaw - this.spawnYaw);
            this.model.turn(this.parts, PASSENGER_HEIGHT, turn);
            if (this.packBody.isValid()) {
                this.packBody.setInterpolationDelay(0);
                this.packBody.setTransformation(
                        CarModel.packTransformation(PASSENGER_HEIGHT, this.model.driver(), turn));
            }
        }
        this.bedrockBody.setRotation(this.yaw, 0f);
    }

    /**
     * Moves every passenger seat to its place next to where the driver's seat will be after this tick: the velocity
     * is the way there (the seat moves by it in its own tick, like the driver's seat). No teleport each tick: Folia
     * allows only asynchronous ones. A seat stuck far away (wall, chunk edge) is teleported with its passenger.
     */
    void moveSeats(Vector velocity) {
        Location base = this.seat.getLocation();
        for (int index = 0; index < this.passengerSeats.size(); index++) {
            Pig passengerSeat = this.passengerSeats.get(index);
            if (!passengerSeat.isValid()) continue;
            Vector2f offset = this.model.passengerOffset(index);
            Location target = base.clone().add(offset(this.yaw, offset.x, offset.y));
            target.setYaw(this.yaw);
            Vector way = target.toVector().subtract(passengerSeat.getLocation().toVector());
            if (way.lengthSquared() > MAX_SEAT_GAP * MAX_SEAT_GAP) {
                // Teleports keep the passengers (Paper)
                passengerSeat.teleportAsync(target);
                continue;
            }
            passengerSeat.setVelocity(way.add(velocity));
            passengerSeat.setRotation(this.yaw, 0f);
        }
    }

    /** A free passenger seat, or null if the car is full (or has none). */
    public @Nullable Pig freeSeat() {
        for (Pig passengerSeat : this.passengerSeats) {
            if (passengerSeat.isValid() && passengerSeat.getPassengers().isEmpty()) return passengerSeat;
        }
        return null;
    }

    public boolean isPassengerSeat(Entity entity) {
        return this.passengerSeats.contains(entity);
    }

    public List<Pig> getPassengerSeats() {
        return this.passengerSeats;
    }

    /** Compares the distance driven since the last tick with the speed: a wall stops the car. */
    void detectCrash() {
        Location now = this.seat.getLocation();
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
        this.hornSpeaker.play(this.seat, tune, notes, first);
    }

    /** Repaints the body (block displays, pack model and the Bedrock item). On the car's region. */
    public void setColor(String color, Material bodyMaterial) {
        for (BlockDisplay part : this.bodyParts) {
            if (part.isValid()) part.setBlock(bodyMaterial.createBlockData());
        }
        ItemStack item = carItem(this.model, color);
        if (this.packBody.isValid()) this.packBody.setItemStack(item);
        this.bedrockBody.getEquipment().setItem(EquipmentSlot.HEAD, item);
    }

    /** Switches the horn of this car (the next press of the space bar uses it). */
    public void setHorn(HornKind kind) {
        this.hornKind = kind;
    }

    void exhaust() {
        Vector2f exhaust = this.model.exhaust();
        Location rear = this.seat
                .getLocation()
                .add(offset(this.yaw, exhaust.x, exhaust.y))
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
        for (BlockDisplay part : this.parts) {
            if (part.isValid()) part.remove();
        }
        if (this.packBody.isValid()) this.packBody.remove();
        if (this.bedrockBody.isValid()) this.bedrockBody.remove();
        for (Pig passengerSeat : this.passengerSeats) {
            if (!passengerSeat.isValid()) continue;
            passengerSeat.eject();
            passengerSeat.remove();
        }
        if (this.seat.isValid()) {
            this.seat.eject();
            this.seat.remove();
        }
        this.onRemove.accept(this);
    }
    // endregion
}
