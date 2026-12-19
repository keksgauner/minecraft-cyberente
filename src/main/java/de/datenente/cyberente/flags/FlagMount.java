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
package de.datenente.cyberente.flags;

import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * What a flag hangs on. Decides where the cloth starts ({@link #offset()}: distance from the anchor
 * along the flag direction) and which block keeps the flag alive ({@link FlagMasts#isValid}).
 */
public enum FlagMount {
    /** A block of a thin mast (fence, wall, bars …), top or lower: the cloth starts just next to the mast. */
    POST(WaveAnimation.MAST_OFFSET),
    /** Top of a column of at least three full blocks: the cloth starts at the edge of the block. */
    PILLAR(0.52),
    /**
     * Side of a wall at least three full blocks high: the cloth sticks out of the clicked face, the
     * anchor is already on the face.
     */
    WALL(0.02);

    final double offset;

    FlagMount(double offset) {
        this.offset = offset;
    }

    /** Distance of the first column from the anchor, in blocks. */
    public double offset() {
        return this.offset;
    }

    /** Stored in the database ({@code post}, {@code pillar}, {@code wall}). */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** {@link #POST} for unknown or missing values (flags from before mounts existed). */
    public static FlagMount parse(@Nullable String id) {
        if (id == null) return POST;
        for (FlagMount mount : values()) {
            if (mount.id().equalsIgnoreCase(id)) return mount;
        }
        return POST;
    }
}
