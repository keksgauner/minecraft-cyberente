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
package de.datenente.cyberente.configuration;

import de.datenente.cyberente.utils.configuration.JsonDocument;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * A JSON file with values a server admin may change: values outside their range are clamped and logged once per key,
 * the file keeps what was written.
 */
public abstract class BoundedConfig<T> extends JsonDocument<T> {

    /** Keys already warned about, so a clamped value is logged once and not on every read. */
    final Set<String> warned = ConcurrentHashMap.newKeySet();

    protected BoundedConfig(Logger pluginLogger, Path dataDirectory, Class<T> classOfT, String name) {
        super(pluginLogger, dataDirectory, classOfT, name);
    }

    // region Limits
    /** {@code value} clamped to {@code min..max}; a value outside is logged once per key. */
    protected int bounded(String key, int value, int min, int max) {
        int clamped = Math.clamp(value, min, max);
        if (clamped != value) warn(key, value, clamped, min, max);
        return clamped;
    }

    /** {@code value} clamped to {@code min..max}; NaN gives {@code min}. A value outside is logged once per key. */
    protected double bounded(String key, double value, double min, double max) {
        double clamped = Double.isNaN(value) ? min : Math.clamp(value, min, max);
        if (clamped != value) warn(key, value, clamped, min, max);
        return clamped;
    }

    /** Logs a problem with a value, once per key. */
    protected void warnOnce(String key, Object value, String problem) {
        if (!this.warned.add(key)) return;
        this.getPluginLogger().warning(this.getName() + ": " + key + " = " + value + " " + problem);
    }

    void warn(String key, Object value, Object clamped, Object min, Object max) {
        if (!this.warned.add(key)) return;
        this.getPluginLogger()
                .warning(this.getName() + ": " + key + " = " + value + " is outside " + min + ".." + max + ", using "
                        + clamped);
    }
    // endregion
}
