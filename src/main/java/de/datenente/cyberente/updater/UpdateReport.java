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

import de.datenente.cyberente.restart.AutoRestartSettings;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What the updater tells players and the console: builds the message lines for the compact status, the full list,
 * the result of an installation and the notices for OPs. Pure logic without server access; {@link UpdateOutput}
 * sends the lines.
 *
 * <p>The chat stays short: the status, the check and the notices only name the entries with something to do (one
 * line each, with a click on {@code install}); everything else is one line or in a hover. The full list comes only
 * on request ({@code /cyberente update list [page]}), in pages.
 */
final class UpdateReport {

    /** Shown when nothing is installed on its own. */
    static final String NONE = "-";

    static final long MINUTES_PER_HOUR = 60L;

    /** Entries per page of {@code /cyberente update list}. */
    static final int PAGE_SIZE = 8;

    /**
     * What one installation gave.
     *
     * @param installed name and version if it was installed (e.g. {@code Geyser 2.4.2}), else {@code null}
     * @param lines what happened, with the notes of the target
     */
    record Installation(@Nullable String installed, List<MessageLine> lines) {

        Installation {
            lines = List.copyOf(lines);
        }
    }

    private UpdateReport() {}

    // region Compact status
    /**
     * {@code /cyberente update} and the answer to {@code check}: the entries with something to do (header and one
     * line each) or one line "everything up to date" with the count; the plan is in the hover.
     *
     * @param plan the lines from {@link #plan}
     */
    static List<MessageLine> status(List<UpdateStatus> statuses, MessageLine.Joined plan) {
        List<MessageLine> pending = pending(statuses, plan);
        if (!pending.isEmpty()) return pending;
        return List.of(MessageLine.of("updater.status.all-current", statuses.size(), plan, listLink()));
    }

    /**
     * Header and one suggestion per entry with something to do ({@link UpdateStatus#isPending()}); empty if there is
     * none. The header installs everything installable on click.
     */
    static List<MessageLine> pending(List<UpdateStatus> statuses, MessageLine.Joined plan) {
        List<UpdateStatus> pending =
                statuses.stream().filter(UpdateStatus::isPending).toList();
        if (pending.isEmpty()) return List.of();
        boolean installable = pending.stream().anyMatch(status -> status.state() == UpdateStatus.State.INSTALLABLE);
        List<MessageLine> lines = new ArrayList<>();
        lines.add(
                installable
                        ? MessageLine.of(
                                "updater.status.header", pending.size(), plan, CommandLink.installAll(), listLink())
                        : MessageLine.of("updater.status.header-by-hand", pending.size(), plan, listLink()));
        for (UpdateStatus status : pending) lines.add(status.suggestion());
        return lines;
    }

    /** No check since the start: one line with a click on {@code check}. */
    static MessageLine notChecked() {
        return MessageLine.of("updater.status.not-checked", CommandLink.check());
    }

    /**
     * The hover with the plan: what is installed on its own, when the updater checks and whether it restarts.
     *
     * @param automatic the targets with {@code autoUpdate}, as {@link UpdateTarget#autoUpdateText()}
     * @param autoRestart the line from {@link #autoRestart}
     */
    static MessageLine.Joined plan(
            List<String> automatic, boolean checkOnStart, Duration checkInterval, MessageLine autoRestart) {
        return MessageLine.Joined.of(
                MessageLine.of("updater.auto", automatic.isEmpty() ? NONE : String.join(", ", automatic)),
                schedule(checkOnStart, checkInterval),
                autoRestart);
    }

    static CommandLink listLink() {
        return CommandLink.list(1, "updater.link.list");
    }

    /** When the updater checks on its own. */
    static MessageLine schedule(boolean checkOnStart, Duration checkInterval) {
        boolean periodic = checkInterval.isPositive();
        if (checkOnStart && periodic) {
            return MessageLine.of("updater.schedule.start-and-interval", intervalText(checkInterval));
        }
        if (checkOnStart) return MessageLine.of("updater.schedule.start");
        if (periodic) return MessageLine.of("updater.schedule.interval", intervalText(checkInterval));
        return MessageLine.of("updater.schedule.off");
    }

    /** Whether and when the server restarts on its own after automatic installations. */
    static MessageLine autoRestart(AutoRestartSettings settings) {
        if (settings.emptyServer() && settings.countdown()) {
            return MessageLine.of(
                    "updater.auto-restart.both", settings.emptyDelaySeconds(), settings.countdownSeconds());
        }
        if (settings.emptyServer()) return MessageLine.of("updater.auto-restart.empty", settings.emptyDelaySeconds());
        if (settings.countdown()) return MessageLine.of("updater.auto-restart.countdown", settings.countdownSeconds());
        return MessageLine.of("updater.auto-restart.off");
    }

    /** {@code 8 h}, {@code 90 min}. */
    static String intervalText(Duration interval) {
        long minutes = interval.toMinutes();
        return minutes % MINUTES_PER_HOUR == 0 ? minutes / MINUTES_PER_HOUR + " h" : minutes + " min";
    }

    // endregion

