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

import java.util.List;

/**
 * Result of {@link UpdateTarget#install}.
 *
 * @param result the overall result; {@code INSTALLED} if at least one file was put in place
 * @param restartNeeded true if the change only becomes active after a server restart
 * @param notes extra messages, e.g. which part of the resource pack was skipped
 */
public record InstallOutcome(FileInstaller.Result result, boolean restartNeeded, List<MessageLine> notes) {

    public InstallOutcome {
        notes = List.copyOf(notes);
    }

    /** True if the new version is in place (now or already before). */
    public boolean done() {
        return this.result == FileInstaller.Result.INSTALLED || this.result == FileInstaller.Result.ALREADY_PRESENT;
    }
}
