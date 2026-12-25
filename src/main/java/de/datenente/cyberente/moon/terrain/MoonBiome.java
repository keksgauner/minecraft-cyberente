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

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Biome;

/** The biomes of the moon. Look and mobs come from the datapack in {@code src/main/resources/moon-datapack}. */
public enum MoonBiome {
    /** Bright hills with many craters. */
    HIGHLANDS("moon_highlands", Material.END_STONE, Material.END_STONE, 1.0),
    /** Dark, flat plains of basalt with few craters. */
    MARE("moon_mare", Material.SMOOTH_BASALT, Material.SMOOTH_BASALT, 0.35),
    /** Cold ground with ice at the bottom of the craters. */
    ICE("moon_ice", Material.SNOW_BLOCK, Material.PACKED_ICE, 1.2),
    /** Rocks with amethyst. */
    CRYSTAL("moon_crystal", Material.CALCITE, Material.TUFF, 0.6);

    static final String NAMESPACE = "cyberente";

    private final NamespacedKey key;
    private final Material surface;
    private final Material crust;
    private final double craterFactor;

    MoonBiome(String key, Material surface, Material crust, double craterFactor) {
        this.key = new NamespacedKey(NAMESPACE, key);
        this.surface = surface;
        this.crust = crust;
        this.craterFactor = craterFactor;
    }

    public NamespacedKey key() {
        return this.key;
    }

    /** The topmost block of the ground. */
    public Material surface() {
        return this.surface;
    }

    /** The blocks between the surface and the deepslate. */
    public Material crust() {
        return this.crust;
    }

    /** How common craters are, compared to the highlands. */
    double craterFactor() {
        return this.craterFactor;
    }

    /** The registered biome; without the datapack one that is just as dark. */
    Biome biome() {
        Biome biome =
                RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(this.key);
        return biome == null ? Biome.END_BARRENS : biome;
    }
}
