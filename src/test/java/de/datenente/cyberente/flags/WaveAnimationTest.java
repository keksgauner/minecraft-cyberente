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

import java.time.LocalDateTime;
import java.util.UUID;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

class WaveAnimationTest {

    static FlagData flag(float yaw) {
        return new FlagData(
                UUID.randomUUID(),
                "world",
                0,
                64,
                0,
                yaw,
                "de",
                0.2,
                0.2,
                FlagMount.POST,
                UUID.randomUUID(),
                "Ente",
                LocalDateTime.now());
    }

    @Test
    void columnsKeepTheirLength() {
        double[] angles = WaveAnimation.angles(15, 0.2, 1.7, 0.3, WaveAnimation.STORM);
        double[][] chain = WaveAnimation.chain(0.4, angles, 0.2);
        for (int i = 0; i < angles.length; i++) {
            double dx = chain[i + 1][0] - chain[i][0];
            double dz = chain[i + 1][1] - chain[i][1];
            assertEquals(0.2, Math.hypot(dx, dz), 1e-9);
        }
    }

    @Test
    void anglesStayWithinTheAmplitude() {
        for (double t = 0; t < 10; t += 0.2) {
            for (double angle : WaveAnimation.angles(15, 0.2, t, 0, WaveAnimation.RAIN)) {
                assertTrue(Math.abs(angle) <= WaveAnimation.RAIN.amplitude() + 1e-9);
            }
        }
    }

    @Test
    void restingFlagIsStraight() {
        double[][] chain = WaveAnimation.chain(0, new double[15], 0.2);
        assertEquals(WaveAnimation.MAST_OFFSET + 3.0, chain[15][0], 1e-9);
        assertEquals(0, chain[15][1], 1e-9);
    }

    @Test
    void chainStartsAtTheMountOffset() {
        double[][] chain = WaveAnimation.chain(0, new double[15], 0.2, FlagMount.WALL.offset());
        assertEquals(FlagMount.WALL.offset(), chain[0][0], 1e-9);
        assertEquals(FlagMount.WALL.offset() + 3.0, chain[15][0], 1e-9);
        assertEquals(WaveAnimation.MAST_OFFSET, WaveAnimation.chain(0, new double[1], 0.2)[0][0], 1e-9);
    }

    @Test
    void weatherPicksTheWind() {
        assertEquals(WaveAnimation.CALM, WaveAnimation.wind(false, false));
        assertEquals(WaveAnimation.RAIN, WaveAnimation.wind(true, false));
        assertEquals(WaveAnimation.STORM, WaveAnimation.wind(true, true));
    }

    @Test
    void baseAngleMatchesTheYaw() {
        // yaw 0 = south (+Z): rotateY(base) turns +X into (cos base, -sin base) = (0, 1)
        double south = flag(0).baseAngle();
        assertEquals(0, Math.cos(south), 1e-9);
        assertEquals(1, -Math.sin(south), 1e-9);
        // yaw 90 = west (-X)
        double west = flag(90).baseAngle();
        assertEquals(-1, Math.cos(west), 1e-9);
        assertEquals(0, -Math.sin(west), 1e-9);
        assertEquals(BlockFace.EAST, flag(270).direction());
    }

    @Test
    void flagHangsRightOfThePlayer() {
        // Looking south (yaw 0), the right hand points west (yaw 90)
        assertEquals(90f, FlagData.yawFor(0f, false));
        assertEquals(270f, FlagData.yawFor(0f, true));
        // Snapped to the four directions
        assertEquals(180f, FlagData.yawFor(100f, false));
        assertEquals(0f, FlagData.yawFor(-80f, false));
    }
}
