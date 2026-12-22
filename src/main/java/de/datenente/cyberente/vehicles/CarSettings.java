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

import de.datenente.cyberente.configuration.VehicleConfig;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Settings of the cars from vehicle.json, as blocks per tick. Immutable, so the car tasks on
 * different region threads (Folia) can share it.
 *
 * @param maxSpeed top speed forward on land
 * @param maxReverseSpeed top speed backward
 * @param maxWaterSpeed top speed in water
 * @param modelMaxSpeeds top speed forward on land per car model
 * @param modelSpaceSpeeds the same in space worlds, only models that differ there
 * @param horns the horn sequences
 */
public record CarSettings(
        double maxSpeed,
        double maxReverseSpeed,
        double maxWaterSpeed,
        Map<String, Double> modelMaxSpeeds,
        Map<String, Double> modelSpaceSpeeds,
        Map<HornKind, HornTune> horns) {

    /** The speeds up to 3.7.0, still the defaults: 0.6 blocks per tick ≈ 43 km/h. No horns (tests). */
    public static final CarSettings DEFAULT = new CarSettings(0.6, 0.15, 0.08, Map.of(), Map.of(), Map.of());

    public CarSettings {
        modelMaxSpeeds = Map.copyOf(modelMaxSpeeds);
        modelSpaceSpeeds = Map.copyOf(modelSpaceSpeeds);
        horns = Map.copyOf(horns);
    }

    /** Top speed forward on land of a car model (blocks per tick); {@link #maxSpeed} if it has none. */
    public double maxSpeed(String model, boolean spaceWorld) {
        double normal = this.modelMaxSpeeds.getOrDefault(model, this.maxSpeed);
        return spaceWorld ? this.modelSpaceSpeeds.getOrDefault(model, normal) : normal;
    }

    /** Top speed of a car model in km/h (rounded), for the model list. */
    public long maxSpeedKmh(String model, boolean spaceWorld) {
        return Math.round(maxSpeed(model, spaceWorld) * Car.BLOCKS_PER_TICK_TO_KMH);
    }

    /** The sequence of a horn; silent if it is missing. */
    public HornTune horn(HornKind kind) {
        HornTune tune = this.horns.get(kind);
        return tune == null ? new HornTune("", 0f, List.of()) : tune;
    }

    /** From the km/h values in vehicle.json. */
    public static CarSettings of(VehicleConfig config) {
        return new CarSettings(
                toBlocksPerTick(config.getMaxSpeedKmh()),
                toBlocksPerTick(config.getMaxReverseSpeedKmh()),
                toBlocksPerTick(config.getMaxWaterSpeedKmh()),
                toBlocksPerTick(config.getModelMaxSpeedsKmh()),
                toBlocksPerTick(config.getModelSpaceSpeedsKmh()),
                Arrays.stream(HornKind.values()).collect(Collectors.toMap(kind -> kind, config::getHorn)));
    }

    static Map<String, Double> toBlocksPerTick(Map<String, Double> speedsKmh) {
        return speedsKmh.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> toBlocksPerTick(entry.getValue())));
    }

    static double toBlocksPerTick(double kmh) {
        return kmh / Car.BLOCKS_PER_TICK_TO_KMH;
    }
}
