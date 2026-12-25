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
package de.datenente.cyberente.moon.meteor;

import java.util.random.RandomGenerator;
import org.joml.Vector3f;

/**
 * The straight, slanted way of a meteoroid to the ground.
 *
 * @param start where it appears, relative to the impact
 */
record FallPath(Vector3f start) {

    /** Time from the first glow to the impact (4 s): enough to see it and step aside. */
    static final int TICKS = 80;

    static final float HEIGHT = 100;

    /** How far to the side it starts. */
    static final float MIN_SIDE = 30;

    static final float MAX_SIDE = 60;

    static FallPath random(RandomGenerator random) {
        double angle = random.nextDouble(2 * Math.PI);
        double side = random.nextDouble(MIN_SIDE, MAX_SIDE);
        return new FallPath(new Vector3f((float) (Math.cos(angle) * side), HEIGHT, (float) (Math.sin(angle) * side)));
    }

    /** The place after this many ticks, relative to the impact. */
    Vector3f at(int tick) {
        return new Vector3f(this.start).mul(1 - Math.clamp((float) tick / TICKS, 0f, 1f));
    }
}
