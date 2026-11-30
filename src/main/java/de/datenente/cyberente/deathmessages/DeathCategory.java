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
package de.datenente.cyberente.deathmessages;

import java.util.Map;

/** Which kind of message fits a death (pure logic, no Bukkit dependency). */
public final class DeathCategory {

    /** Who caused the death. */
    public enum Killer {
        NONE,
        MOB,
        PLAYER
    }

    public static final String GENERIC = "generic";
    public static final String MOB = "mob";
    public static final String PLAYER = "player";
    public static final String SPACE = "space";

    /** Damage type key (without {@code minecraft:}) → category, for deaths by the environment. */
    static final Map<String, String> BY_DAMAGE_TYPE = Map.ofEntries(
            Map.entry("fall", "fall"),
            Map.entry("fly_into_wall", "fall"),
            Map.entry("ender_pearl", "fall"),
            Map.entry("stalagmite", "fall"),
            Map.entry("lava", "lava"),
            Map.entry("in_fire", "fire"),
            Map.entry("on_fire", "fire"),
            Map.entry("campfire", "fire"),
            Map.entry("hot_floor", "fire"),
            Map.entry("drown", "drown"),
            Map.entry("dry_out", "drown"),
            Map.entry("explosion", "explosion"),
            Map.entry("player_explosion", "explosion"),
            Map.entry("bad_respawn_point", "explosion"),
            Map.entry("fireworks", "explosion"),
            Map.entry("out_of_world", "void"),
            Map.entry("outside_border", "void"),
            Map.entry("starve", "starve"),
            Map.entry("in_wall", "suffocate"),
            Map.entry("cramming", "suffocate"),
            Map.entry("freeze", "freeze"));

    private DeathCategory() {}

    /**
     * Order: killed by a player → {@code player}; in a space world → {@code space}; the
     * environment (fall, lava …) → its category, even if a mob pushed; killed by a mob →
     * {@code mob}; anything else → {@code generic}.
     *
     * @param damageType key of the damage type, e.g. {@code fall} or {@code minecraft:fall}
     */
    public static String of(String damageType, Killer killer, boolean space) {
        if (killer == Killer.PLAYER) return PLAYER;
        if (space) return SPACE;
        String key = damageType.startsWith("minecraft:") ? damageType.substring("minecraft:".length()) : damageType;
        String environment = BY_DAMAGE_TYPE.get(key);
        if (environment != null) return environment;
        return killer == Killer.MOB ? MOB : GENERIC;
    }
}
