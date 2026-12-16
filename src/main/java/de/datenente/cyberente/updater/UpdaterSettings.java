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

/**
 * The switches at the top of {@code updater.json} (ADR-027). The component is {@code notifyOps}, not
 * {@code notify}: a record accessor {@code notify()} would clash with {@link Object#notify()}.
 *
 * @param enabled the updater at all (default false): off = no checks, no installations, no resource pack
 * @param notifyOps OPs get the notices (on join and while online); false = only the console
 * @param checkOnStart check on the plugin start
 * @param checkInterval time between the automatic checks; zero = no periodic check
 * @param backupRetention how long copies in the backup folder are kept (the newest of every file always stays);
 *     zero = never deleted
 */
public record UpdaterSettings(
        boolean enabled, boolean notifyOps, boolean checkOnStart, Duration checkInterval, Duration backupRetention) {

    public UpdaterSettings {
        if (checkInterval.isNegative()) checkInterval = Duration.ZERO;
        if (backupRetention.isNegative()) backupRetention = Duration.ZERO;
    }
}
