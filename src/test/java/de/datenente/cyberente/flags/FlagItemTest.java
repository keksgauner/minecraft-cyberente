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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.messages.Messages;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class FlagItemTest {

    static final Messages MESSAGES = Messages.bundled(Logger.getLogger("test"));

    @Test
    void presets() {
        assertEquals(0.2, FlagItem.scale("mittel", 15, FlagItem.Limits.DEFAULT).orElseThrow(), 1e-9);
        assertEquals(0.3, FlagItem.scale("groß", 15, FlagItem.Limits.DEFAULT).orElseThrow(), 1e-9);
        assertEquals(0.3, FlagItem.scale("GROSS", 15, FlagItem.Limits.DEFAULT).orElseThrow(), 1e-9);
    }

    @Test
    void lengthInBlocks() {
        assertEquals(4.0 / 15, FlagItem.scale("4", 15, FlagItem.Limits.DEFAULT).orElseThrow(), 1e-9);
        assertEquals(
                2.5 / 10, FlagItem.scale("2,5", 10, FlagItem.Limits.DEFAULT).orElseThrow(), 1e-9);
        assertEquals(
                2.5 / 10, FlagItem.scale("2.5", 10, FlagItem.Limits.DEFAULT).orElseThrow(), 1e-9);
    }

    @Test
    void outOfRange() {
        assertTrue(FlagItem.scale("0.5", 15, FlagItem.Limits.DEFAULT).isEmpty());
        assertTrue(FlagItem.scale("9", 15, FlagItem.Limits.DEFAULT).isEmpty());
        assertTrue(FlagItem.scale("NaN", 15, FlagItem.Limits.DEFAULT).isEmpty());
        assertTrue(FlagItem.scale("riesig", 15, FlagItem.Limits.DEFAULT).isEmpty());
    }

    @Test
    void lengthTimesHeight() {
        FlagItem.Scale scale = FlagItem.size("4x2", 16, 10).orElseThrow();
        assertEquals(4.0 / 16, scale.x(), 1e-9);
        assertEquals(2.0 / 10, scale.y(), 1e-9);
        FlagItem.Scale comma = FlagItem.size("2,5\u00D71,5", 10, 6).orElseThrow();
        assertEquals(0.25, comma.x(), 1e-9);
        assertEquals(0.25, comma.y(), 1e-9);
        assertEquals(FlagItem.size("4X2", 16, 10), FlagItem.size("4 x 2", 16, 10));
    }

    @Test
    void singleValuesKeepTheAspectRatio() {
        assertEquals(FlagItem.Scale.uniform(0.2), FlagItem.size("mittel", 15, 9).orElseThrow());
        assertEquals(FlagItem.Scale.uniform(4.0 / 15), FlagItem.size("4", 15, 9).orElseThrow());
    }

    @Test
    void lengthTimesHeightOutOfRange() {
        assertTrue(FlagItem.size("9x2", 15, 9).isEmpty());
        assertTrue(FlagItem.size("4x0,2", 15, 9).isEmpty());
        assertTrue(FlagItem.size("4x7", 15, 9).isEmpty());
        assertTrue(FlagItem.size("4x2x1", 15, 9).isEmpty());
        assertTrue(FlagItem.size("x2", 15, 9).isEmpty());
        assertTrue(FlagItem.size("4xNaN", 15, 9).isEmpty());
    }

    @Test
    void limitsFromTheConfigAllowLargerFlags() {
        FlagItem.Limits limits = new FlagItem.Limits(16.0, 10.0);
        assertEquals(12.0 / 15, FlagItem.scale("12", 15, limits).orElseThrow(), 1e-9);
        assertEquals(
                new FlagItem.Scale(16.0 / 16, 9.0 / 10),
                FlagItem.size("16x9", 16, 10, limits).orElseThrow());
        assertTrue(FlagItem.size("17x2", 15, 9, limits).isEmpty());
        assertTrue(FlagItem.size("4x11", 15, 9, limits).isEmpty());
    }

    @Test
    void sizeNames() {
        assertEquals("mittel", FlagItem.sizeName(MESSAGES, 0.2, 15));
        assertEquals("4 Blöcke", FlagItem.sizeName(MESSAGES, 4.0 / 15, 15));
        assertEquals("2,5 Blöcke", FlagItem.sizeName(MESSAGES, 0.25, 10));
        assertEquals("3 \u00D7 1,8 Blöcke", FlagItem.sizeText(MESSAGES, 3, 1.8));
        assertEquals("mittel", FlagItem.sizeName(MESSAGES, 0.2, 0.2, 15, 9));
        assertEquals("4 \u00D7 2 Blöcke", FlagItem.sizeName(MESSAGES, 0.25, 0.2, 16, 10));
    }
}
