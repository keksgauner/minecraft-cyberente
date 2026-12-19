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
package de.datenente.cyberente.listeners.chicken;

import java.util.List;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.jspecify.annotations.Nullable;

/**
 * The look and sound of one chicken summon. Every summon picks one at random, never the same as the one before, so
 * the summons alternate.
 *
 * @param spiral the two particles of each spiral strand
 * @param strands number of spiral strands around the chicken
 * @param spin turning direction of the chicken and the spiral: 1 or -1
 * @param motion how the chicken rises
 * @param inflow particles flying into the chicken, more and more towards the end (null: none)
 * @param tick sound every second, rising in pitch
 * @param halfway sound half way through
 * @param burst particles of the burst at the end
 * @param finish sound of the burst
 */
public record SummonStyle(
        List<Particle> spiral,
        int strands,
        int spin,
        SummonMotion motion,
        @Nullable Particle inflow,
        Sound tick,
        Sound halfway,
        List<Particle> burst,
        Sound finish) {

    /** All styles; the first one is the summon up to 3.9.5. */
    public static List<SummonStyle> all() {
        return List.of(
                // Magic: violet spiral and enchanting letters
                new SummonStyle(
                        List.of(Particle.WITCH, Particle.END_ROD),
                        2,
                        1,
                        SummonMotion.RISE,
                        Particle.ENCHANT,
                        Sound.BLOCK_AMETHYST_BLOCK_CHIME,
                        Sound.ENTITY_EVOKER_PREPARE_SUMMON,
                        List.of(Particle.TOTEM_OF_UNDYING, Particle.CLOUD, Particle.END_ROD),
                        Sound.ENTITY_EVOKER_CAST_SPELL),
                // Fire: three flame strands turning the other way, crackling
                new SummonStyle(
                        List.of(Particle.FLAME, Particle.SMALL_FLAME),
                        3,
                        -1,
                        SummonMotion.WOBBLE,
                        Particle.LAVA,
                        Sound.BLOCK_FIRE_AMBIENT,
                        Sound.ITEM_FIRECHARGE_USE,
                        List.of(Particle.FLAME, Particle.LAVA, Particle.POOF),
                        Sound.ENTITY_BLAZE_SHOOT),
                // Nature: green sparks and blossoms, bouncing up
                new SummonStyle(
                        List.of(Particle.HAPPY_VILLAGER, Particle.CHERRY_LEAVES),
                        2,
                        -1,
                        SummonMotion.BOUNCE,
                        Particle.COMPOSTER,
                        Sound.BLOCK_NOTE_BLOCK_CHIME,
                        Sound.BLOCK_AZALEA_LEAVES_PLACE,
                        List.of(Particle.HAPPY_VILLAGER, Particle.COMPOSTER, Particle.CHERRY_LEAVES),
                        Sound.ENTITY_PLAYER_LEVELUP),
                // Frost: four snow strands
                new SummonStyle(
                        List.of(Particle.SNOWFLAKE, Particle.ITEM_SNOWBALL),
                        4,
                        1,
                        SummonMotion.RISE,
                        Particle.SNOWFLAKE,
                        Sound.BLOCK_AMETHYST_BLOCK_RESONATE,
                        Sound.ENTITY_PLAYER_HURT_FREEZE,
                        List.of(Particle.SNOWFLAKE, Particle.CLOUD, Particle.ITEM_SNOWBALL),
                        Sound.BLOCK_POWDER_SNOW_BREAK),
                // Party: notes and fireworks, bouncing up
                new SummonStyle(
                        List.of(Particle.NOTE, Particle.FIREWORK),
                        3,
                        1,
                        SummonMotion.BOUNCE,
                        null,
                        Sound.BLOCK_NOTE_BLOCK_BELL,
                        Sound.ENTITY_FIREWORK_ROCKET_LAUNCH,
                        List.of(Particle.FIREWORK, Particle.TOTEM_OF_UNDYING, Particle.NOTE),
                        Sound.ENTITY_FIREWORK_ROCKET_TWINKLE),
                // Soul: blue flames and portal swirl, wobbling up
                new SummonStyle(
                        List.of(Particle.SOUL_FIRE_FLAME, Particle.PORTAL),
                        2,
                        -1,
                        SummonMotion.WOBBLE,
                        Particle.REVERSE_PORTAL,
                        Sound.BLOCK_RESPAWN_ANCHOR_CHARGE,
                        Sound.ENTITY_ENDERMAN_TELEPORT,
                        List.of(Particle.REVERSE_PORTAL, Particle.SOUL, Particle.SOUL_FIRE_FLAME),
                        Sound.BLOCK_END_PORTAL_FRAME_FILL));
    }
}
