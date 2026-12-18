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
package de.datenente.cyberente.updater.server;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.updater.Backups;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.jspecify.annotations.Nullable;

/**
 * The texts of {@code /cyberente update server} and {@code /cyberente update info server} (ADR-034). Versions come
 * from the download API, so click commands are built here (placeholders do not work in click arguments) and only
 * with versions that match {@link FillApi#VERSION}.
 */
public final class ServerView {

    /** {@code /cyberente update server}. */
    public static final String COMMAND = "/cyberente update server";

    static final String INSTALL = COMMAND + " install";
    static final String PRE_RELEASES = "/cyberente update prereleases server ";
    static final String SEPARATOR = ", ";

    static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    final Messages messages;

    public ServerView(Messages messages) {
        this.messages = messages;
    }

    // region Check
    /**
     * The answer to {@code /cyberente update server [check]}: what runs and what is on offer; jar and channel are in
     * the hover of the running line, the note "only by command" in the hover of the header (a missing jar stays a
     * line of its own).
     */
    public List<Component> check(ServerCheck check) {
        List<Component> lines = new ArrayList<>();
        lines.add(this.messages
                .text("updater.server.header")
                .hoverEvent(HoverEvent.showText(this.messages.text("updater.server.footer"))));
        ServerPlatform platform = check.platform();
        Path jar = check.jar();
        List<Component> details = new ArrayList<>();
        if (jar != null) details.add(jarLine(jar));
        details.add(channelLine(check.channels()));
        lines.add(running(platform, check.runningChannel())
                .hoverEvent(HoverEvent.showText(Component.join(JoinConfiguration.newlines(), details))));
        if (jar == null) lines.add(this.messages.text("updater.server.jar-missing"));
        lines.addAll(offers(check));
        return lines;
    }

    /**
     * For {@code info server}: running platform (jar in the hover; a missing jar as a line of its own) and the
     * channel, clickable with the manage permission.
     */
    List<Component> state(
            ServerPlatform platform,
            @Nullable Path jar,
            @Nullable ServerChannel runningChannel,
            Set<ServerChannel> channels,
            boolean channelClickable) {
        List<Component> lines = new ArrayList<>();
        Component running = running(platform, runningChannel);
        if (jar == null) {
            lines.add(running);
            lines.add(this.messages.text("updater.server.jar-missing"));
        } else {
            lines.add(running.hoverEvent(HoverEvent.showText(jarLine(jar))));
        }
        Component line = channelLine(channels);
        if (channelClickable) {
            line = line.clickEvent(ClickEvent.suggestCommand(PRE_RELEASES))
                    .hoverEvent(HoverEvent.showText(this.messages.text("updater.info.hover-suggest", PRE_RELEASES)));
        }
        lines.add(line);
        return lines;
    }

    /** Platform, Minecraft version, build and its channel. */
    Component running(ServerPlatform platform, @Nullable ServerChannel runningChannel) {
        Object channel =
                runningChannel == null ? this.messages.text("updater.server.channel-unknown") : runningChannel.key();
        return this.messages.text(
                "updater.server.running", platform.name(), platform.minecraftVersion(), platform.buildText(), channel);
    }

    Component jarLine(Path jar) {
        return this.messages.text("updater.server.jar", jar.toString());
    }

    /** The channels the updater offers builds from ({@code server.preReleases}). */
    Component channelLine(Set<ServerChannel> channels) {
        List<String> experimental = channels.stream()
                .filter(ServerChannel::experimental)
                .sorted()
                .map(ServerChannel::key)
                .toList();
        return experimental.isEmpty()
                ? this.messages.text("updater.server.channels-stable")
                : this.messages.text("updater.server.channels", String.join(SEPARATOR, experimental));
    }

    /** Patch of the running version and the newer versions, clickable. */
    List<Component> offers(ServerCheck check) {
        List<Component> lines = new ArrayList<>();
        ServerPlatform platform = check.platform();
        ServerBuild same = check.newestSame();
        if (same == null) {
            lines.add(this.messages.text("updater.server.patch-none", platform.minecraftVersion()));
        } else if (check.patchAvailable()) {
            lines.add(run(
                    this.messages.text(
                            "updater.server.patch",
                            platform.minecraftVersion(),
                            same.id(),
                            same.channel().key()),
                    INSTALL));
        } else {
            lines.add(this.messages.text(
                    "updater.server.patch-current",
                    same.id(),
                    platform.minecraftVersion(),
                    same.channel().key()));
        }
        if (check.newer().isEmpty()) {
            lines.add(this.messages.text("updater.server.newer-none"));
            return lines;
        }
        lines.add(this.messages.text("updater.server.newer-header"));
        for (ServerCheck.Offer offer : check.newer().reversed()) {
            ServerBuild build = offer.build();
            if (build == null) {
                lines.add(this.messages.text("updater.server.newer-experimental", offer.version()));
            } else {
                lines.add(run(
                        this.messages.text(
                                "updater.server.newer",
                                offer.version(),
                                build.id(),
                                build.channel().key()),
                        INSTALL + " " + offer.version()));
            }
        }
        return lines;
    }
    // endregion

