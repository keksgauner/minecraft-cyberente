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
package de.datenente.cyberente.moon.terrain;

/**
 * A crater of the landscape: a bowl with a flat floor and a raised rim that runs out; big ones have a central peak.
 *
 * @param radius distance from the center to the top of the rim
 */
record Crater(double x, double z, double radius) {

    /** The rim runs out at this many radii. */
    static final double REACH = 1.6;

    private static final double DEPTH_PER_RADIUS = 0.45;
    private static final double MAX_DEPTH = 24;
    private static final double RIM_PER_RADIUS = 0.14;
    private static final double MAX_RIM = 6;

    /** The bowl would be this much deeper without its flat floor. */
    private static final double FLOOR_CUT = 1.35;

    private static final double PEAK_MIN_RADIUS = 45;
    private static final double PEAK_WIDTH = 0.18;
    private static final double PEAK_HEIGHT = 0.45;

    double depth() {
        return Math.min(this.radius * DEPTH_PER_RADIUS, MAX_DEPTH);
    }

    double rim() {
        return Math.min(this.radius * RIM_PER_RADIUS, MAX_RIM);
    }

    double reach() {
        return this.radius * REACH;
    }

    /**
     * How much the crater raises (rim) or lowers (bowl) the ground here.
     *
     * @param wobble changes the distance a little, so the crater is not a perfect circle
     */
    double change(int blockX, int blockZ, double wobble) {
        double distance = Math.hypot(blockX - this.x, blockZ - this.z) / this.radius * (1 + wobble);
        if (distance >= REACH) return 0;
        if (distance >= 1) {
            double runOut = 1 - (distance - 1) / (REACH - 1);
            return rim() * runOut * runOut;
        }
        double depth = depth();
        double bowl = -depth * FLOOR_CUT + (depth * FLOOR_CUT + rim()) * distance * distance;
        return Math.max(-depth, bowl) + peak(distance);
    }

    private double peak(double distance) {
        if (this.radius < PEAK_MIN_RADIUS || distance >= PEAK_WIDTH) return 0;
        return depth() * PEAK_HEIGHT * (1 - distance / PEAK_WIDTH);
    }
}
