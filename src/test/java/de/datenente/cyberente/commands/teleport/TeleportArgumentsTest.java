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
package de.datenente.cyberente.commands.teleport;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TeleportArgumentsTest {

    static TeleportArguments parse(String... args) {
        return TeleportArguments.parse(args).orElseThrow();
    }

    @Test
    void toPlayer() {
        TeleportArguments arguments = parse("Ente");
        assertNull(arguments.player());
        assertEquals("Ente", arguments.target());
        assertNull(arguments.coordinates());
    }

    @Test
    void playerToPlayer() {
        TeleportArguments arguments = parse("Keks", "Ente");
        assertEquals("Keks", arguments.player());
        assertEquals("Ente", arguments.target());
    }

    @Test
    void coordinatesWithAndWithoutWorld() {
        assertArrayEquals(new double[] {1, 64, -2.5}, parse("1", "64", "-2,5").coordinates());
        TeleportArguments inWorld = parse("1", "64", "2", "moon");
        assertNull(inWorld.player());
        assertEquals("moon", inWorld.world());
        TeleportArguments other = parse("Keks", "1", "64", "2");
        assertEquals("Keks", other.player());
        assertNull(other.world());
        TeleportArguments otherInWorld = parse("Keks", "1", "64", "2", "mars");
        assertEquals("Keks", otherInWorld.player());
        assertEquals("mars", otherInWorld.world());
    }

    @Test
    void invalidForms() {
        assertTrue(TeleportArguments.parse(new String[0]).isEmpty());
        assertTrue(TeleportArguments.parse(new String[] {"1", "2"}).isEmpty());
        assertTrue(TeleportArguments.parse(new String[] {"1", "x", "3"}).isEmpty());
        assertTrue(TeleportArguments.parse(new String[] {"1", "2", "3", "4"}).isEmpty());
        assertTrue(TeleportArguments.parse(new String[] {"a", "b", "c", "d", "e", "f"})
                .isEmpty());
        assertTrue(TeleportArguments.parse(new String[] {"1", "64", "40000000"}).isEmpty());
        assertTrue(TeleportArguments.parse(new String[] {"NaN", "64", "1"}).isEmpty());
    }

    @Test
    void vanillaSyntaxGoesToMinecraftTp() {
        assertTrue(TeleportArguments.vanilla(new String[] {"@p"}));
        assertTrue(TeleportArguments.vanilla(new String[] {"Keks", "~", "~5", "~"}));
        assertTrue(TeleportArguments.vanilla(new String[] {"^", "^", "^1"}));
        assertFalse(TeleportArguments.vanilla(new String[] {"Keks", "Ente"}));
    }
}
