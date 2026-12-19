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

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** The horns of the car; the driver switches with {@code /vehicle horn}. */
public enum HornKind {
    /** Two short tones (default). */
    CLASSIC("classic", "klassisch", "vehicle.horn.classic"),
    /** A short cheerful tune. */
    MELODY("melody", "melodie", "vehicle.horn.melody"),
    /** Two alternating tones like a German emergency vehicle (Martinshorn). */
    SIREN("siren", "martinshorn", "vehicle.horn.siren"),
    /** A long, deep air horn like a truck. */
    TRUCK("truck", "lkw", "vehicle.horn.truck"),
    /** A bicycle bell. */
    BELL("bell", "klingel", "vehicle.horn.bell"),
    /** A very deep, long ship's horn. */
    BOAT("boat", "boot", "vehicle.horn.boat");

    /** Name in commands and in the player data. */
    final String id;
    /** German name in commands. */
    final String german;
    /** Message key of the display name. */
    final String messageKey;

    HornKind(String id, String german, String messageKey) {
        this.id = id;
        this.german = german;
        this.messageKey = messageKey;
    }

    public String id() {
        return this.id;
    }

    public String messageKey() {
        return this.messageKey;
    }

    /** The next horn, after the last one the first again. */
    public HornKind next() {
        HornKind[] kinds = values();
        return kinds[(ordinal() + 1) % kinds.length];
    }

    /** From an input or stored name (English or German, any case). */
    public static Optional<HornKind> parse(String input) {
        String name = input.toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(kind -> kind.id.equals(name) || kind.german.equals(name))
                .findFirst();
    }

    /** Everything {@link #parse} understands, as choices for the command tree. */
    public static List<String> inputs() {
        return Arrays.stream(values())
                .flatMap(kind -> Stream.of(kind.id, kind.german))
                .toList();
    }
}
