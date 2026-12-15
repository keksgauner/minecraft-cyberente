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

import de.datenente.cyberente.restart.ServerRestart.Step;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServerRestartTest {

    @Test
    void countdownAnnouncesAndFinishes() {
        assertEquals(Step.ANNOUNCE, ServerRestart.step(60, false, true));
        assertEquals(Step.SILENT, ServerRestart.step(59, false, true));
        assertEquals(Step.ANNOUNCE, ServerRestart.step(3, true, true));
        assertEquals(Step.FINISH, ServerRestart.step(0, false, true));
        assertEquals(Step.FINISH, ServerRestart.step(0, false, false));
    }

    @Test
    void neverDuringCriticalWork() {
        // announced once, then silent until the work is done
        assertEquals(Step.WAIT_ANNOUNCE, ServerRestart.step(0, true, true));
        assertEquals(Step.WAIT, ServerRestart.step(0, true, false));
    }

    @Test
    void criticalWorkIsCounted() {
        CriticalWork work = new CriticalWork();
        assertFalse(work.isBusy());
        CriticalWork.Ticket first = work.begin("updater installation");
        CriticalWork.Ticket second = work.begin("updater installation");
        try (CriticalWork.Ticket world = work.begin("world deletion moon")) {
            assertEquals(List.of("updater installation", "world deletion moon"), work.names());
        }
        first.close();
        // closing twice does not end the other installation
        first.close();
        assertTrue(work.isBusy());
        second.close();
        assertFalse(work.isBusy());
    }
}
