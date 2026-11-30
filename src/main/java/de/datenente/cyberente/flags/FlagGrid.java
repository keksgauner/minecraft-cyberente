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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Turns a flag picture into vertical columns of runs (pure logic, no Bukkit dependency).
 *
 * <p>The flag waves column by column: all parts of a column move together. Neighbouring pixels of
 * a column with the same color become one run, so one block display per run is enough.
 * Coordinates are in pixels, measured from the top edge.
 */
public final class FlagGrid {

    /**
     * Part of a column from {@code from} to {@code to} pixels below the top edge.
     *
     * @param value the color (material) of the run
     */
    public record Run<T>(double from, double to, T value) {}

    private FlagGrid() {}

    /** Columns from rows of pixels, top row first. All rows must have the same length. */
    public static <T> List<List<Run<T>>> fromRows(List<List<T>> rows) {
        if (rows.isEmpty()) throw new IllegalArgumentException("A flag needs at least one row.");
        int width = rows.getFirst().size();
        if (width == 0) throw new IllegalArgumentException("A flag needs at least one column.");
        for (List<T> row : rows) {
            if (row.size() != width) throw new IllegalArgumentException("All rows must have the same length.");
        }

        List<List<Run<T>>> columns = new ArrayList<>(width);
        for (int x = 0; x < width; x++) {
            List<Run<T>> column = new ArrayList<>();
            int start = 0;
            for (int y = 1; y <= rows.size(); y++) {
                if (y < rows.size()
                        && Objects.equals(rows.get(y).get(x), rows.get(start).get(x))) continue;
                column.add(new Run<>(start, y, rows.get(start).get(x)));
                start = y;
            }
            columns.add(List.copyOf(column));
        }
        return List.copyOf(columns);
    }

    /**
     * Horizontal stripes of equal height, top stripe first. The stripes need not fit the pixel
     * grid: 6 stripes on a 9 pixel high flag are 1.5 pixels each.
     */
    public static <T> List<List<Run<T>>> horizontalStripes(int width, int height, List<T> colors) {
        checkStripes(width, height, colors);
        double stripe = (double) height / colors.size();
        List<Run<T>> column = new ArrayList<>(colors.size());
        for (int i = 0; i < colors.size(); i++) {
            column.add(new Run<>(i * stripe, (i + 1) * stripe, colors.get(i)));
        }
        List<Run<T>> runs = List.copyOf(column);
        List<List<Run<T>>> columns = new ArrayList<>(width);
        for (int x = 0; x < width; x++) columns.add(runs);
        return List.copyOf(columns);
    }

    /** Vertical stripes, left (at the mast) first. Each column gets the stripe it lies in. */
    public static <T> List<List<Run<T>>> verticalStripes(int width, int height, List<T> colors) {
        checkStripes(width, height, colors);
        List<List<Run<T>>> columns = new ArrayList<>(width);
        for (int x = 0; x < width; x++) {
            T color = colors.get(x * colors.size() / width);
            columns.add(List.of(new Run<>(0, height, color)));
        }
        return List.copyOf(columns);
    }

    /** Number of block displays needed: one per run. */
    public static int displayCount(List<? extends List<?>> columns) {
        return columns.stream().mapToInt(List::size).sum();
    }

    static void checkStripes(int width, int height, List<?> colors) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must be positive.");
        if (colors.isEmpty()) throw new IllegalArgumentException("Stripes need at least one color.");
    }
}
