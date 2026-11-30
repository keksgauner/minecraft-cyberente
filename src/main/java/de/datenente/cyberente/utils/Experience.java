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

    private Experience() {}

    /**
     * Experience points needed to reach the given level plus the given progress (0..1) of the next
     * level, using the vanilla formulas.
     */
    public static int totalExperience(int level, float progress) {
        if (level < 0) level = 0;
        double base;
        if (level <= 16) {
            base = level * level + 6.0 * level;
        } else if (level <= 31) {
            base = 2.5 * level * level - 40.5 * level + 360;
        } else {
            base = 4.5 * level * level - 162.5 * level + 2220;
        }
        int toNext;
        if (level <= 15) {
            toNext = 2 * level + 7;
        } else if (level <= 30) {
            toNext = 5 * level - 38;
        } else {
            toNext = 9 * level - 158;
        }
        float clamped = Math.max(0f, Math.min(1f, progress));
        return (int) Math.round(base + clamped * toNext);
    }
}
