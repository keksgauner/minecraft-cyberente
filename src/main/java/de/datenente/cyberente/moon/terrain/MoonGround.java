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
package de.datenente.cyberente.moon.terrain;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import org.bukkit.Material;

/** The blocks the moon itself consists of. Everything else counts as built and is never replaced. */
public final class MoonGround {

    private static final Set<Material> NATURAL = Collections.unmodifiableSet(EnumSet.of(
            Material.AIR,
            Material.CAVE_AIR,
            Material.VOID_AIR,
            Material.SNOW,
            Material.END_STONE,
            Material.SMOOTH_BASALT,
            Material.CALCITE,
            Material.TUFF,
            Material.SNOW_BLOCK,
            Material.PACKED_ICE,
            Material.ICE,
            Material.AMETHYST_BLOCK,
            Material.AMETHYST_CLUSTER,
            Material.DEEPSLATE,
            Material.DEEPSLATE_COAL_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.DEEPSLATE_REDSTONE_ORE,
            Material.DEEPSLATE_LAPIS_ORE,
            Material.DEEPSLATE_DIAMOND_ORE,
            Material.DEEPSLATE_EMERALD_ORE,
            // Meteorites
            Material.MAGMA_BLOCK,
            Material.BLACKSTONE,
            Material.BEDROCK));

    private MoonGround() {}

    public static boolean isNatural(Material type) {
        return NATURAL.contains(type);
    }

    /** The natural top of the ground, where cows can stand. */
    public static boolean isSurface(Material type) {
        for (MoonBiome biome : MoonBiome.values()) {
            if (biome.surface() == type) return true;
        }
        return false;
    }
}
