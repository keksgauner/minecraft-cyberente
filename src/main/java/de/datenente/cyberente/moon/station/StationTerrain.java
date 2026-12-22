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
package de.datenente.cyberente.moon.station;

/** Levels the ground: flat below the station, then a 45 degree slope to the natural height. */
final class StationTerrain {

    /** Width of the slope around the flat area. */
    static final int TRANSITION = 12;

    /** Distance from the center up to which blocks change. */
    static final int REACH = StationBlueprint.RADIUS + TRANSITION;

    private StationTerrain() {}

    static boolean isAffected(int dx, int dz) {
        return dx * dx + dz * dz <= REACH * REACH;
    }

    static boolean isFlat(int dx, int dz) {
        return dx * dx + dz * dz <= StationBlueprint.RADIUS * StationBlueprint.RADIUS;
    }

    /**
     * The new height of the ground in this column.
     *
     * @param natural height of the natural ground (highest solid block)
     * @param floor height of the station floor
     */
    static int height(int dx, int dz, int natural, int floor) {
        if (isFlat(dx, dz)) return floor;
        int slope = (int) Math.ceil(Math.sqrt(dx * dx + dz * dz)) - StationBlueprint.RADIUS;
        return Math.clamp(natural, floor - slope, floor + slope);
    }
}
