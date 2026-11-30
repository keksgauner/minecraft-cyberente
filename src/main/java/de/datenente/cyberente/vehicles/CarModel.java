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
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The look of the car, built from block displays (no resource pack needed).
 *
 * <p>All coordinates are in blocks relative to the ground below the car's center: +Z is the
 * front, +X the left side, Y goes up. Display entities rotate their model with their yaw, so the
 * model turns with the car when the car sets the yaw of every part.
 */
public final class CarModel {

    /**
     * One box of the model.
     *
     * @param material the block shown
     * @param center center of the box
     * @param size size of the box
     * @param glowing rendered at full brightness (lights)
     */
    record Part(Material material, Vector3f center, Vector3f size, boolean glowing) {}

    /** Material placeholder for the body: replaced by the chosen car color. */
    static final Material BODY = Material.STRUCTURE_VOID;

    static final List<Part> PARTS = List.of(
            // Body
            part(BODY, 0, 0.5f, 0, 1.5f, 0.6f, 3.0f), // lower body
            part(BODY, 0, 0.85f, 0.95f, 1.5f, 0.1f, 1.1f), // hood
            part(BODY, 0, 0.85f, -1.15f, 1.5f, 0.1f, 0.7f), // trunk
            part(BODY, 0, 1.85f, -0.25f, 1.4f, 0.1f, 1.3f), // roof
            // Cabin (seen from inside, the glass faces are culled: free view for the driver). High enough
            // for the raised seat (Car.SEAT_RAISE): the driver's eyes are at about 1.65, the roof at 1.8
            part(Material.GLASS, 0, 1.325f, -0.25f, 1.4f, 0.95f, 1.3f),
            // Wheels
            part(Material.BLACK_CONCRETE, 0.76f, 0.25f, 1.0f, 0.2f, 0.5f, 0.5f),
            part(Material.BLACK_CONCRETE, -0.76f, 0.25f, 1.0f, 0.2f, 0.5f, 0.5f),
            part(Material.BLACK_CONCRETE, 0.76f, 0.25f, -1.0f, 0.2f, 0.5f, 0.5f),
            part(Material.BLACK_CONCRETE, -0.76f, 0.25f, -1.0f, 0.2f, 0.5f, 0.5f),
            // Bumpers and grille
            part(Material.LIGHT_GRAY_CONCRETE, 0, 0.3f, 1.55f, 1.55f, 0.12f, 0.1f),
            part(Material.LIGHT_GRAY_CONCRETE, 0, 0.3f, -1.55f, 1.55f, 0.12f, 0.1f),
            part(Material.BLACK_CONCRETE, 0, 0.55f, 1.52f, 0.6f, 0.2f, 0.04f),
            // Head- and taillights
            light(Material.SEA_LANTERN, 0.5f, 0.65f, 1.52f),
            light(Material.SEA_LANTERN, -0.5f, 0.65f, 1.52f),
            light(Material.REDSTONE_BLOCK, 0.5f, 0.65f, -1.52f),
            light(Material.REDSTONE_BLOCK, -0.5f, 0.65f, -1.52f));

    static Part part(Material material, float x, float y, float z, float sizeX, float sizeY, float sizeZ) {
        return new Part(material, new Vector3f(x, y, z), new Vector3f(sizeX, sizeY, sizeZ), false);
    }

    static Part light(Material material, float x, float y, float z) {
        return new Part(material, new Vector3f(x, y, z), new Vector3f(0.3f, 0.15f, 0.05f), true);
    }

    private CarModel() {}

    /**
     * Spawns the parts at the given location, not yet mounted.
     *
     * @param bodyMaterial the color of the body
     * @param heightOffset height of the display origin above the ground (where the parts ride)
     */
    static List<BlockDisplay> spawn(World world, Location location, Material bodyMaterial, double heightOffset) {
        List<BlockDisplay> displays = new ArrayList<>(PARTS.size());
        for (Part part : PARTS) {
            Material material = part.material() == BODY ? bodyMaterial : part.material();
            displays.add(world.spawn(location, BlockDisplay.class, display -> {
                display.setBlock(material.createBlockData());
                display.setTransformation(transformation(part, heightOffset));
                display.setPersistent(false);
                display.setRotation(location.getYaw(), 0f);
                if (part.glowing()) display.setBrightness(new Display.Brightness(15, 15));
            }));
        }
        return displays;
    }

    /** Moves the model so that its ground is {@code heightOffset} below the display origin. */
    static void applyHeightOffset(List<BlockDisplay> displays, double heightOffset) {
        for (int i = 0; i < displays.size() && i < PARTS.size(); i++) {
            displays.get(i).setTransformation(transformation(PARTS.get(i), heightOffset));
        }
    }

    /** A block display spans (0,0,0)..(1,1,1): scale it to the part size and move its corner. */
    static Transformation transformation(Part part, double heightOffset) {
        Vector3f size = part.size();
        Vector3f corner = new Vector3f(part.center()).sub(size.x / 2f, size.y / 2f, size.z / 2f);
        corner.y -= (float) heightOffset;
        return new Transformation(corner, new Quaternionf(), new Vector3f(size), new Quaternionf());
    }
}
