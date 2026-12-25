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

import java.util.List;
import org.bukkit.util.noise.SimplexOctaveGenerator;

/**
 * Height and biome of the moon's ground, only from the seed. Biomes fade into each other, so there are no steps between
 * them. Around the origin the ground is calm highland, a good place for the station.
 */
public final class MoonTerrain {

    /** The edge of a crater is up to this share further in or out. */
    static final double WOBBLE = 0.1;

    /** Highest and lowest ground; far more than the hills need, only for stacked craters. */
    static final int MIN_HEIGHT = 30;

    static final int MAX_HEIGHT = 200;

    /** Craters lower the ground by at least this much where ice collects. */
    static final double ICE_LAKE_DEPTH = 5;

    /** Full calm up to the first distance from the origin, none from the second. */
    private static final double CALM_START = 90;

    private static final double CALM_END = 260;

    /** The edge of the calm area moves in and out by this much, so it is no circle. */
    private static final double CALM_WOBBLE = 60;

    private static final double CALM_HILLS = 0.25;

    // region Noises
    private static final double HILL_SCALE = 0.005;
    private static final double DETAIL_SCALE = 0.025;
    private static final double BIOME_SCALE = 0.0014;

    private final SimplexOctaveGenerator hills;
    private final SimplexOctaveGenerator detail;
    private final SimplexOctaveGenerator mare;
    private final SimplexOctaveGenerator ice;
    private final SimplexOctaveGenerator crystal;
    // endregion

    private final CraterField craters;

    // region Shapes of the biomes
    /**
     * The ground of a biome without craters.
     *
     * @param base mean height
     * @param hills height of the wide hills
     * @param rough height of the small bumps
     * @param ridged bumps only upwards: sharp ridges instead of soft waves
     */
    private record Relief(double base, double hills, double rough, boolean ridged) {

        double height(double hill, double bump) {
            return this.base + hill * this.hills + (this.ridged ? Math.abs(bump) : bump) * this.rough;
        }
    }

    private static final Relief HIGHLANDS_RELIEF = new Relief(90, 26, 5, false);
    private static final Relief CRYSTAL_RELIEF = new Relief(90, 18, 16, true);
    private static final Relief MARE_RELIEF = new Relief(74, 4, 1.5, false);
    private static final Relief ICE_RELIEF = new Relief(86, 14, 4, false);

    /** A biome starts where its noise reaches {@code from} and is at full strength at {@code to}. */
    private record Band(double from, double to) {

        double strength(double noise) {
            return smoothstep(this.from, this.to, noise);
        }
    }

    private static final Band CRYSTAL_BAND = new Band(0.22, 0.38);
    private static final Band MARE_BAND = new Band(0.12, 0.3);
    private static final Band ICE_BAND = new Band(0.28, 0.44);

    /** A place belongs to the biome that is stronger than this. */
    private static final double DOMINANT = 0.5;
    // endregion

    public MoonTerrain(long seed) {
        this.hills = noise(seed, 4, HILL_SCALE);
        this.detail = noise(seed + 1, 3, DETAIL_SCALE);
        this.mare = noise(seed + 2, 2, BIOME_SCALE);
        this.ice = noise(seed + 3, 2, BIOME_SCALE);
        this.crystal = noise(seed + 4, 2, BIOME_SCALE);
        this.craters = new CraterField(seed, (x, z) -> biome(x, z).craterFactor());
    }

    private static SimplexOctaveGenerator noise(long seed, int octaves, double scale) {
        SimplexOctaveGenerator noise = new SimplexOctaveGenerator(seed, octaves);
        noise.setScale(scale);
        return noise;
    }

    private static double sample(SimplexOctaveGenerator noise, int x, int z) {
        return noise.noise(x, z, 2, 0.5, true);
    }

    // region Biomes
    /** How strong each biome is here (0 to 1); later ones cover earlier ones, below all are the highlands. */
    private record Weights(double crystal, double mare, double ice) {}

    private Weights weights(int x, int z) {
        double wild = wildness(x, z);
        return new Weights(
                wild * CRYSTAL_BAND.strength(sample(this.crystal, x, z)),
                wild * MARE_BAND.strength(sample(this.mare, x, z)),
                wild * ICE_BAND.strength(sample(this.ice, x, z)));
    }

    /** 0 around the origin, 1 further out. */
    private double wildness(int x, int z) {
        return smoothstep(CALM_START, CALM_END, Math.hypot(x, z) + sample(this.hills, x, z) * CALM_WOBBLE);
    }

    static double smoothstep(double from, double to, double value) {
        double t = Math.clamp((value - from) / (to - from), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    public MoonBiome biome(int x, int z) {
        return biome(weights(x, z));
    }

    private static MoonBiome biome(Weights weights) {
        if (weights.ice() > DOMINANT) return MoonBiome.ICE;
        if (weights.mare() > DOMINANT) return MoonBiome.MARE;
        if (weights.crystal() > DOMINANT) return MoonBiome.CRYSTAL;
        return MoonBiome.HIGHLANDS;
    }
    // endregion

    // region Ground
    /**
     * The ground at one place.
     *
     * @param height the first air block above the ground
     * @param iceLake ice at the bottom of a crater
     */
    public record Column(int height, MoonBiome biome, boolean iceLake) {}

    /** The ground of a chunk, index {@code x * 16 + z}. */
    public Column[] chunk(int chunkX, int chunkZ) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        List<Crater> near = this.craters.in(minX, minZ, minX + 15, minZ + 15);
        Column[] columns = new Column[16 * 16];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                columns[x * 16 + z] = column(minX + x, minZ + z, near);
            }
        }
        return columns;
    }

    public Column column(int x, int z) {
        return column(x, z, this.craters.in(x, z, x, z));
    }

    private Column column(int x, int z, List<Crater> near) {
        double hill = sample(this.hills, x, z);
        double rough = sample(this.detail, x, z);
        Weights weights = weights(x, z);

        double calm = CALM_HILLS + (1 - CALM_HILLS) * wildness(x, z);
        double height = HIGHLANDS_RELIEF.height(hill * calm, rough);
        height = lerp(height, CRYSTAL_RELIEF.height(hill, rough), weights.crystal());
        height = lerp(height, MARE_RELIEF.height(hill, rough), weights.mare());
        height = lerp(height, ICE_RELIEF.height(hill, rough), weights.ice());

        double crater = 0;
        for (Crater each : near) crater += each.change(x, z, rough * WOBBLE);
        MoonBiome biome = biome(weights);
        int ground = (int) Math.clamp(Math.round(height + crater), MIN_HEIGHT, MAX_HEIGHT);
        return new Column(ground, biome, biome == MoonBiome.ICE && crater < -ICE_LAKE_DEPTH);
    }

    private static double lerp(double from, double to, double share) {
        return from + (to - from) * share;
    }
    // endregion
}
