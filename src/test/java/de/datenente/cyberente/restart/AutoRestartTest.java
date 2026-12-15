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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.restart.AutoRestart.Action;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class AutoRestartTest {

    static final AutoRestartSettings EMPTY = new AutoRestartSettings(true, false, 180, 60);
    static final AutoRestartSettings COUNTDOWN = new AutoRestartSettings(false, true, 120);
    static final AutoRestartSettings BOTH = new AutoRestartSettings(true, true, 120, 60);

    @Test
    void offOrNothingPendingDoesNothing() {
        assertEquals(Action.NONE, AutoRestart.decide(AutoRestartSettings.OFF, true, 0, 99, false));
        assertEquals(Action.NONE, AutoRestart.decide(AutoRestartSettings.OFF, true, 4, 0, false));
        assertEquals(Action.NONE, AutoRestart.decide(EMPTY, false, 0, 99, false));
        assertEquals(Action.NONE, AutoRestart.decide(BOTH, false, 5, 0, false));
    }

    @Test
    void neverASecondCountdown() {
        assertEquals(Action.NONE, AutoRestart.decide(EMPTY, true, 0, 99, true));
        assertEquals(Action.NONE, AutoRestart.decide(BOTH, true, 3, 0, true));
    }

    @Test
    void emptyServerWaitsForTheEmptyDelay() {
        assertEquals(Action.EMPTY_DELAY, AutoRestart.decide(EMPTY, true, 0, 0, false));
        assertEquals(Action.EMPTY_DELAY, AutoRestart.decide(EMPTY, true, 0, 59, false));
        assertEquals(Action.RESTART_EMPTY, AutoRestart.decide(EMPTY, true, 0, 60, false));
        assertEquals(Action.WAIT, AutoRestart.decide(EMPTY, true, 1, 0, false));
        // 0 = right away
        assertEquals(
                Action.RESTART_EMPTY,
                AutoRestart.decide(new AutoRestartSettings(true, false, 180, 0), true, 0, 0, false));
    }

    @Test
    void onlyCountdownAlwaysAnnounces() {
        assertEquals(Action.COUNTDOWN, AutoRestart.decide(COUNTDOWN, true, 7, 0, false));
        // without the empty-server switch an empty server gets the countdown too
        assertEquals(Action.COUNTDOWN, AutoRestart.decide(COUNTDOWN, true, 0, 0, false));
    }

    @Test
    void bothEmptyAfterTheDelayOtherwiseCountdown() {
        assertEquals(Action.EMPTY_DELAY, AutoRestart.decide(BOTH, true, 0, 10, false));
        assertEquals(Action.RESTART_EMPTY, AutoRestart.decide(BOTH, true, 0, 60, false));
        assertEquals(Action.COUNTDOWN, AutoRestart.decide(BOTH, true, 2, 10, false));
    }

    @Test
    void settings() {
        assertFalse(AutoRestartSettings.OFF.enabled());
        assertTrue(EMPTY.enabled());
        assertTrue(COUNTDOWN.enabled());
        assertEquals(180, AutoRestartSettings.OFF.countdownSeconds());
        assertEquals(60, AutoRestartSettings.OFF.emptyDelaySeconds());
        // out of range: the default length
        assertEquals(
                AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS,
                new AutoRestartSettings(false, true, 0).countdownSeconds());
        assertEquals(
                AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS,
                new AutoRestartSettings(false, true, 3601).countdownSeconds());
        assertEquals(
                AutoRestartSettings.DEFAULT_EMPTY_DELAY_SECONDS,
                new AutoRestartSettings(true, false, 180, -1).emptyDelaySeconds());
    }

    /** Runs global tasks at once and keeps the timer, so a test can tick it. */
    static TaskScheduler scheduler(AtomicReference<Consumer<TaskHandle>> timer) {
        TaskScheduler scheduler = mock(TaskScheduler.class);
        TaskHandle handle = mock(TaskHandle.class);
        when(scheduler.runGlobal(any())).thenAnswer(call -> {
            call.<Runnable>getArgument(0).run();
            return handle;
        });
        when(scheduler.runGlobalTimer(any(), anyLong(), anyLong())).thenAnswer(call -> {
            timer.set(call.getArgument(0));
            return handle;
        });
        return scheduler;
    }

    @Test
    void emptyServerRestartsOnlyAfterStayingEmpty() {
        AtomicReference<Consumer<TaskHandle>> timer = new AtomicReference<>();
        AtomicInteger players = new AtomicInteger(0);
        ServerRestart restart = mock(ServerRestart.class);
        AutoRestart auto = new AutoRestart(
                Logger.getLogger(AutoRestartTest.class.getName()),
                scheduler(timer),
                restart,
                new AutoRestartSettings(true, true, 120, 3),
                () -> List.of("ViaVersion"),
                players::get);

        auto.restartNeeded();
        for (int second = 0; second < 2; second++) timer.get().accept(null);
        verify(restart, never()).startAutomatically(anyInt(), any());
        // a player joins within the delay: the countdown instead
        players.set(1);
        timer.get().accept(null);
        verify(restart).startAutomatically(120, List.of("ViaVersion"));
    }

    @Test
    void emptyServerAfterTheDelay() {
        AtomicReference<Consumer<TaskHandle>> timer = new AtomicReference<>();
        ServerRestart restart = mock(ServerRestart.class);
        AutoRestart auto = new AutoRestart(
                Logger.getLogger(AutoRestartTest.class.getName()),
                scheduler(timer),
                restart,
                new AutoRestartSettings(true, false, 120, 3),
                () -> List.of("ViaVersion"),
                () -> 0);

        auto.restartNeeded();
        timer.get().accept(null);
        timer.get().accept(null);
        verify(restart, never()).startAutomatically(anyInt(), any());
        timer.get().accept(null);
        verify(restart).startAutomatically(AutoRestart.EMPTY_SERVER_SECONDS, List.of("ViaVersion"));
    }
}
