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

import de.datenente.cyberente.configuration.PluginConfig;

/**
 * Settings of the cars from config.json ({@code vehicle}), as blocks per tick. Immutable, so the car tasks on
 * different region threads (Folia) can share it.
 *
 * @param maxSpeed top speed forward on land
 * @param maxReverseSpeed top speed backward
 * @param maxWaterSpeed top speed in water
 */
public record CarSettings(double maxSpeed, double maxReverseSpeed, double maxWaterSpeed) {

    /** The values up to 3.7.0, still the defaults: 0.6 blocks per tick ≈ 43 km/h. */
    public static final CarSettings DEFAULT = new CarSettings(0.6, 0.15, 0.08);

    /** From the km/h values in config.json. */
    public static CarSettings of(PluginConfig config) {
        return new CarSettings(
                toBlocksPerTick(config.getVehicleMaxSpeedKmh()),
                toBlocksPerTick(config.getVehicleMaxReverseSpeedKmh()),
                toBlocksPerTick(config.getVehicleMaxWaterSpeedKmh()));
    }

    static double toBlocksPerTick(double kmh) {
        return kmh / Car.BLOCKS_PER_TICK_TO_KMH;
    }
}
