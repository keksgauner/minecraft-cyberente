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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class HornSpeakerTest {

    static final List<HornTune.Note> NOTES = List.of(new HornTune.Note(12, 2));

    @Test
    void onlyPlayersWithThePackHearThePackSound() {
        HornTune withPack = new HornTune("block.note_block.bit", 1f, NOTES, "cyberente:vehicle/horn.siren");
        assertTrue(HornSpeaker.usesPackSound(withPack, true));
        assertFalse(HornSpeaker.usesPackSound(withPack, false));
    }

    @Test
    void hornsWithoutPackSoundAlwaysPlayTheNotes() {
        HornTune notesOnly = new HornTune("block.note_block.bit", 1f, NOTES);
        assertFalse(notesOnly.hasPackSound());
        assertFalse(HornSpeaker.usesPackSound(notesOnly, true));
    }

    @Test
    void louderHornsAreHeardFarther() {
        assertEquals(16.0, HornSpeaker.range(new HornTune("x", 0.5f, NOTES)));
        assertEquals(40.0, HornSpeaker.range(new HornTune("x", 2.5f, NOTES)));
    }
}
