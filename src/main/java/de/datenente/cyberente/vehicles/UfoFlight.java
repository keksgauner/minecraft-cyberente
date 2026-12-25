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

/**
 * How a UFO flies by hand: speed, climb and direction from the keys of the pilot. It hovers without keys and turns on
 * the spot. Pure numbers, per tick (20 ticks = 1 second).
 */
final class UfoFlight {

    /** 0.9 blocks per tick = 18 blocks/s ≈ 65 km/h. */
    static final double MAX_SPEED = 0.9;

    static final double MAX_REVERSE = 0.3;
    static final double ACCELERATION = 0.03;
    /** Without keys the UFO slows down by this much, until it hovers. */
    static final double DRAG = 0.02;

    static final double MAX_CLIMB = 0.45;
    static final double CLIMB_ACCELERATION = 0.05;

    /** Turning degrees per tick. */
    static final float TURN = 4f;

    /** The hull leans forward by this many degrees at full speed. */
    static final float MAX_TILT = 6f;

    /** Degrees the underside turns per tick while the UFO hovers, and what full speed adds. */
    static final float IDLE_SPIN = 6f;

    static final float SPEED_SPIN = 12f;

    /**
     * The keys of the pilot in one tick.
     *
     * @param up the jump key
     * @param down the sprint key (sneaking gets out)
     */
    record Controls(boolean forward, boolean backward, boolean left, boolean right, boolean up, boolean down) {

        static final Controls NONE = new Controls(false, false, false, false, false, false);
    }

    private double speed;
    private double climb;
    private float yaw;

    UfoFlight(float yaw) {
        this.yaw = yaw;
    }

    /** Blocks per tick to the front, negative backwards. */
    double speed() {
        return this.speed;
    }

    /** Blocks per tick upwards, negative downwards. */
    double climb() {
        return this.climb;
    }

    float yaw() {
        return this.yaw;
    }

    void steer(Controls controls) {
        this.speed = Math.clamp(
                approach(this.speed, direction(controls.forward(), controls.backward()), ACCELERATION, DRAG),
                -MAX_REVERSE,
                MAX_SPEED);
        this.climb = Math.clamp(
                approach(this.climb, direction(controls.up(), controls.down()), CLIMB_ACCELERATION, CLIMB_ACCELERATION),
                -MAX_CLIMB,
                MAX_CLIMB);
        turn(direction(controls.right(), controls.left()) * TURN);
    }

    /** Bedrock pilots steer with their view, see {@link Car}. */
    void steerTowards(float view) {
        float difference = Car.wrap(view - this.yaw);
        if (Math.abs(difference) < Car.VIEW_DEAD_ZONE) return;
        turn(Math.clamp(difference, -TURN, TURN));
    }

    void turn(float degrees) {
        this.yaw = Car.wrap(this.yaw + degrees);
    }

    /** The autopilot flies straight up or down. */
    void autopilot(double climb) {
        this.speed = 0;
        this.climb = climb;
    }

    void stop() {
        autopilot(0);
    }

    /** The UFO is as high as it may fly by hand: it keeps its speed but climbs no further. */
    void ceiling() {
        this.climb = Math.min(0, this.climb);
    }

    /** Degrees the hull leans forward (backwards when negative). */
    float tilt() {
        return (float) (this.speed / MAX_SPEED) * MAX_TILT;
    }

    /** Degrees the underside turns in this tick. */
    float spin() {
        return IDLE_SPIN + (float) (Math.abs(this.speed) / MAX_SPEED) * SPEED_SPIN;
    }

    private static int direction(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    /** Faster into the direction of the key; without a key back to zero. */
    private static double approach(double value, int direction, double acceleration, double drag) {
        if (direction != 0) return value + direction * acceleration;
        return value > 0 ? Math.max(0, value - drag) : Math.min(0, value + drag);
    }
}
