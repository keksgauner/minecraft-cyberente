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

import de.datenente.cyberente.inventories.GroupSwitch.Outcome;
import java.util.UUID;
import java.util.function.LongSupplier;
import org.jspecify.annotations.Nullable;

/**
 * One online player: what is loaded, whether a switch is still waiting, and what the player was told. Used on the
 * player's thread only.
 */
final class PlayerSession {

    /** Pause between tries to load or save again. */
    static final long RETRY_MILLIS = 30_000;

    /** Pause between hints while the items are locked. */
    static final long HINT_MILLIS = 10_000;

    private final UUID player;
    private final Carrier carrier;
    private final GroupSwitch groupSwitch;
    private final LongSupplier clock;
    private final String joinGroup;

    private final PlayerSlots slots = new PlayerSlots();
    private boolean loading;
    private boolean loadFinished;
    private @Nullable String lastLeft;

    private Outcome outcome = Outcome.UNCHANGED;
    private @Nullable String triedGroup;
    private long retryAt;
    private Outcome told = Outcome.UNCHANGED;
    private long hintAt;

    /**
     * @param joinGroup group of the world the player is in now
     * @param lastWorldMissing whether the world the player logged out in is gone; then the group of unmarked items is
     *     decided after loading ({@link FirstGroup})
     */
    PlayerSession(
            UUID player,
            Carrier carrier,
            GroupSwitch groupSwitch,
            LongSupplier clock,
            String joinGroup,
            boolean lastWorldMissing) {
        this.player = player;
        this.carrier = carrier;
        this.groupSwitch = groupSwitch;
        this.clock = clock;
        this.joinGroup = joinGroup;
        if (carrier.group() == null && !lastWorldMissing) carrier.setGroup(joinGroup);
    }

    // region Loading
    /** Whether to load now. True once; {@link #loaded} must follow. */
    boolean startLoading() {
        boolean retry = this.outcome == Outcome.WAITING && this.clock.getAsLong() >= this.retryAt;
        if (this.loading || (this.loadFinished && !retry)) return false;
        this.loading = true;
        return true;
    }

    void loaded(Snapshot snapshot) {
        this.loading = false;
        this.loadFinished = true;
        this.retryAt = this.clock.getAsLong() + RETRY_MILLIS;
        this.slots.merge(snapshot);
        if (snapshot.lastLeft() != null) this.lastLeft = snapshot.lastLeft();
    }
    // endregion

    /**
     * Makes the carried items match the world.
     *
     * @param target group of the world the player is in
     * @param now try right away, also if the last try failed a moment ago
     * @return the outcome, the old one if it was not tried again
     */
    Outcome check(String target, boolean now) {
        boolean sameProblem = this.outcome.isStuck() && target.equals(this.triedGroup);
        if (!now && sameProblem && !this.isRetryDue()) return this.outcome;

        this.triedGroup = target;
        this.outcome =
                this.hasGroup() ? this.groupSwitch.run(this.player, this.slots, this.carrier, target) : Outcome.WAITING;
        if (this.outcome == Outcome.FAILED) this.retryAt = this.clock.getAsLong() + RETRY_MILLIS;
        return this.outcome;
    }

    private boolean isRetryDue() {
        return switch (this.outcome) {
            // Cheap, and the items may have been loaded in the meantime
            case WAITING -> true;
            case FAILED -> this.clock.getAsLong() >= this.retryAt;
            // Helps only after a repair and a rejoin
            default -> false;
        };
    }

    private boolean hasGroup() {
        if (this.carrier.group() != null) return true;
        if (!this.loadFinished) return false;
        // The last world is missing, else the group was set on join
        this.carrier.setGroup(FirstGroup.decide(this.joinGroup, true, this.lastLeft));
        return true;
    }

    /** Whether the carried items belong elsewhere and must not be used, dropped or mixed. */
    boolean isLocked() {
        return this.outcome.isStuck();
    }

    // region Messages
    /** Key of the message about the last {@link #check}, null if there is nothing new. */
    @Nullable String news() {
        // Loading takes only a moment, not worth a message
        if (this.outcome == Outcome.WAITING && this.loading) return null;
        Outcome before = this.told;
        if (this.outcome == before) return null;
        this.told = this.outcome;
        if (this.isLocked()) {
            this.hintAt = this.clock.getAsLong() + HINT_MILLIS;
            return problem(this.outcome);
        }
        return before.isStuck() && this.outcome == Outcome.SWITCHED ? "inventories.ready" : null;
    }

    /** Key of a reminder why the items are locked, now and then; else null. */
    @Nullable String hint() {
        long now = this.clock.getAsLong();
        if (!this.told.isStuck() || now < this.hintAt) return null;
        this.hintAt = now + HINT_MILLIS;
        return problem(this.told);
    }

    private static String problem(Outcome outcome) {
        return switch (outcome) {
            case WAITING -> "inventories.waiting";
            case UNREADABLE -> "inventories.unreadable";
            default -> "inventories.failed";
        };
    }
    // endregion
}
