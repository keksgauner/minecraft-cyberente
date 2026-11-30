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

/**
 * The wave of a flag (pure math, no Bukkit dependency).
 *
 * <p>Every column of the flag is a straight piece of cloth. Column {@code i} points in direction
 * {@code base + angle_i} (rotation around the vertical axis), the columns are chained one after
 * the other, so the cloth keeps its length and never gets gaps:
 *
 * <pre>
 * phase_i = ω · t − k · x_i + offset
 * angle_i = A · (0.3 + 0.7 · x_i / L) · sin(phase_i)     // calm at the mast, strong at the tip
 * </pre>
 */
public final class WaveAnimation {

    /**
     * How strong the wind blows.
     *
     * @param amplitude maximum angle of a column at the tip, in radians
     * @param speed angular speed ω of the wave, in radians per second
     * @param waveLength length of one wave along the flag, in blocks
     */
    public record Wind(double amplitude, double speed, double waveLength) {}

    public static final Wind CALM = new Wind(0.14, 3.5, 2.6);
    public static final Wind RAIN = new Wind(0.24, 5.5, 2.2);
    public static final Wind STORM = new Wind(0.36, 8.0, 1.8);

    /** The flag starts a bit away from the center of the mast block (fence post half width). */
    public static final double MAST_OFFSET = 0.15;

    private WaveAnimation() {}

    public static Wind wind(boolean storm, boolean thundering) {
        if (thundering) return STORM;
        return storm ? RAIN : CALM;
    }

    /**
     * Angle of every column relative to the flag direction.
     *
     * @param columns number of columns
     * @param columnWidth width of a column in blocks
     * @param seconds animation time
     * @param offset phase offset of this flag, so flags do not wave in sync
     */
    public static double[] angles(int columns, double columnWidth, double seconds, double offset, Wind wind) {
        double[] angles = new double[columns];
        double length = columns * columnWidth;
        double k = 2 * Math.PI / wind.waveLength();
        for (int i = 0; i < columns; i++) {
            double x = (i + 0.5) * columnWidth;
            double phase = wind.speed() * seconds - k * x + offset;
            angles[i] = wind.amplitude() * (0.3 + 0.7 * x / length) * Math.sin(phase);
        }
        return angles;
    }

    /**
     * Start points of the columns in the horizontal plane, relative to the mast center:
     * {@code [i][0]} = x (east), {@code [i][1]} = z (south). Index {@code columns} is the tip.
     *
     * @param base direction of the flag: a rotation by {@code base} around the vertical axis turns
     *     +X into the flag direction, i.e. the direction is {@code (cos base, −sin base)}
     */
    public static double[][] chain(double base, double[] angles, double columnWidth) {
        return chain(base, angles, columnWidth, MAST_OFFSET);
    }

    /**
     * Like {@link #chain(double, double[], double)}, with the distance of the first column from the
     * anchor ({@link FlagMount#offset()}).
     */
    public static double[][] chain(double base, double[] angles, double columnWidth, double offset) {
        double[][] points = new double[angles.length + 1][2];
        points[0][0] = Math.cos(base) * offset;
        points[0][1] = -Math.sin(base) * offset;
        for (int i = 0; i < angles.length; i++) {
            double direction = base + angles[i];
            points[i + 1][0] = points[i][0] + Math.cos(direction) * columnWidth;
            points[i + 1][1] = points[i][1] - Math.sin(direction) * columnWidth;
        }
        return points;
    }
}
