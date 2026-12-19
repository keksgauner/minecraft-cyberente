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

import java.util.ArrayList;
import java.util.List;

/**
 * A horn as a sequence of notes ({@code vehicle.json horns}). Pure logic: which notes start at which tick of
 * the sequence, how long it is. The car plays it tick by tick on its own region thread.
 *
 * @param sound sound key, e.g. {@code minecraft:block.note_block.pling}
 * @param volume volume (1 = normal, more = heard farther)
 * @param notes the notes in order
 * @param packSound sound key from the CyberEnte resource pack, played once instead of the notes to players who have
 *     the pack; empty = always the notes
 */
public record HornTune(String sound, float volume, List<Note> notes, String packSound) {

    /** Lowest and highest note: the 25 notes of a note block (F#3 to F#5). */
    public static final int MIN_NOTE = 0;

    public static final int MAX_NOTE = 24;

    /** Note 12 plays the sound at its own pitch. */
    static final int MIDDLE_NOTE = 12;

    static final double SEMITONES_PER_OCTAVE = 12.0;

    /** Ticks after a sequence before the horn can be used again. */
    public static final int GAP_TICKS = 5;

    /**
     * One note.
     *
     * @param note 0 to 24 like a note block (12 = the sound's own pitch)
     * @param ticks time until the next note (or the end); 1 tick = 1/20 s
     */
    public record Note(int note, int ticks) {

        /** Pitch for {@code playSound}: 0.5 to 2.0, two to the power of semitones from the middle. */
        public float pitch() {
            return (float) Math.pow(2, (this.note - MIDDLE_NOTE) / SEMITONES_PER_OCTAVE);
        }
    }

    public HornTune {
        notes = List.copyOf(notes);
    }

    /** A horn without a resource pack sound. */
    public HornTune(String sound, float volume, List<Note> notes) {
        this(sound, volume, notes, "");
    }

    /** True if players with the resource pack hear {@link #packSound} instead of the notes. */
    public boolean hasPackSound() {
        return !this.packSound.isEmpty();
    }

    /** Length of the sequence in ticks. */
    public int length() {
        return this.notes.stream().mapToInt(Note::ticks).sum();
    }

    /** Ticks until the horn may sound again: the whole sequence plus a short gap. */
    public int cooldownTicks() {
        return length() + GAP_TICKS;
    }

    /** The notes that start at {@code tick} (0 = first tick of the sequence). */
    public List<Note> notesAt(int tick) {
        List<Note> starting = new ArrayList<>();
        int start = 0;
        for (Note note : this.notes) {
            if (start == tick) starting.add(note);
            if (start > tick) break;
            start += note.ticks();
        }
        return starting;
    }
}
