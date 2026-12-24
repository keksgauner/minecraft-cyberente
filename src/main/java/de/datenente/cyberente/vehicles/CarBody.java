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

import de.datenente.cyberente.utils.CustomItem;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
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
 * The entities of a {@link Car}: the seat (does the physics), the displays, the stand-in for Bedrock players and the
 * passenger seats. Only touched on the car's region.
 */
final class CarBody {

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

    /** Drives up single blocks without jumping, like a horse. */
    static final double STEP_HEIGHT = 1.0;

    /** A passenger seat further than this from its place is teleported there (blocks). */
    static final double MAX_SEAT_GAP = 3.0;

    final Pig seat;
    final CarModel model;
    final List<BlockDisplay> parts;

    /** The displays of the body, repainted by {@link #setColor}. */
    final List<BlockDisplay> bodyParts;

    /** Seats for passengers (right click to get in), moved along with the car every tick. */
    final List<Pig> passengerSeats;

    /** The whole car as one item model for Java players with the resource pack, hidden from everyone else. */
    final ItemDisplay packBody;

    /** Stand-in body for Bedrock players (wears the car model), hidden from Java players. */
    final ArmorStand bedrockBody;

    /** The entity yaw of the displays (kept); they turn through their transformation, see {@link CarModel#turn}. */
    final float spawnYaw;

    /** The yaw the displays show right now. */
    float shownYaw;

    // region Spawning
    /** Spawns all entities; they are put together by {@link #mount}. */
    static CarBody spawn(Location location, CarOptions options) {
        return new CarBody(location.getWorld(), location, options);
    }

    private CarBody(World world, Location location, CarOptions options) {
        this.model = options.model();
        this.spawnYaw = location.getYaw();
        this.shownYaw = this.spawnYaw;
        this.seat = spawnSeat(world, location);
        this.bodyParts = new ArrayList<>();
        this.parts = this.model.spawn(world, location, options.bodyMaterial(), PASSENGER_HEIGHT, this.bodyParts);
        this.passengerSeats = spawnPassengerSeats(world, location, this.model);
        this.packBody = spawnPackBody(world, location, this.model, options.color());
        this.bedrockBody = spawnBedrockBody(world, location, carItem(this.model, options.color()));
    }

    /** Displays first: the first passenger is never a player, so the client never takes control. */
    void mount(Player driver) {
        this.parts.forEach(this.seat::addPassenger);
        this.seat.addPassenger(this.packBody);
        this.seat.addPassenger(this.bedrockBody);
        this.seat.addPassenger(driver);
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

    /** The car item of the resource pack (item display and Bedrock stand-in), see {@link CarModel#itemModel}. */
    static ItemStack carItem(CarModel model, String color) {
        return CustomItem.of(Material.PAPER).itemModel(model.itemModel(color)).asItemStack();
    }
    // endregion

    // region Moving
    /** A place relative to the car (x to the left, z to the front) as world offset at this yaw. */
    static Vector offset(float yaw, float x, float z) {
        double radians = Math.toRadians(yaw);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        return new Vector(x * cos - z * sin, 0, x * sin + z * cos);
    }

    /**
     * Moves every passenger seat to its place next to where the driver's seat will be after this tick: the velocity
     * is the way there (the seat moves by it in its own tick, like the driver's seat). No teleport each tick: Folia
     * allows only asynchronous ones. A seat stuck far away (wall, chunk edge) is teleported with its passenger.
     */
    void moveSeats(Vector velocity, float yaw) {
        Location base = this.seat.getLocation();
        for (int index = 0; index < this.passengerSeats.size(); index++) {
            Pig passengerSeat = this.passengerSeats.get(index);
            if (!passengerSeat.isValid()) continue;
            Vector2f offset = this.model.passengerOffset(index);
            Location target = base.clone().add(offset(yaw, offset.x, offset.y));
            target.setYaw(yaw);
            Vector way = target.toVector().subtract(passengerSeat.getLocation().toVector());
            if (way.lengthSquared() > MAX_SEAT_GAP * MAX_SEAT_GAP) {
                // Teleports keep the passengers (Paper)
                passengerSeat.teleportAsync(target);
                continue;
            }
            passengerSeat.setVelocity(way.add(velocity));
            passengerSeat.setRotation(yaw, 0f);
        }
    }

    /** Turns the displays to the yaw of the car. */
    void turn(float yaw) {
        if (yaw != this.shownYaw) {
            this.shownYaw = yaw;
            float turn = Car.wrap(yaw - this.spawnYaw);
            this.model.turn(this.parts, PASSENGER_HEIGHT, turn);
            if (this.packBody.isValid()) {
                this.packBody.setInterpolationDelay(0);
                this.packBody.setTransformation(
                        CarModel.packTransformation(PASSENGER_HEIGHT, this.model.driver(), turn));
            }
        }
        this.bedrockBody.setRotation(yaw, 0f);
    }

    /** A free passenger seat, or null if the car is full (or has none). */
    @Nullable Pig freeSeat() {
        for (Pig passengerSeat : this.passengerSeats) {
            if (passengerSeat.isValid() && passengerSeat.getPassengers().isEmpty()) return passengerSeat;
        }
        return null;
    }
    // endregion

    // region Look
    /** The pack model (one item display) or the block displays. */
    void showTo(Player viewer, boolean packModel, Plugin plugin) {
        if (packModel) {
            viewer.showEntity(plugin, this.packBody);
            this.parts.forEach(part -> viewer.hideEntity(plugin, part));
        } else {
            viewer.hideEntity(plugin, this.packBody);
            this.parts.forEach(part -> viewer.showEntity(plugin, part));
        }
    }

    /** Repaints the block displays, the pack model and the Bedrock item. */
    void setColor(String color, Material bodyMaterial) {
        for (BlockDisplay part : this.bodyParts) {
            if (part.isValid()) part.setBlock(bodyMaterial.createBlockData());
        }
        ItemStack item = carItem(this.model, color);
        if (this.packBody.isValid()) this.packBody.setItemStack(item);
        this.bedrockBody.getEquipment().setItem(EquipmentSlot.HEAD, item);
    }
    // endregion

    /** Removes all entities; driver and passengers are ejected. */
    void remove() {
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
    }
}
