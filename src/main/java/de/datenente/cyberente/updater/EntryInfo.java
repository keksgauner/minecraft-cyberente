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
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * What {@code /cyberente update info <entry>} shows: the entry as in the file, what the last check found (no new
 * request) and the copies in the backup folder.
 *
 * @param settings switches and source from {@code updater.json}
 * @param installed the installed version ({@code -} if unknown or not installed)
 * @param available the version on offer at the last check ({@code -} if none or not checked)
 * @param state the state of the entry, as in the overview of {@code check}
 * @param backups the copies of its files in the backup folder
 * @param backupRetention {@code backupRetentionDays}; zero = never deleted
 * @param lastCheck when the updater checked last; {@code null} = never
 */
public record EntryInfo(
        EntrySettings settings,
        String installed,
        String available,
        MessageLine state,
        Backups.Summary backups,
        Duration backupRetention,
        @Nullable Instant lastCheck) {}
