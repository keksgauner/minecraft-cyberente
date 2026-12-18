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

import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * What the updater knows about one target after its last check, and which messages follow from it.
 *
 * @param installed what was installed at the check
 * @param candidates what the source offered at the last successful check
 * @param verifiable the compatible version has the checksums the target needs (computed on the async check,
 *     because the resource pack reads files for it)
 * @param ready the version installed since the start (waiting for a restart or already active), if any
 * @param checkFailed true if the last check failed (then {@code candidates} are the ones from before)
 */
public record UpdateStatus(
        UpdateTarget target,
        Installed installed,
        UpdateCandidates candidates,
        boolean verifiable,
        @Nullable String ready,
        boolean checkFailed) {

    /** Shown when there is no version to name. */
    static final String NONE = "-";

    /** The state of a target in the overview, each with its message key. */
    public enum State {
        NOT_CHECKED("updater.state.not-checked"),
        CHECK_FAILED("updater.state.check-failed"),
        MANUAL("updater.state.manual"),
        UP_TO_DATE("updater.state.up-to-date"),
        READY("updater.state.ready"),
        INSTALLABLE("updater.state.installable"),
        NO_CHECKSUM("updater.state.no-checksum"),
        MAJOR_ONLY("updater.state.major"),
        NOT_COMPARABLE("updater.state.not-comparable");

        final String key;

        State(String key) {
            this.key = key;
        }

        /** True if OPs get a notice for it (something new is there or waits for a restart). */
        public boolean isNotice() {
            return this != NOT_CHECKED && this != CHECK_FAILED && this != MANUAL && this != UP_TO_DATE;
        }
    }

    public static UpdateStatus initial(UpdateTarget target, Installed installed) {
        return new UpdateStatus(target, installed, UpdateCandidates.NONE, false, null, false);
    }

    /** After a successful check. May read files (resource pack), so async only. */
    public UpdateStatus checked(Installed now, UpdateCandidates offered) {
        Candidate compatible = offered.compatible();
        boolean canVerify = compatible != null && this.target.verifiable(compatible);
        return new UpdateStatus(this.target, now, offered, canVerify, this.ready, false);
    }

    /** The same status for a rebuilt target (a change by command); checks the checksums again. May read files. */
    public UpdateStatus forTarget(UpdateTarget rebuilt) {
        Candidate compatible = this.candidates.compatible();
        boolean canVerify = compatible != null && rebuilt.verifiable(compatible);
        return new UpdateStatus(rebuilt, this.installed, this.candidates, canVerify, this.ready, this.checkFailed);
    }

    public UpdateStatus failed() {
        return new UpdateStatus(this.target, this.installed, this.candidates, this.verifiable, this.ready, true);
    }

    public UpdateStatus installed(String version) {
        return new UpdateStatus(
                this.target, this.installed, this.candidates, this.verifiable, version, this.checkFailed);
    }

    public State state() {
        if (!this.target.source().automatic()) return State.MANUAL;
        if (this.checkFailed && this.candidates.equals(UpdateCandidates.NONE)) return State.CHECK_FAILED;
        Candidate compatible = this.candidates.compatible();
        if (compatible != null) {
            if (compatible.versionText().equals(this.ready)) return State.READY;
            if (!this.verifiable) return State.NO_CHECKSUM;
            return State.INSTALLABLE;
        }
        if (this.candidates.major() != null) return State.MAJOR_ONLY;
        Candidate newest = this.candidates.newest();
        if (this.installed.compatibleMajor() == null
                && newest != null
                && !newest.versionText().equals(this.installed.text())) {
            return State.NOT_COMPARABLE;
        }
        return State.UP_TO_DATE;
    }

    /** The version shown as "available": the compatible one, else a new major one, else the newest one. */
    public String available() {
        return offered().map(Candidate::versionText).orElse(NONE);
    }

    Optional<Candidate> offered() {
        if (this.candidates.compatible() != null) return Optional.of(this.candidates.compatible());
        if (this.candidates.major() != null) return Optional.of(this.candidates.major());
        return Optional.ofNullable(this.candidates.newest());
    }

    /**
     * The message key of the state. A missing plugin ({@code installMissing}) says so: "will be installed" (with
     * {@code autoUpdate}), "installable", "install by hand" (source {@code none}) or "no version found".
     */
    String stateKey() {
        State state = state();
        if (!this.target.missing()) return state.key;
        return switch (state) {
            case INSTALLABLE -> this.target.autoUpdate() ? "updater.state.missing-auto" : "updater.state.missing";
            case MANUAL -> "updater.state.missing-manual";
            case UP_TO_DATE -> "updater.state.missing-none";
            default -> state.key;
        };
    }

    /** True if OPs get a notice; a missing plugin with source {@code none} too (it can only be installed by hand). */
    boolean isNotice() {
        State state = state();
        return state.isNotice() || (this.target.missing() && state == State.MANUAL);
    }

    /**
     * One row of {@code /cyberente update check}: target, installed version, the version on offer (only if there
     * is a newer one), state and source.
     */
    public MessageLine row() {
        String name = this.target.name();
        String source = this.target.source().describe();
        MessageLine state = MessageLine.of(stateKey());
        if (!state().isNotice())
            return MessageLine.of("updater.row.current", name, this.installed.text(), state, source);
        return MessageLine.of("updater.row", name, this.installed.text(), available(), state, source);
    }

    /**
     * True if the compact output shows it as a suggestion: something to install or to do by hand. Installed ones
     * ({@link State#READY}) are left out, the restart notice names them.
     */
    boolean isPending() {
        return isNotice() && state() != State.READY;
    }

    /**
     * One line of the compact output: name, installed version, the version on offer and a click on
     * {@code install} (or "by hand"); source, full state and the info command in the hover.
     */
    MessageLine suggestion() {
        String key = this.target.key();
        MessageLine details = MessageLine.of(
                "updater.status.row-hover", this.target.source().describe(), MessageLine.of(stateKey()), key);
        Object action =
                state() == State.INSTALLABLE ? CommandLink.install(key) : MessageLine.of("updater.status.by-hand");
        return MessageLine.of(
                this.target.missing() ? "updater.status.row-missing" : "updater.status.row",
                this.target.name(),
                this.installed.text(),
                available(),
                action,
                details);
    }
}
