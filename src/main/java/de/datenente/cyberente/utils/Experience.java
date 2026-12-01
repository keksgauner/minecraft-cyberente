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
package de.datenente.cyberente.utils;

/**
 * Vanilla experience formulas (pure math). The constants are the ones of the game, see
 * <a href="https://minecraft.wiki/w/Experience#Leveling_up">minecraft.wiki: Experience</a>.
 */
public final class Experience {

    // region Vanilla constants

    /** Last level of the first band of the total-experience formula. */
    static final int TOTAL_FIRST_BAND_MAX = 16;

    /** Last level of the second band of the total-experience formula. */
    static final int TOTAL_SECOND_BAND_MAX = 31;

    /** Last level of the first band of the next-level formula (one below the total band). */
    static final int NEXT_FIRST_BAND_MAX = TOTAL_FIRST_BAND_MAX - 1;

    /** Last level of the second band of the next-level formula (one below the total band). */
    static final int NEXT_SECOND_BAND_MAX = TOTAL_SECOND_BAND_MAX - 1;

    /** Total experience up to level 16: {@code level^2 + 6 * level}. */
    static final double[] TOTAL_LOW = {1.0, 6.0, 0.0};

    /** Total experience for levels 17 to 31: {@code 2.5 * level^2 - 40.5 * level + 360}. */
    static final double[] TOTAL_MID = {2.5, -40.5, 360.0};

    /** Total experience from level 32: {@code 4.5 * level^2 - 162.5 * level + 2220}. */
    static final double[] TOTAL_HIGH = {4.5, -162.5, 2220.0};

    /** Points to the next level up to level 15: {@code 2 * level + 7}. */
    static final int[] NEXT_LOW = {2, 7};

    /** Points to the next level for levels 16 to 30: {@code 5 * level - 38}. */
    static final int[] NEXT_MID = {5, -38};

    /** Points to the next level from level 31: {@code 9 * level - 158}. */
    static final int[] NEXT_HIGH = {9, -158};

    // endregion

    private Experience() {}

    /**
     * Experience points needed to reach the given level plus the given progress (0..1) of the next
     * level, using the vanilla formulas.
     */
    public static int totalExperience(int level, float progress) {
        int clampedLevel = Math.max(0, level);
        double base = quadratic(totalCoefficients(clampedLevel), clampedLevel);
        int[] next = nextCoefficients(clampedLevel);
        int toNext = next[0] * clampedLevel + next[1];
        float clampedProgress = Math.max(0f, Math.min(1f, progress));
        return (int) Math.round(base + clampedProgress * toNext);
    }

    static double[] totalCoefficients(int level) {
        if (level <= TOTAL_FIRST_BAND_MAX) return TOTAL_LOW;
        if (level <= TOTAL_SECOND_BAND_MAX) return TOTAL_MID;
        return TOTAL_HIGH;
    }

    static int[] nextCoefficients(int level) {
        if (level <= NEXT_FIRST_BAND_MAX) return NEXT_LOW;
        if (level <= NEXT_SECOND_BAND_MAX) return NEXT_MID;
        return NEXT_HIGH;
    }

    static double quadratic(double[] coefficients, int level) {
        return coefficients[0] * level * level + coefficients[1] * level + coefficients[2];
    }
}
