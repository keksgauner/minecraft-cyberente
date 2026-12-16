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
import java.util.Collection;
import java.util.List;

/**
 * What the updater tells players and the console: builds the message lines for the overview, the result of an
 * installation and the notices for OPs. Pure logic without server access; {@link UpdateOutput} sends the lines.
 *
 * <p>Every list starts with its header, so a reader always sees which part of the updater is talking.
 */
final class UpdateReport {

    /** Shown when nothing is installed on its own. */
    static final String NONE = "-";

    static final long MINUTES_PER_HOUR = 60L;

    private UpdateReport() {}

    // region /cyberente update check
    /**
     * The overview: one row per target (with extra lines such as the resource pack's SHA-1), then what is
     * installed on its own and when the updater checks, and the install hint if something can be installed.
     *
     * @param automatic the targets with {@code autoUpdate}, as {@link UpdateTarget#autoUpdateText()}
     * @param installable the keys of the targets that {@code install} would update now
     * @param autoRestart the line from {@link #autoRestart}
     */
    static List<MessageLine> overview(
            List<UpdateStatus> statuses,
            List<String> automatic,
            boolean checkOnStart,
            Duration checkInterval,
            List<String> installable,
            MessageLine autoRestart) {
        List<MessageLine> lines = new ArrayList<>();
        lines.add(MessageLine.of("updater.header"));
        for (UpdateStatus status : statuses) {
            lines.add(status.row());
            lines.addAll(status.target().details(status.candidates()));
        }
        if (statuses.stream().noneMatch(UpdateStatus::isNotice)) {
            lines.add(MessageLine.of("updater.overview.all-current"));
        }
        lines.add(MessageLine.of("updater.auto", automatic.isEmpty() ? NONE : String.join(", ", automatic)));
        lines.add(schedule(checkOnStart, checkInterval));
        lines.add(autoRestart);
        if (!installable.isEmpty()) lines.add(installHint(installable));
        return lines;
    }

    /**
     * After {@code check}: what was installed on its own ({@code autoUpdate}) and the restart notice; empty if
     * nothing was installed.
     */
    static List<MessageLine> installedAfterCheck(List<MessageLine> installed, List<String> waitingForRestart) {
        if (installed.isEmpty()) return List.of();
        List<MessageLine> lines = new ArrayList<>();
        lines.add(MessageLine.of("updater.check.installed-header"));
        lines.addAll(installed);
        if (!waitingForRestart.isEmpty()) lines.add(restartNotice(waitingForRestart));
        return lines;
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

    /** The clickable {@code /cyberente update install} with the targets that can be installed now. */
    static MessageLine installHint(Collection<String> installable) {
        return MessageLine.of("updater.footer", String.join(", ", installable));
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

    // region Notices for OPs
    /**
     * After an automatic check: new versions (rows with a notice) and what was installed on its own; empty if
     * there is nothing to report.
     */
    static List<MessageLine> afterAutomaticRun(
            List<UpdateStatus> statuses,
            List<MessageLine> installed,
            List<String> installable,
            List<String> waitingForRestart) {
        List<MessageLine> lines = new ArrayList<>(available(statuses, installable));
        if (!installed.isEmpty()) {
            lines.add(MessageLine.of("updater.auto.installed-header"));
            lines.addAll(installed);
            if (!waitingForRestart.isEmpty()) lines.add(restartNotice(waitingForRestart));
        }
        return lines;
    }

    /** On join: available updates and the restart notice; empty if there is nothing to report. */
    static List<MessageLine> onJoin(
            List<UpdateStatus> statuses, List<String> installable, List<String> waitingForRestart) {
        List<MessageLine> lines = new ArrayList<>(available(statuses, installable));
        if (!waitingForRestart.isEmpty()) lines.add(restartNotice(waitingForRestart));
        return lines;
    }

    /** "Updates available" with one row per target that has a notice; empty if none has. */
    static List<MessageLine> available(List<UpdateStatus> statuses, List<String> installable) {
        List<MessageLine> rows =
                statuses.stream().flatMap(status -> status.notice().stream()).toList();
        if (rows.isEmpty()) return List.of();
        List<MessageLine> lines = new ArrayList<>();
        lines.add(MessageLine.of("updater.notice-header"));
        lines.addAll(rows);
        if (!installable.isEmpty()) lines.add(installHint(installable));
        return lines;
    }

    /** "Restart needed" with a click on {@code /cyberente restart}. */
    static MessageLine restartNotice(List<String> waitingForRestart) {
        return MessageLine.of("updater.restart-pending", String.join(", ", waitingForRestart));
    }
    // endregion
}
