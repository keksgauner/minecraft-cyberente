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

import java.util.Arrays;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The plugin forms of {@code /tp}: {@code <ziel>}, {@code <spieler> <ziel>}, {@code <x> <y> <z> [welt]},
 * {@code <spieler> <x> <y> <z> [welt]}. Selectors ({@code @p}) and relative coordinates ({@code ~}, {@code ^}) are no
 * plugin form, {@link #vanilla} sends them to {@code minecraft:tp}.
 *
 * @param player who is teleported, null = the sender
 * @param target player to teleport to, null when coordinates are given
 * @param coordinates x, y, z, null when a target player is given
 * @param world world of the coordinates, null = the world of the teleported player
 */
public record TeleportArguments(
        @Nullable String player,
        @Nullable String target,
        double @Nullable [] coordinates,
        @Nullable String world) {

    /** Farthest coordinate (the world border of vanilla). */
    static final double MAX_COORDINATE = 30_000_000;

    /** Whether the arguments use vanilla syntax (selectors, relative or local coordinates). */
    public static boolean vanilla(String[] args) {
        return Arrays.stream(args).anyMatch(arg -> arg.startsWith("@") || arg.contains("~") || arg.contains("^"));
    }

    public static Optional<TeleportArguments> parse(String[] args) {
        return switch (args.length) {
            case 1 -> name(args[0]) ? Optional.of(new TeleportArguments(null, args[0], null, null)) : Optional.empty();
            case 2 ->
                name(args[0]) && name(args[1])
                        ? Optional.of(new TeleportArguments(args[0], args[1], null, null))
                        : Optional.empty();
            case 3 -> coordinates(args, 0).map(xyz -> new TeleportArguments(null, null, xyz, null));
            case 4 -> {
                Optional<double[]> first = coordinates(args, 0);
                if (first.isPresent() && name(args[3])) {
                    yield Optional.of(new TeleportArguments(null, null, first.get(), args[3]));
                }
                yield name(args[0])
                        ? coordinates(args, 1).map(xyz -> new TeleportArguments(args[0], null, xyz, null))
                        : Optional.empty();
            }
            case 5 ->
                name(args[0]) && name(args[4])
                        ? coordinates(args, 1).map(xyz -> new TeleportArguments(args[0], null, xyz, args[4]))
                        : Optional.empty();
            default -> Optional.empty();
        };
    }

    /** A player or world name: not empty and not a number. */
    static boolean name(String text) {
        return !text.isBlank() && number(text).isEmpty();
    }

    static Optional<double[]> coordinates(String[] args, int from) {
        double[] xyz = new double[3];
        for (int i = 0; i < 3; i++) {
            Optional<Double> value = number(args[from + i]);
            if (value.isEmpty() || Math.abs(value.get()) > MAX_COORDINATE) return Optional.empty();
            xyz[i] = value.get();
        }
        return Optional.of(xyz);
    }

    static Optional<Double> number(String text) {
        try {
            double value = Double.parseDouble(text.replace(',', '.'));
            return Double.isFinite(value) ? Optional.of(value) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }
}
