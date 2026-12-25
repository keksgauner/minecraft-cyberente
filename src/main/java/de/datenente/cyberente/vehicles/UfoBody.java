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
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The entities of a {@link Ufo}, built like a {@link CarBody}: a seat without gravity carries the pilot and the
 * displays, the passenger seats follow it. Hull and underside are separate displays, so the underside can turn. Only
 * touched on the region of the UFO.
 */
final class UfoBody {

    /** The displays ride this high above the feet of the seat; the model is moved down by it. */
    static final double RIDE_HEIGHT = CarBody.PASSENGER_HEIGHT;

    final Pig seat;
    final List<Pig> passengerSeats = new ArrayList<>();

    /** The boxes for Java players without the resource pack. */
    final List<BlockDisplay> hull;

    final List<BlockDisplay> ring;

    /** The models of the resource pack, hidden from everyone without it. */
    final ItemDisplay packHull;

    final ItemDisplay packRing;

    /** Stand-in for Bedrock players, wears the whole UFO; its underside turns by an animation of the pack. */
    final ArmorStand bedrockBody;

    /** The entity yaw of the displays (kept); they turn through their transformation, see {@link CarModel#turn}. */
    private final float spawnYaw;

    private float shownYaw;
    private float shownTilt;

    // region Spawning
    UfoBody(Location location) {
        World world = location.getWorld();
        this.spawnYaw = location.getYaw();
        this.shownYaw = this.spawnYaw;
        this.seat = spawnSeat(world, location);
        for (Vector3f place : UfoModel.PASSENGERS) {
            this.passengerSeats.add(
                    spawnSeat(world, location.clone().add(CarBody.offset(this.spawnYaw, place.x, place.z))));
        }
        this.hull = spawnBoxes(world, location, UfoModel.HULL, UfoModel.hull(0f, 0f));
        this.ring = spawnBoxes(world, location, UfoModel.RING, UfoModel.ring(0f, 0f, 0f));
        this.packHull = spawnPackModel(world, location, UfoModel.HULL_ITEM);
        this.packRing = spawnPackModel(world, location, UfoModel.RING_ITEM);
        this.bedrockBody = CarBody.spawnBedrockBody(world, location, item(UfoModel.HULL_ITEM));
    }

    /**
     * Displays first: the first passenger is never a player, so the client never takes control.
     *
     * @return whether the pilot sits (another plugin can forbid it)
     */
    boolean mount(Player pilot) {
        this.hull.forEach(this.seat::addPassenger);
        this.ring.forEach(this.seat::addPassenger);
        this.seat.addPassenger(this.packHull);
        this.seat.addPassenger(this.packRing);
        this.seat.addPassenger(this.bedrockBody);
        return this.seat.addPassenger(pilot);
    }

    /** A seat like the one of a car, but it hovers. */
    private static Pig spawnSeat(World world, Location location) {
        Pig seat = CarBody.spawnSeat(world, location);
        seat.setGravity(false);
        return seat;
    }

    private static List<BlockDisplay> spawnBoxes(
            World world, Location location, List<UfoModel.Part> parts, Quaternionf rotation) {
        List<BlockDisplay> displays = new ArrayList<>(parts.size());
        for (UfoModel.Part part : parts) {
            displays.add(world.spawn(location, BlockDisplay.class, display -> {
                display.setBlock(part.material().createBlockData());
                display.setTransformation(box(part, rotation));
                display.setInterpolationDuration(UfoModel.INTERPOLATION_TICKS);
                display.setPersistent(false);
                display.setRotation(location.getYaw(), 0f);
                if (part.glowing()) display.setBrightness(new Display.Brightness(15, 15));
            }));
        }
        return displays;
    }

    private static ItemDisplay spawnPackModel(World world, Location location, String itemModel) {
        return world.spawn(location, ItemDisplay.class, display -> {
            display.setItemStack(item(itemModel));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTransformation(pack(UfoModel.hull(0f, 0f), UfoModel.hull(0f, 0f)));
            display.setInterpolationDuration(UfoModel.INTERPOLATION_TICKS);
            display.setPersistent(false);
            display.setRotation(location.getYaw(), 0f);
            display.setVisibleByDefault(false);
        });
    }

    private static ItemStack item(String itemModel) {
        return CustomItem.of(Material.PAPER).itemModel(itemModel).asItemStack();
    }
    // endregion

    // region Transformations
    private static Transformation box(UfoModel.Part part, Quaternionf rotation) {
        return new Transformation(
                UfoModel.corner(part, RIDE_HEIGHT, rotation), rotation, new Vector3f(part.size()), new Quaternionf());
    }

