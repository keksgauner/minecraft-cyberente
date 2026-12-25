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

import java.util.List;
import org.bukkit.Material;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The look of the UFO. Java players with the resource pack see two item models ({@link #HULL_ITEM} and
 * {@link #RING_ITEM}), everyone else on Java the boxes below as block displays; Bedrock players see the item
 * {@link #HULL_ITEM} with its own animation.
 *
 * <p>All coordinates are in blocks relative to the ground below the center: +Z is the front, Y goes up. The underside
 * ({@link #RING}) is a part of its own, it turns around the vertical axis through the center.
 */
final class UfoModel {

    static final String HULL_ITEM = "cyberente:ufo";
    static final String RING_ITEM = "cyberente:ufo_ring";

    /** Places of the passengers around the pilot (x, z), who sits in the middle. */
    static final List<Vector3f> PASSENGERS =
            List.of(new Vector3f(0.9f, 0f, 0f), new Vector3f(-0.9f, 0f, 0f), new Vector3f(0f, 0f, -0.9f));

    /**
     * One box.
     *
     * @param glowing drawn at full brightness (lights)
     */
    record Part(Material material, boolean glowing, Vector3f center, Vector3f size) {}

    /** Saucer with a glass dome; the three flat boxes together look like an octagon. */
    static final List<Part> HULL = List.of(
            box(Material.LIGHT_GRAY_CONCRETE, 0f, 0.75f, 0f, 3.6f, 0.5f, 3.6f),
            box(Material.LIGHT_GRAY_CONCRETE, 0f, 0.75f, 0f, 5f, 0.3f, 2f),
            box(Material.LIGHT_GRAY_CONCRETE, 0f, 0.75f, 0f, 2f, 0.3f, 5f),
            box(Material.GLASS, 0f, 1.6f, 0f, 2.4f, 1.2f, 2.4f),
            box(Material.GLASS, 0f, 2.35f, 0f, 1.6f, 0.3f, 1.6f),
            light(Material.SEA_LANTERN, 2.5f, 0.75f, 0f, 0.25f),
            light(Material.SEA_LANTERN, -2.5f, 0.75f, 0f, 0.25f),
            light(Material.SEA_LANTERN, 0f, 0.75f, 2.5f, 0.25f),
            light(Material.SEA_LANTERN, 0f, 0.75f, -2.5f, 0.25f));

    /** The turning underside: a dark plate with four lights, so the turn can be seen. */
    static final List<Part> RING = List.of(
            box(Material.GRAY_CONCRETE, 0f, 0.35f, 0f, 2.4f, 0.3f, 2.4f),
            light(Material.VERDANT_FROGLIGHT, 1.2f, 0.25f, 0f, 0.3f),
            light(Material.VERDANT_FROGLIGHT, -1.2f, 0.25f, 0f, 0.3f),
            light(Material.VERDANT_FROGLIGHT, 0f, 0.25f, 1.2f, 0.3f),
            light(Material.VERDANT_FROGLIGHT, 0f, 0.25f, -1.2f, 0.3f));

    /** Ticks over which clients move the displays to a new position; the underside gets a new one this often. */
    static final int INTERPOLATION_TICKS = 4;

    private UfoModel() {}

    private static Part box(Material material, float x, float y, float z, float width, float height, float depth) {
        return new Part(material, false, new Vector3f(x, y, z), new Vector3f(width, height, depth));
    }

    private static Part light(Material material, float x, float y, float z, float edge) {
        return new Part(material, true, new Vector3f(x, y, z), new Vector3f(edge));
    }

    /**
     * The position of the hull: turned like the UFO and leaning forward.
     *
     * @param turn degrees the UFO has turned since the displays were spawned, see {@link CarModel#transformation}
     * @param tilt degrees the front goes down
     */
    static Quaternionf hull(float turn, float tilt) {
        return new Quaternionf().rotationY((float) Math.toRadians(-turn)).rotateX((float) Math.toRadians(tilt));
    }

    /** The position of the underside: like the hull, turned further around its own axis. */
    static Quaternionf ring(float turn, float tilt, float spin) {
        return hull(turn, tilt).rotateY((float) Math.toRadians(spin));
    }

    /** A block display spans (0,0,0)..(1,1,1): where its corner goes for this box. */
    static Vector3f corner(Part part, double heightOffset, Quaternionf rotation) {
        Vector3f size = part.size();
        Vector3f corner = new Vector3f(part.center()).sub(size.x / 2f, size.y / 2f, size.z / 2f);
        corner.sub(0f, (float) heightOffset, 0f);
        return rotation.transform(corner);
    }
}
