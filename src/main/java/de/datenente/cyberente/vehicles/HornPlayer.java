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
package de.datenente.cyberente.vehicles;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Plays a {@link HornTune} tick by tick. Pure state, driven by the car's tick on its region thread: while a
 * sequence plays (and a short gap after it) pressing the horn does nothing.
 */
final class HornPlayer {

    /** The sequence being played, null when the horn is quiet. */
    @Nullable HornTune playing;

    /** Tick of {@link #playing} that comes next. */
    int tick;

    /** Ticks until the horn can sound again. */
    int cooldown;

    /** Starts the sequence unless the horn is still busy; true if it starts. */
    boolean press(HornTune tune) {
        if (this.cooldown > 0 || tune.notes().isEmpty()) return false;
        this.playing = tune;
        this.tick = 0;
        this.cooldown = tune.cooldownTicks();
        return true;
    }

    /** One tick: the notes to play now (often none). Call once per tick, after {@link #press}. */
    List<HornTune.Note> next() {
        if (this.cooldown > 0) this.cooldown--;
        HornTune tune = this.playing;
        if (tune == null) return List.of();
        List<HornTune.Note> notes = tune.notesAt(this.tick);
        this.tick++;
        // Notes with 0 ticks at the end start at the length itself
        if (this.tick > tune.length()) this.playing = null;
        return notes;
    }

    boolean isPlaying() {
        return this.playing != null;
    }
}
