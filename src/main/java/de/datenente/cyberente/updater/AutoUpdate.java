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
package de.datenente.cyberente.updater;

import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * What the updater does on its own (ADR-027): which targets it installs after a check without a command, and how
 * often it checks after the start. Everything else is only installed on {@code /cyberente update install}.
 *
 * @param targets target keys ({@link UpdateTarget#key()}) or {@link Updater#ALL}; empty = only per command
 * @param interval time between checks after the start; {@link Duration#ZERO} = only on start
 */
public record AutoUpdate(Set<String> targets, Duration interval) {

    /** Only checked on start, nothing installed automatically. */
    public static final AutoUpdate OFF = new AutoUpdate(Set.of(), Duration.ZERO);

    public AutoUpdate {
        targets = Set.copyOf(targets);
        if (interval.isNegative()) interval = Duration.ZERO;
    }

    /** Keys from the configuration: trimmed, lower case, blank and {@code null} entries dropped. */
    public static AutoUpdate of(Collection<String> keys, Duration interval) {
        Set<String> targets = new LinkedHashSet<>();
        for (String key : keys) {
            if (key == null || key.isBlank()) continue;
            targets.add(key.strip().toLowerCase(Locale.ROOT));
        }
        return new AutoUpdate(targets, interval);
    }

    /** True if {@code target} is installed after a check without a command. */
    public boolean includes(UpdateTarget target) {
        return includes(target.key());
    }

    boolean includes(String key) {
        return this.targets.contains(Updater.ALL) || this.targets.contains(key.toLowerCase(Locale.ROOT));
    }

    /** True if the updater checks again after the start. */
    public boolean periodic() {
        return this.interval.isPositive();
    }

    /** Configured keys that are neither a target nor {@link Updater#ALL} (typos, plugins not installed). */
    public Set<String> unknown(Collection<String> keys) {
        Set<String> unknown = new LinkedHashSet<>(this.targets);
        unknown.remove(Updater.ALL);
        unknown.removeAll(keys);
        return unknown;
    }
}
