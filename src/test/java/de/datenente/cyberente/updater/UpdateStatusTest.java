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

import static de.datenente.cyberente.updater.Candidates.strict;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class UpdateStatusTest {

    static final Installed CURRENT = Installed.plugin("3.1.0", Version.of(3, 1, 0));
    static final Candidate VERIFIED = strict("3.2.0", Candidates.sha256());
    static final Candidate UNVERIFIED = strict("3.2.0", Candidates.sha1());
    static final Candidate MAJOR = strict("4.0.0");

    static UpdateStatus checked(Installed installed, UpdateCandidates offered) {
        UpdateTarget target = new Candidates.Target(new Candidates.Fixed(offered));
        return UpdateStatus.initial(target, installed).checked(installed, offered);
    }

    static UpdateStatus.State state(Candidate compatible, Candidate major) {
        return checked(CURRENT, new UpdateCandidates(compatible, major, major)).state();
    }

    @Test
    void states() {
        assertEquals(UpdateStatus.State.INSTALLABLE, state(VERIFIED, null));
        assertEquals(UpdateStatus.State.NO_CHECKSUM, state(UNVERIFIED, null));
        assertEquals(UpdateStatus.State.MAJOR_ONLY, state(null, MAJOR));
        assertEquals(UpdateStatus.State.UP_TO_DATE, state(null, null));
        UpdateCandidates offered = new UpdateCandidates(VERIFIED, null, VERIFIED);
        assertEquals(
                UpdateStatus.State.READY,
                checked(CURRENT, offered).installed("3.2.0").state());
    }

    @Test
    void unreadableVersionIsNotComparable() {
        Installed unknown = Installed.plugin("dev", null);
        UpdateCandidates offered = new UpdateCandidates(null, null, VERIFIED);
        assertEquals(
                UpdateStatus.State.NOT_COMPARABLE, checked(unknown, offered).state());
        assertEquals("3.2.0", checked(unknown, offered).available());
    }

    @Test
    void failedCheckAndManualSource() {
        UpdateTarget target = new Candidates.Target(new Candidates.Fixed(UpdateCandidates.NONE));
        assertEquals(
                UpdateStatus.State.CHECK_FAILED,
                UpdateStatus.initial(target, CURRENT).failed().state());
        UpdateTarget manual = new Candidates.Target(new ManualSource(URI.create("https://example.org")));
        assertEquals(
                UpdateStatus.State.MANUAL, UpdateStatus.initial(manual, CURRENT).state());
    }

    static UpdateStatus missing(UpdateSource source, boolean autoUpdate, UpdateCandidates offered) {
        UpdateTarget target = new MissingPluginTarget(
                "Test",
                source,
                autoUpdate,
                null,
                Path.of("plugins"),
                new FileInstaller(Logger.getLogger("test"), new FakeHttp(), Path.of("backup")),
                true);
        Installed nothing = Installed.missing();
        return UpdateStatus.initial(target, nothing).checked(nothing, offered);
    }

    @Test
    void missingPluginsSaySo() {
        UpdateCandidates offered = new UpdateCandidates(VERIFIED, null, VERIFIED);
        UpdateSource fixed = new Candidates.Fixed(offered);
        UpdateStatus automatic = missing(fixed, true, offered);
        assertEquals(UpdateStatus.State.INSTALLABLE, automatic.state());
        assertEquals("updater.row", automatic.row().key());
        assertEquals(Installed.NOTHING, automatic.row().values().get(1));
        assertEquals(
                MessageLine.of("updater.state.missing-auto"),
                automatic.row().values().get(3));
        assertEquals(
                MessageLine.of("updater.state.missing"),
                missing(fixed, false, offered).row().values().get(3));
        // source none: only a notice
        UpdateStatus manual = missing(new ManualSource(URI.create("https://example.org")), true, UpdateCandidates.NONE);
        assertEquals(UpdateStatus.State.MANUAL, manual.state());
        assertTrue(manual.isPending());
        // compact: "missing -> version", only by hand
        assertEquals("updater.status.row-missing", manual.suggestion().key());
        assertEquals(
                MessageLine.of("updater.status.by-hand"),
                manual.suggestion().values().get(3));
        assertEquals(
                MessageLine.of("updater.state.missing-manual"),
                manual.row().values().get(2));
        // nothing on offer
        UpdateStatus none = missing(fixed, true, UpdateCandidates.NONE);
        assertFalse(none.isPending());
        assertEquals(
                MessageLine.of("updater.state.missing-none"),
                none.row().values().get(2));
    }

    @Test
    void suggestionsInstallOnClickOrSayByHand() {
        MessageLine installable =
                checked(CURRENT, new UpdateCandidates(VERIFIED, null, VERIFIED)).suggestion();
        assertEquals("updater.status.row", installable.key());
        assertEquals(List.of("Test", "3.1.0", "3.2.0"), installable.values().subList(0, 3));
        assertEquals(
                new CommandLink("/cyberente update install test", "updater.link.install"),
                installable.values().get(3));
        MessageLine hover = (MessageLine) installable.values().get(4);
        assertEquals("updater.status.row-hover", hover.key());
        assertEquals(MessageLine.of("updater.state.installable"), hover.values().get(1));
        assertEquals("test", hover.values().get(2));
        // a new major version only: by hand, the reason in the hover
        UpdateStatus major = checked(CURRENT, new UpdateCandidates(null, MAJOR, MAJOR));
        assertTrue(major.isPending());
        assertEquals(
                MessageLine.of("updater.status.by-hand"),
                major.suggestion().values().get(3));
        // installed since the start: the restart notice names it, no suggestion
        UpdateStatus ready =
                checked(CURRENT, new UpdateCandidates(VERIFIED, null, VERIFIED)).installed("3.2.0");
        assertEquals(UpdateStatus.State.READY, ready.state());
        assertFalse(ready.isPending());
    }

    @Test
    void rowsAndNotices() {
        UpdateStatus status = checked(CURRENT, new UpdateCandidates(VERIFIED, MAJOR, MAJOR));
        MessageLine row = status.row();
        assertEquals("updater.row", row.key());
        assertEquals("Test", row.values().get(0));
        assertEquals("3.1.0", row.values().get(1));
        assertEquals("3.2.0", row.values().get(2));
        assertEquals(MessageLine.of("updater.state.installable"), row.values().get(3));
        assertTrue(status.isPending());
        UpdateStatus current = checked(CURRENT, UpdateCandidates.NONE);
        assertFalse(current.isPending());
        // Up to date: no "3.1.0 -> 3.1.0"
        assertEquals("updater.row.current", current.row().key());
        assertEquals(
                MessageLine.of("updater.state.up-to-date"),
                current.row().values().get(2));
    }
}
