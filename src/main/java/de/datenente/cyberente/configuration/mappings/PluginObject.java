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
package de.datenente.cyberente.configuration.mappings;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * {@code plugins/CyberEnte/config.json}: values a server admin may change (limits, times, switches). Gson keeps the
 * defaults below for keys missing in the file; the file is saved once on start, so new keys show up. The defaults are
 * the values the plugin had built in before (3.7.0). Read on start, changes need a restart. Limits are checked in
 * {@code PluginConfig}.
 */
@Getter
@Setter
public class PluginObject {
    // Version of the file layout (PluginConfig#CONFIG_VERSION). Not to be changed by hand
    int configVersion = 0;
    // Features that can be switched off (moved here from storage.json)
    Features features = new Features();
    // /cyberente restart
    Restart restart = new Restart();
    // Flags: limits per chunk and of the designs, wave animation, size of the flag items
    Flags flags = new Flags();
    // Car (/vehicle)
    Vehicle vehicle = new Vehicle();
    // /home
    Homes homes = new Homes();
    // AFK detection
    Afk afk = new Afk();
    // /chatimage (/ci)
    ChatImage chatImage = new ChatImage();
    // /sign
    Sign sign = new Sign();
    // Throwing items into a chest
    DropChest dropChest = new DropChest();
    // /playtime top, /death top
    Stats stats = new Stats();
    // /tpa, /tpahere
    Teleport teleport = new Teleport();
    // /vanish
    Vanish vanish = new Vanish();

    /** {@code "features"}. */
    @Getter
    @Setter
    public static class Features {
        // Random reward (rabbit, lightning, particles, loot structure) after a planted chicken has grown
        boolean chickenReward = true;
        // Blocks game mode changes (except survival), game rule changes and command teleports for everyone. Off by
        // default: it breaks the creative mode in moon/mars worlds and /gm
        boolean cheatBlock = false;
        // Funny death messages below the vanilla one (or instead, see death-messages.json)
        boolean deathMessages = true;
    }

    /** {@code "restart"}. */
    @Getter
    @Setter
    public static class Restart {
        // stop (default; the host panel restarts the server) | auto (restart script from spigot.yml if it exists,
        // else stop) | restart
        String mode = "stop";
        // Countdown of /cyberente restart without a number
        int countdownSeconds = 30;
    }

    /** {@code "flags"}. */
    @Getter
    @Setter
    public static class Flags {
        // At most this many flags per chunk (no limit per player)
        int maxPerChunk = 8;
        // Designs needing more block displays are skipped when loading
        int maxDisplays = 128;
        // Ticks between two steps of the wave animation; the client interpolates in between
        int updatePeriod = 4;
        // Largest width and height of a design in flags.json, in pixels
        int maxDesignSize = 64;
        // Largest length of a flag item in blocks (/flag item <design> <length> or <length>x<height>)
        double maxLength = 8.0;
        // Largest height of a stretched flag item in blocks (<length>x<height>)
        double maxHeight = 6.0;
    }

    /** {@code "vehicle"}. */
    @Getter
    @Setter
    public static class Vehicle {
        // Top speed forward on land
        double maxSpeedKmh = 43.2;
        // Top speed backward
        double maxReverseSpeedKmh = 10.8;
        // Top speed in water
        double maxWaterSpeedKmh = 5.76;
        // The horns (space bar); the driver switches with /vehicle horn
        Horns horns = new Horns();
    }

    /** The {@code horns} object inside {@code vehicle}. */
    @Getter
    @Setter
    public static class Horns {
        // Two short tones (default horn)
        Horn classic = new Horn("minecraft:block.note_block.didgeridoo", 1.5f, new int[][] {{16, 5}, {16, 5}});
        // A short cheerful tune (La Cucaracha)
        Horn melody = new Horn(
                "minecraft:block.note_block.pling", 1.5f, new int[][] {{6, 2}, {6, 2}, {6, 2}, {11, 4}, {15, 6}});
        // German emergency siren (Martinshorn): A and D alternating twice, each tone as fast repeats
        Horn siren = new Horn("minecraft:block.note_block.bit", 2.5f, siren());
        // Long, deep truck air horn: two low tones together, held twice
        Horn truck =
                new Horn("minecraft:block.note_block.didgeridoo", 2.5f, new int[][] {{4, 0}, {8, 10}, {4, 0}, {8, 10}});
        // Bicycle bell: two quick rings
        Horn bell = new Horn("minecraft:block.note_block.bell", 1.0f, new int[][] {{18, 3}, {18, 6}});
        // Ship's horn: the lowest tone with its fifth, repeated so it sounds like one long blast
        Horn boat = new Horn("minecraft:block.note_block.didgeridoo", 3.0f, boat());

