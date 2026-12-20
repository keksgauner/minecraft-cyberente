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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * One car model (classic, sports car, …), built from block displays for Java players. The models come from the bundled
 * {@code car-models.json} ({@link CarModels}); the resource pack has a copy of that file for the Bedrock models.
 *
 * <p>All coordinates are in blocks relative to the ground below the car's center: +Z is the front, +X the left side, Y
 * goes up. The driver sits on the left ({@link #driver}): the seat entity is there, so the boxes are moved by the
 * driver's place. Display entities rotate their model with their yaw, so the model turns with the car when the car sets
 * the yaw of every part.
 *
 * @param id the name in commands, messages ({@code vehicle.model.name.<id>}) and the resource pack
 * @param driver the driver's place (x, z)
 * @param passengers the places of the passengers (x, z); others get in with a right click
 * @param parts the boxes of the model
 */
public record CarModel(String id, Vector2f driver, List<Vector2f> passengers, List<Part> parts) {

    /** The model of the cars up to 3.9.3 and of players who never chose one. */
    public static final String DEFAULT_ID = "classic";

    /**
     * Ticks over which clients turn the displays to a new direction: a little longer than one update (every tick
     * while steering), so late packets do not show as jerks.
     */
    static final int TURN_INTERPOLATION_TICKS = 2;

    /**
     * The item model of the resource pack is drawn one block lower than the ground below the car's center: its pixel
     * 8 (the item's center) is at the display origin, and {@code display.fixed} scales it to full size.
     */
    static final float PACK_MODEL_LIFT = 1f;

    /** Item model of the car in the resource pack: {@code cyberente:car_<color>} (classic) or {@code car_<model>_<color>}. */
    static final String ITEM_MODEL_PREFIX = "cyberente:car_";

    public CarModel {
        passengers = List.copyOf(passengers);
        parts = List.copyOf(parts);
    }

    /** Number of places, the driver included. */
    public int places() {
        return 1 + this.passengers.size();
    }

    /** A passenger place relative to the driver (x, z), where its seat entity goes. */
    public Vector2f passengerOffset(int index) {
        return new Vector2f(this.passengers.get(index)).sub(this.driver);
    }

    /** What a box is made of: the body takes the chosen colour, the rest is fixed. */
    public enum Role {
        BODY(null, false),
        /** Seen from inside, the glass faces are culled: free view for the driver. */
        GLASS(Material.GLASS, false),
        WHEEL(Material.BLACK_CONCRETE, false),
        BLACK(Material.BLACK_CONCRETE, false),
        TRIM(Material.LIGHT_GRAY_CONCRETE, false),
        HEADLIGHT(Material.SEA_LANTERN, true),
        TAILLIGHT(Material.REDSTONE_BLOCK, true);

        /** The block shown, null for the body (the car colour). */
        final @Nullable Material material;

        /** Rendered at full brightness (lights). */
        final boolean glowing;

        Role(@Nullable Material material, boolean glowing) {
            this.material = material;
            this.glowing = glowing;
        }

        /** The role of a {@code "role"} value in car-models.json, e.g. {@code "headlight"}. */
        static Role parse(String name) {
            return valueOf(name.toUpperCase(Locale.ROOT));
        }
    }

    /**
     * One box of the model.
     *
     * @param center center of the box
     * @param size size of the box
     */
    public record Part(Role role, Vector3f center, Vector3f size) {

        float minZ() {
            return this.center.z - this.size.z / 2f;
        }
    }

    /** The exhaust pipe in the middle of the rear end, relative to the driver (x, z). */
    public Vector2f exhaust() {
        float rear = 0;
        for (Part part : this.parts) {
            rear = Math.min(rear, part.minZ());
        }
        return new Vector2f(-this.driver.x, rear - this.driver.y);
    }

    /** The item model of this model in that colour (resource pack: Java item display and Bedrock stand-in). */
    public String itemModel(String color) {
        String model = DEFAULT_ID.equals(this.id) ? "" : this.id + "_";
        return ITEM_MODEL_PREFIX + model + color;
    }

    /**
     * Spawns the parts at the given location, not yet mounted.
     *
     * @param bodyMaterial the colour of the body
     * @param heightOffset height of the display origin above the ground (where the parts ride)
     * @param bodyParts gets the displays of the body (for repainting)
     */
    List<BlockDisplay> spawn(
            World world, Location location, Material bodyMaterial, double heightOffset, List<BlockDisplay> bodyParts) {
        List<BlockDisplay> displays = new ArrayList<>(this.parts.size());
        for (Part part : this.parts) {
            Material material = part.role().material == null ? bodyMaterial : part.role().material;
            BlockDisplay spawned = world.spawn(location, BlockDisplay.class, display -> {
                display.setBlock(material.createBlockData());
                display.setTransformation(transformation(part, heightOffset, this.driver, 0f));
                display.setInterpolationDuration(TURN_INTERPOLATION_TICKS);
                display.setPersistent(false);
                display.setRotation(location.getYaw(), 0f);
                if (part.role().glowing) display.setBrightness(new Display.Brightness(15, 15));
            });
            displays.add(spawned);
            if (part.role() == Role.BODY) bodyParts.add(spawned);
        }
        return displays;
    }

    /**
     * A block display spans (0,0,0)..(1,1,1): scale it to the part size and move its corner. The display rides the
     * driver's seat, so the corner is relative to the driver.
     *
     * @param turn degrees the car has turned since the display was spawned: the displays keep their entity yaw and
     *     turn through the transformation, which clients interpolate smoothly (a new entity yaw every tick flickers)
     */
    static Transformation transformation(Part part, double heightOffset, Vector2f driver, float turn) {
        Vector3f size = part.size();
        Vector3f corner = new Vector3f(part.center()).sub(size.x / 2f, size.y / 2f, size.z / 2f);
        corner.sub(driver.x, (float) heightOffset, driver.y);
        // Clients draw a display turned by -yaw around Y; a larger yaw is a turn by -turn
        Quaternionf rotation = new Quaternionf().rotationY((float) Math.toRadians(-turn));
        return new Transformation(rotation.transform(corner), rotation, new Vector3f(size), new Quaternionf());
    }

    /**
     * The item display with the whole car from the resource pack (Java players with the pack). It rides the driver's
     * seat like the block displays; the item display renderer turns the model by 180° around Y, which makes the
     * pack's coordinates (x mirrored, z mirrored) match +X left and +Z front.
     *
     * @param turn see {@link #transformation(Part, double, Vector2f, float)}
     */
    static Transformation packTransformation(double heightOffset, Vector2f driver, float turn) {
        Vector3f offset = new Vector3f(-driver.x, PACK_MODEL_LIFT - (float) heightOffset, -driver.y);
        Quaternionf rotation = new Quaternionf().rotationY((float) Math.toRadians(-turn));
        return new Transformation(rotation.transform(offset), rotation, new Vector3f(1f), new Quaternionf());
    }

    /** Puts every display (in the order of {@link #parts}) at the given turn, interpolated by the clients. */
    void turn(List<BlockDisplay> displays, double heightOffset, float turn) {
        for (int index = 0; index < displays.size(); index++) {
            BlockDisplay display = displays.get(index);
            if (!display.isValid()) continue;
            display.setInterpolationDelay(0);
            display.setTransformation(transformation(this.parts.get(index), heightOffset, this.driver, turn));
        }
    }
}