    // region Install
    /** The answer to {@code install}; {@code jarName} names the running jar for a locked one. */
    public List<Component> install(ServerInstall result, ServerPlatform platform, @Nullable Path jar) {
        ServerBuild build = result.build();
        String text = build == null ? result.version() : platform.name() + " " + build.text();
        return switch (result.kind()) {
            case INSTALLED ->
                List.of(
                        this.messages.text("updater.server.installed", text, jar == null ? "-" : jar.getFileName()),
                        this.messages.text("updater.server.restart-pending", text));
            case LOCKED ->
                List.of(this.messages.text(
                        "updater.server.locked",
                        text,
                        jar == null ? "-" : ServerInstaller.staged(jar).getFileName()));
            case UP_TO_DATE -> List.of(this.messages.text("updater.server.up-to-date", text));
            case CONFIRM -> confirm(platform, result.version(), build);
            case UNKNOWN_VERSION ->
                List.of(this.messages.text(
                        "updater.server.unknown-version",
                        result.version(),
                        result.versions().isEmpty() ? "-" : result.versions()));
            case OLDER -> List.of(this.messages.text("updater.server.older", result.version()));
            case NO_BUILD -> List.of(this.messages.text("updater.server.no-build", result.version()));
            case NO_JAR ->
                List.of(this.messages.text(
                        "updater.server.no-jar",
                        text,
                        build == null ? FillApi.PAGE : build.file().download().toString()));
            case CHECKSUM_MISMATCH -> List.of(this.messages.text("updater.server.checksum-mismatch", text));
            case STOPPED -> List.of();
        };
    }

    /** The warning before another Minecraft version and the clickable confirmation. */
    List<Component> confirm(ServerPlatform platform, String version, @Nullable ServerBuild build) {
        String text = build == null ? version : build.text();
        List<Component> lines = new ArrayList<>(this.messages.lines(
                "updater.server.warning", platform.minecraftVersion(), version, platform.name() + " " + text));
        // version matched FillApi.VERSION (it is in the API's list), safe inside the command
        lines.add(run(this.messages.text("updater.server.confirm", version), INSTALL + " " + version + " confirm"));
        return lines;
    }
    // endregion

    // region Info
    /**
     * {@code /cyberente update info server}: state, channel (clickable with the manage permission), the last check
     * (no new request), a pending installation and the backups.
     */
    public List<Component> info(ServerInfo info, boolean manage) {
        List<Component> lines = new ArrayList<>();
        lines.add(this.messages.text("updater.server.info-header"));
        Optional<ServerCheck> last = info.lastCheck();
        lines.addAll(state(
                info.platform(),
                info.jar(),
                last.map(ServerCheck::runningChannel).orElse(null),
                info.channels(),
                manage));
        if (last.isPresent()) {
            lines.add(this.messages.text(
                    "updater.server.info-last", TIME.format(last.get().time())));
            lines.addAll(offers(last.get()));
        } else {
            lines.add(this.messages.text("updater.server.info-never"));
        }
        info.pending().ifPresent(pending -> lines.add(this.messages.text("updater.server.restart-pending", pending)));
        lines.add(backups(info.backups(), info.retention()));
        return lines;
    }

    Component backups(Backups.Summary backups, Duration retention) {
        Component kept = retention.isPositive()
                ? this.messages.text("updater.info.retention", retention.toDays())
                : this.messages.text("updater.info.retention-never");
        Instant newestTime = backups.newestTime();
        if (backups.count() == 0 || backups.newest() == null || newestTime == null) {
            return this.messages.text("updater.info.backups-none", kept);
        }
        return this.messages.text(
                "updater.info.backups", backups.count(), backups.newest(), TIME.format(newestTime), kept);
    }
    // endregion

    /** A line that runs {@code command} on click. */
    Component run(Component line, String command) {
        return line.clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(this.messages.text("updater.server.hover-run", command)));
    }
}