    /**
     * The pack models take the same rotation as the boxes: the renderer turns an item model by 180° around Y first
     * (see {@link CarModel#packTransformation}), which puts its front at +Z as well.
     *
     * @param hull where the hull is: the model hangs below the seat by it
     * @param rotation the rotation of this display (the hull's, or the underside turned further)
     */
    private static Transformation pack(Quaternionf hull, Quaternionf rotation) {
        Vector3f offset = new Vector3f(0f, CarModel.PACK_MODEL_LIFT - (float) RIDE_HEIGHT, 0f);
        return new Transformation(hull.transform(offset), rotation, new Vector3f(1f), new Quaternionf());
    }

    private static void show(Display display, Transformation transformation) {
        if (!display.isValid()) return;
        display.setInterpolationDelay(0);
        display.setTransformation(transformation);
    }
    // endregion

    // region Moving
    /** Moves the passenger seats along, see {@link CarBody#moveSeats}; here also up and down. */
    void moveSeats(Vector velocity, float yaw) {
        // Seats add up every block they sink and would hurt their riders with it at the next touch of the ground
        this.seat.setFallDistance(0f);
        Location base = this.seat.getLocation();
        for (int index = 0; index < this.passengerSeats.size(); index++) {
            Pig passengerSeat = this.passengerSeats.get(index);
            if (!passengerSeat.isValid()) continue;
            Vector3f place = UfoModel.PASSENGERS.get(index);
            Location target = base.clone().add(CarBody.offset(yaw, place.x, place.z));
            target.setYaw(yaw);
            Vector way = target.toVector().subtract(passengerSeat.getLocation().toVector());
            if (way.lengthSquared() > CarBody.MAX_SEAT_GAP * CarBody.MAX_SEAT_GAP) {
                passengerSeat.teleportAsync(target);
                continue;
            }
            passengerSeat.setFallDistance(0f);
            passengerSeat.setVelocity(way.add(velocity));
            passengerSeat.setRotation(yaw, 0f);
        }
    }

    /** Turns and leans the hull, when it changed. */
    void pose(float yaw, float tilt) {
        this.bedrockBody.setRotation(yaw, 0f);
        if (yaw == this.shownYaw && tilt == this.shownTilt) return;
        this.shownYaw = yaw;
        this.shownTilt = tilt;
        float turn = Car.wrap(yaw - this.spawnYaw);
        Quaternionf rotation = UfoModel.hull(turn, tilt);
        for (int index = 0; index < this.hull.size(); index++) {
            show(this.hull.get(index), box(UfoModel.HULL.get(index), rotation));
        }
        show(this.packHull, pack(rotation, rotation));
    }

    /** Puts the underside at this angle; clients turn it there smoothly. */
    void spin(float spin) {
        float turn = Car.wrap(this.shownYaw - this.spawnYaw);
        Quaternionf rotation = UfoModel.ring(turn, this.shownTilt, spin);
        for (int index = 0; index < this.ring.size(); index++) {
            show(this.ring.get(index), box(UfoModel.RING.get(index), rotation));
        }
        show(this.packRing, pack(UfoModel.hull(turn, this.shownTilt), rotation));
    }
    // endregion

    // region Riders
    @Nullable Pig freeSeat() {
        for (Pig passengerSeat : this.passengerSeats) {
            if (passengerSeat.isValid() && passengerSeat.getPassengers().isEmpty()) return passengerSeat;
        }
        return null;
    }

    @Nullable Player pilot() {
        return rider(this.seat);
    }

    List<Player> passengers() {
        List<Player> passengers = new ArrayList<>();
        for (Pig passengerSeat : this.passengerSeats) {
            Player passenger = rider(passengerSeat);
            if (passenger != null) passengers.add(passenger);
        }
        return passengers;
    }

    private static @Nullable Player rider(Pig seat) {
        for (Entity passenger : seat.getPassengers()) {
            if (passenger instanceof Player player) return player;
        }
        return null;
    }
    // endregion

    /** The pack models or the boxes. */
    void showTo(Player viewer, boolean packModel, Plugin plugin) {
        List<Display> boxes = new ArrayList<>(this.hull);
        boxes.addAll(this.ring);
        List<Display> models = List.of(this.packHull, this.packRing);
        (packModel ? models : boxes).forEach(display -> viewer.showEntity(plugin, display));
        (packModel ? boxes : models).forEach(display -> viewer.hideEntity(plugin, display));
    }

    /** All entities of the UFO, the seats included. */
    List<Entity> entities() {
        List<Entity> entities = new ArrayList<>(this.hull);
        entities.addAll(this.ring);
        entities.addAll(List.of(this.packHull, this.packRing, this.bedrockBody));
        entities.addAll(this.passengerSeats);
        entities.add(this.seat);
        return entities;
    }

    /** Removes all entities; pilot and passengers are ejected. */
    void remove() {
        for (Entity entity : entities()) {
            if (!entity.isValid()) continue;
            entity.eject();
            entity.remove();
        }
    }
}
