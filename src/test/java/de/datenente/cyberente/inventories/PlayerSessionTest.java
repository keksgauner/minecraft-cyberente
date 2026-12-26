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
package de.datenente.cyberente.inventories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.inventories.GroupSwitch.Outcome;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** When it loads, retries and talks. */
class PlayerSessionTest {

    @TempDir
    Path folder;

    FakeServer server;

    @BeforeEach
    void setUp() {
        this.server = new FakeServer(this.folder);
        this.server.player.carry("earth");
        new DatabaseMarker(this.folder).set();
    }

    @Test
    void shortLoadingIsNotWorthAMessage() {
        this.server.join("default", false);
        assertEquals(Outcome.WAITING, this.server.enter("space"));
        assertTrue(this.server.session.isLocked());
        assertNull(this.server.session.news());
        this.server.runJobs();
        assertEquals(Outcome.SWITCHED, this.server.session.check("space", false));
        assertNull(this.server.session.news());
    }

    @Test
    void loadsAgainOnlyAfterAPauseAndOnlyIfNeeded() {
        this.server.store.down = true;
        this.server.joinLoaded("default");
        this.server.now += 2 * PlayerSession.RETRY_MILLIS;
        assertFalse(this.server.session.startLoading());

        this.server.enter("space");
        this.server.runJobs();
        assertFalse(this.server.session.startLoading());
        this.server.now += PlayerSession.RETRY_MILLIS;
        assertTrue(this.server.session.startLoading());
        assertFalse(this.server.session.startLoading());
    }

    @Test
    void failedSaveIsRetriedAfterAPause() {
        this.server.joinLoaded("default");
        this.server.player.readFails = true;
        assertEquals(Outcome.FAILED, this.server.enter("space"));
        this.server.player.readFails = false;
        assertEquals(Outcome.FAILED, this.server.session.check("space", false));
        this.server.now += PlayerSession.RETRY_MILLIS;
        assertEquals(Outcome.SWITCHED, this.server.session.check("space", false));
    }

    @Test
    void tellsOnceAndHintsNowAndThen() {
        this.server.store.down = true;
        this.server.joinLoaded("default");
        this.server.session.check("space", true);
        assertEquals("inventories.waiting", this.server.session.news());
        assertNull(this.server.session.news());
        assertNull(this.server.session.hint());
        this.server.now += PlayerSession.HINT_MILLIS;
        assertEquals("inventories.waiting", this.server.session.hint());
        assertNull(this.server.session.hint());
    }
}
