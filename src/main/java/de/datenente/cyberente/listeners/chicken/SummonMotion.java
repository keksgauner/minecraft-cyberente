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
package de.datenente.cyberente.listeners.chicken;

import java.util.random.RandomGenerator;

/** How the summoned chicken rises (offsets from its spot, in blocks). Pure maths, see {@code SummonMotionTest}. */
public enum SummonMotion {
    /** Straight up. */
    RISE,
    /** Up on a small circle that gets narrower. */
    WOBBLE,
    /** Up in little hops that get smaller. */
    BOUNCE;

    /** Radius of the wobble circle at the start. */
    static final double WOBBLE_RADIUS = 0.25;

    /** Wobble circles during the whole summon. */
    static final double WOBBLE_TURNS = 4;

    /** Height of the first hop. */
    static final double BOUNCE_HEIGHT = 0.35;

    /** Hops during the whole summon. */
    static final double BOUNCE_HOPS = 6;

    /** Sideways offset {x, z} at progress 0..1 (zero for straight motions). */
    public double[] sideways(double progress) {
        if (this != WOBBLE) return new double[] {0, 0};
        double radius = WOBBLE_RADIUS * (1 - progress);
        double angle = progress * WOBBLE_TURNS * 2 * Math.PI;
        return new double[] {Math.cos(angle) * radius, Math.sin(angle) * radius};
    }

    /** Extra height on top of the steady rise at progress 0..1. */
    public double lift(double progress) {
        if (this != BOUNCE) return 0;
        return Math.abs(Math.sin(progress * BOUNCE_HOPS * Math.PI)) * BOUNCE_HEIGHT * (1 - progress);
    }

    /** A random index below {@code count}, never {@code last} (if there is a choice): the styles alternate. */
    public static int otherIndex(int count, int last, RandomGenerator random) {
        if (count <= 1) return 0;
        if (last < 0 || last >= count) return random.nextInt(count);
        int index = random.nextInt(count - 1);
        return index >= last ? index + 1 : index;
    }
}