        /** Repeats of each siren tone (2 ticks each = 0.6 s per tone). */
        static final int SIREN_REPEATS = 6;

        /** Notes of the siren's low (A) and high (D) tone. */
        static final int SIREN_LOW = 15;

        static final int SIREN_HIGH = 20;

        /** Low-high cycles of the siren. */
        static final int SIREN_CYCLES = 2;

        /** Notes of the ship's horn chord: the lowest note and its fifth. */
        static final int BOAT_LOW = 0;

        static final int BOAT_FIFTH = 7;

        /** Repeats of the chord (8 ticks each = 2 s in all). */
        static final int BOAT_REPEATS = 5;

        static final int BOAT_REPEAT_TICKS = 8;

        static int[][] boat() {
            List<int[]> notes = new ArrayList<>();
            for (int i = 0; i < BOAT_REPEATS; i++) {
                notes.add(new int[] {BOAT_LOW, 0});
                notes.add(new int[] {BOAT_FIFTH, BOAT_REPEAT_TICKS});
            }
            return notes.toArray(int[][]::new);
        }

        static int[][] siren() {
            List<int[]> notes = new ArrayList<>();
            for (int cycle = 0; cycle < SIREN_CYCLES; cycle++) {
                for (int i = 0; i < SIREN_REPEATS; i++) notes.add(new int[] {SIREN_LOW, 2});
                for (int i = 0; i < SIREN_REPEATS; i++) notes.add(new int[] {SIREN_HIGH, 2});
            }
            return notes.toArray(int[][]::new);
        }
    }

    /** One horn: a sound played as a sequence of notes. */
    @Getter
    @Setter
    public static class Horn {
        // Sound key, e.g. minecraft:block.note_block.pling (note block instruments: harp, bass, bell, flute, chime,
        // guitar, xylophone, iron_xylophone, cow_bell, didgeridoo, bit, banjo, pling, basedrum, snare, hat)
        String sound;
        // 1.0 = normal; more is heard farther
        float volume;
        // note: 0-24 like a note block (12 = the sound's own pitch), ticks: time until the next note (20 = 1 s)
        List<Note> notes = new ArrayList<>();

        public Horn() {}

        Horn(String sound, float volume, int[][] notes) {
            this.sound = sound;
            this.volume = volume;
            for (int[] note : notes) this.notes.add(new Note(note[0], note[1]));
        }
    }

    /** One note of a horn. */
    @Getter
    @Setter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Note {
        int note;
        int ticks;
    }

    /** {@code "homes"}. */
    @Getter
    @Setter
    public static class Homes {
        // Homes per player
        int maxHomes = 3;
    }

    /** {@code "afk"}. */
    @Getter
    @Setter
    public static class Afk {
        // Seconds without moving until a player is AFK
        int timeoutSeconds = 300;
    }

    /** {@code "chatImage"}. */
    @Getter
    @Setter
    public static class ChatImage {
        // Waiting time between two images of a player (permission cyberente.chatimage.bypasscooldown skips it)
        int cooldownSeconds = 30;
        // Largest picture in the chat, in characters and lines
        int maxWidth = 60;
        int maxHeight = 40;
    }

    /** {@code "sign"}. */
    @Getter
    @Setter
    public static class Sign {
        // How far away (blocks) the sign for /sign may be
        int range = 5;
    }

    /** {@code "dropChest"}. */
    @Getter
    @Setter
    public static class DropChest {
        // How far away (blocks) a chest may be to throw items into it
        int range = 10;
    }

    /** {@code "stats"}. */
    @Getter
    @Setter
    public static class Stats {
        // Entries of the leaderboards (/playtime top, /death top)
        int topLimit = 10;
    }

    /** {@code "teleport"}. */
    @Getter
    @Setter
    public static class Teleport {
        // A /tpa request expires after this many seconds
        int tpaTimeoutSeconds = 60;
        // Waiting time between two requests of a player
        int tpaCooldownSeconds = 10;
        // Countdown before the teleport after accepting; moving to another block cancels it. 0 = at once
        int tpaWarmupSeconds = 3;
        // Countdown before /spawn; moving to another block cancels it. 0 = at once, OPs never wait
        int spawnWarmupSeconds = 3;
    }

    /** {@code "vanish"}. */
    @Getter
    @Setter
    public static class Vanish {
        // Vanished players pick up items
        boolean itemPickup = false;
        // Vanished players open chests, barrels and shulker boxes without animation and sound
        boolean silentContainers = true;
        // Vanished players see other vanished players glowing
        boolean glow = true;
    }
}
