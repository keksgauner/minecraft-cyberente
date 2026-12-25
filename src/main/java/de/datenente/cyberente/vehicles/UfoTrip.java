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
 * The automatic flight of a UFO to another world: the underside spins up, the UFO shoots into the sky, changes the
 * world up there and sinks to the ground on the other side. Pure numbers, per tick.
 */
final class UfoTrip {

    /** What the UFO is doing. */
    enum Phase {
        /** The pilot flies. */
        MANUAL,
        /** Spinning up before the start; the pilot can still call it off. */
        WARMUP,
        ASCENT,
        DESCENT
    }

    /** Ticks the underside spins up before the UFO starts. */
    static final int WARMUP_TICKS = 60;

    /** The UFO lifts off slowly while it spins up. */
    static final double WARMUP_CLIMB = 0.04;

    static final double ASCENT_ACCELERATION = 0.04;
    static final double MAX_ASCENT = 1.6;

    /** Slower than this during the ascent, something is in the way. */
    static final double BLOCKED_CLIMB = 0.01;

    /** Blocked for this many ticks, the trip is called off. */
    static final int BLOCKED_TICKS = 20;

    /** The UFO leaves the world this far above its highest block; flying there by hand starts the trip too. */
    static final int LEAVE_ABOVE_TOP = 24;

    /** The UFO arrives this far below the highest block of the other world. */
    static final int ARRIVE_BELOW_TOP = 16;

    static final double MAX_DESCENT = 1.4;
    /** The last blocks are slow, so the UFO does not hit the ground. */
    static final double MIN_DESCENT = 0.12;
    /** Part of the height above the ground the UFO sinks per tick. */
    static final double DESCENT_RATIO = 0.06;

    /** Closer to the ground than this, the UFO has landed. */
    static final double LANDED_GAP = 0.3;

    /** Degrees the underside turns per tick at the end of the warm-up and during the trip. */
    static final float TRIP_SPIN = 30f;

    private UfoTrip() {}

    /** The climb of the next tick of the ascent. */
    static double ascent(double climb) {
        return Math.min(MAX_ASCENT, Math.max(climb, 0) + ASCENT_ACCELERATION);
    }

    /** The (negative) climb of the descent, this high above the ground. */
    static double descent(double gap) {
        return -Math.clamp(gap * DESCENT_RATIO, MIN_DESCENT, MAX_DESCENT);
    }

    /** Degrees the underside turns per tick, this far into the warm-up. */
    static float warmupSpin(int ticks) {
        float progress = Math.clamp((float) ticks / WARMUP_TICKS, 0f, 1f);
        return UfoFlight.IDLE_SPIN + (TRIP_SPIN - UfoFlight.IDLE_SPIN) * progress;
    }

    /** Seconds until the start, for the countdown. */
    static int secondsLeft(int ticks) {
        return Math.ceilDiv(Math.max(0, WARMUP_TICKS - ticks), 20);
    }
}
