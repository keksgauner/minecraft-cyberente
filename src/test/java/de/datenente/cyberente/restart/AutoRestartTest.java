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
package de.datenente.cyberente.restart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.restart.AutoRestart.Action;
import org.junit.jupiter.api.Test;

class AutoRestartTest {

    static final AutoRestartSettings EMPTY = new AutoRestartSettings(true, false, 300);
    static final AutoRestartSettings COUNTDOWN = new AutoRestartSettings(false, true, 120);
    static final AutoRestartSettings BOTH = new AutoRestartSettings(true, true, 120);

    @Test
    void offOrNothingPendingDoesNothing() {
        assertEquals(Action.NONE, AutoRestart.decide(AutoRestartSettings.OFF, true, 0, false));
        assertEquals(Action.NONE, AutoRestart.decide(AutoRestartSettings.OFF, true, 4, false));
        assertEquals(Action.NONE, AutoRestart.decide(EMPTY, false, 0, false));
        assertEquals(Action.NONE, AutoRestart.decide(BOTH, false, 5, false));
    }

    @Test
    void neverASecondCountdown() {
        assertEquals(Action.NONE, AutoRestart.decide(EMPTY, true, 0, true));
        assertEquals(Action.NONE, AutoRestart.decide(BOTH, true, 3, true));
    }

    @Test
    void onlyEmptyServerWaitsForNobodyOnline() {
        assertEquals(Action.RESTART_EMPTY, AutoRestart.decide(EMPTY, true, 0, false));
        assertEquals(Action.WAIT, AutoRestart.decide(EMPTY, true, 1, false));
    }

    @Test
    void onlyCountdownAlwaysAnnounces() {
        assertEquals(Action.COUNTDOWN, AutoRestart.decide(COUNTDOWN, true, 7, false));
        // without the empty-server switch an empty server gets the countdown too
        assertEquals(Action.COUNTDOWN, AutoRestart.decide(COUNTDOWN, true, 0, false));
    }

    @Test
    void bothEmptyRightAwayOtherwiseCountdown() {
        assertEquals(Action.RESTART_EMPTY, AutoRestart.decide(BOTH, true, 0, false));
        assertEquals(Action.COUNTDOWN, AutoRestart.decide(BOTH, true, 2, false));
    }

    @Test
    void settings() {
        assertFalse(AutoRestartSettings.OFF.enabled());
        assertTrue(EMPTY.enabled());
        assertTrue(COUNTDOWN.enabled());
        // out of range: the default length
        assertEquals(
                AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS,
                new AutoRestartSettings(false, true, 0).countdownSeconds());
        assertEquals(
                AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS,
                new AutoRestartSettings(false, true, 3601).countdownSeconds());
    }
}