    // region /cyberente update list
    /** Number of pages for {@code count} entries, at least one. */
    static int pages(int count) {
        return Math.max(1, (count + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    /**
     * One page of the full list: header with the plan in the hover, one row per entry (with extra lines such as the
     * resource pack's SHA-1) and, with more than one page, a line to turn the pages. A page beyond the last one shows
     * the last one.
     *
     * @param page counted from 1
     */
    static List<MessageLine> page(List<UpdateStatus> statuses, int page, MessageLine.Joined plan) {
        if (statuses.isEmpty()) return List.of(notChecked());
        int pages = pages(statuses.size());
        int shown = Math.clamp(page, 1, pages);
        List<MessageLine> lines = new ArrayList<>();
        lines.add(MessageLine.of("updater.list.header", shown, pages, plan));
        int from = (shown - 1) * PAGE_SIZE;
        for (UpdateStatus status : statuses.subList(from, Math.min(from + PAGE_SIZE, statuses.size()))) {
            lines.add(status.row());
            lines.addAll(status.target().details(status.candidates()));
        }
        if (pages > 1) {
            lines.add(MessageLine.of(
                    "updater.list.nav",
                    shown > 1 ? CommandLink.list(shown - 1, "updater.link.previous") : "",
                    shown,
                    pages,
                    shown < pages ? CommandLink.list(shown + 1, "updater.link.next") : ""));
        }
        return lines;
    }
    // endregion

    // region /cyberente update install
    /**
     * Why a target that was just checked is not installed; empty if there is nothing to say. With {@code quiet}
     * ({@code install all}) targets that are simply up to date or manual stay silent.
     */
    static List<MessageLine> notInstalled(UpdateStatus status, boolean quiet) {
        String name = status.target().name();
        String available = status.available();
        if (status.target().missing()) {
            // Not on the server: by hand (source none) is said even for "all", no version only when asked for it
            if (status.state() == UpdateStatus.State.MANUAL) {
                return List.of(MessageLine.of("updater.install.missing-manual", name));
            }
            if (status.state() == UpdateStatus.State.UP_TO_DATE) {
                return quiet ? List.of() : List.of(MessageLine.of("updater.install.missing-none", name));
            }
        }
        return switch (status.state()) {
            case INSTALLABLE -> List.of();
            case CHECK_FAILED -> List.of(MessageLine.of("updater.install.check-failed", name));
            case READY -> List.of(MessageLine.of("updater.install.already", name, available));
            case NO_CHECKSUM -> List.of(MessageLine.of("updater.install.no-checksum", name, available));
            case MAJOR_ONLY, NOT_COMPARABLE -> List.of(MessageLine.of("updater.install.manual", name, available));
            case MANUAL -> quiet ? List.of() : List.of(MessageLine.of("updater.install.manual-source", name));
            case UP_TO_DATE, NOT_CHECKED ->
                quiet
                        ? List.of()
                        : List.of(MessageLine.of(
                                "updater.install.up-to-date",
                                name,
                                status.installed().text()));
        };
    }

    /** The answer to {@code install}: header, one block per target, the restart notice if one is due. */
    static List<MessageLine> installResult(List<MessageLine> results, List<String> waitingForRestart) {
        List<MessageLine> lines = new ArrayList<>();
        lines.add(MessageLine.of("updater.install.header"));
        if (results.isEmpty()) {
            lines.add(MessageLine.of("updater.install.nothing-all"));
        } else {
            lines.addAll(results);
        }
        if (!waitingForRestart.isEmpty()) lines.add(restartNotice(waitingForRestart));
        return lines;
    }
    // endregion

    // region Automatic installations and notices for OPs
    /**
     * What was installed on its own ({@code autoUpdate}): one line with all of them (details in the hover), then what
     * went wrong, one block per target; empty if nothing was tried.
     */
    static List<MessageLine> autoInstalled(List<Installation> installations) {
        List<String> names = new ArrayList<>();
        List<MessageLine> details = new ArrayList<>();
        List<MessageLine> problems = new ArrayList<>();
        for (Installation installation : installations) {
            String installed = installation.installed();
            if (installed == null) {
                problems.addAll(installation.lines());
            } else {
                names.add(installed);
                details.addAll(installation.lines());
            }
        }
        List<MessageLine> lines = new ArrayList<>();
        if (!names.isEmpty()) {
            lines.add(
                    MessageLine.of("updater.auto.summary", String.join(", ", names), new MessageLine.Joined(details)));
        }
        lines.addAll(problems);
        return lines;
    }

    /**
     * After an automatic check: the entries with something to do among {@code statuses}, what was installed on its
     * own and the restart notice; empty if there is nothing to report.
     */
    static List<MessageLine> afterAutomaticRun(
            List<UpdateStatus> statuses,
            List<Installation> installations,
            List<String> waitingForRestart,
            MessageLine.Joined plan) {
        List<MessageLine> lines = new ArrayList<>(pending(statuses, plan));
        List<MessageLine> installed = autoInstalled(installations);
        lines.addAll(installed);
        if (!installed.isEmpty()) lines.addAll(restartNotices(waitingForRestart));
        return lines;
    }

    /** On join: the entries with something to do and the restart notice; empty if there is nothing to report. */
    static List<MessageLine> onJoin(
            List<UpdateStatus> statuses, List<String> waitingForRestart, MessageLine.Joined plan) {
        List<MessageLine> lines = new ArrayList<>(pending(statuses, plan));
        lines.addAll(restartNotices(waitingForRestart));
        return lines;
    }

    /** The restart notice, if something waits for a restart. */
    static List<MessageLine> restartNotices(List<String> waitingForRestart) {
        return waitingForRestart.isEmpty() ? List.of() : List.of(restartNotice(waitingForRestart));
    }

    /** "Restart needed" with a click on {@code /cyberente restart}. */
    static MessageLine restartNotice(List<String> waitingForRestart) {
        return MessageLine.of("updater.restart-pending", String.join(", ", waitingForRestart));
    }
    // endregion
}
