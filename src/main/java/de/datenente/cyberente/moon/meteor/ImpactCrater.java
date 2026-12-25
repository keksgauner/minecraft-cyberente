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

import java.util.ArrayList;
import java.util.List;

/** The shape of the small crater a meteoroid leaves. */
final class ImpactCrater {

    static final int MIN_RADIUS = 3;
    static final int MAX_RADIUS = 5;

    private ImpactCrater() {}

    /**
     * One column of the crater, relative to its center.
     *
     * @param change blocks to remove (negative) or to add for the rim (positive)
     */
    record Column(int dx, int dz, int change) {}

    /** All columns that change. */
    static List<Column> columns(int radius) {
        int depth = depth(radius);
        List<Column> columns = new ArrayList<>();
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                double distance = Math.hypot(dx, dz);
                if (distance > radius + 1) continue;
                double share = distance / radius;
                int change = distance > radius ? 1 : -(int) Math.round(depth * (1 - share * share));
                if (change != 0) columns.add(new Column(dx, dz, change));
            }
        }
        return columns;
    }

    static int depth(int radius) {
        return (radius + 2) / 2;
    }
}
