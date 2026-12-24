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

import de.datenente.cyberente.messages.Messages;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;

/**
 * The text of {@code /cyberente update info <entry>} ({@link EntryInfo}). In the chat the switches are clickable for
 * senders with {@link UpdaterModule#MANAGE_PERMISSION}: a click runs the existing switch command (on/off) or suggests
 * it ({@code preReleases}). Bedrock players get the same lines in a dialog and one button per on/off switch
 * ({@link #actions}).
 */
public final class EntryInfoView {

    /** The switch commands start with this (without the slash). */
    static final String COMMAND_PREFIX = "cyberente update ";

    static final String SLASH = "/";
    static final String ON = "on";
    static final String OFF = "off";
    static final String SEPARATOR = ", ";

    static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    /**
     * A button for Bedrock: flips one switch with its command.
     *
     * @param command the command without the slash, e.g. {@code cyberente update notify viaversion off}
     */
    public record Action(Component label, String command) {}

    /** Where and for whom the lines are shown. */
    public enum Style {
        /** Java chat: the time of the last check is in the hover of the versions, not a line of its own. */
        CHAT(true, false),
        /** Java chat with the manage permission: the switches have click actions. */
        CHAT_MANAGE(true, true),
        /** Bedrock form: no hover, no clicks. */
        FORM(false, false);

        private final boolean hover;
        private final boolean clickable;

        Style(boolean hover, boolean clickable) {
            this.hover = hover;
            this.clickable = clickable;
        }
    }

    final Messages messages;

    public EntryInfoView(Messages messages) {
        this.messages = messages;
    }

    /** The lines of the info. */
    public List<Component> lines(EntryInfo info, Style style) {
        EntrySettings settings = info.settings();
        List<Component> lines = new ArrayList<>();
        lines.add(this.messages.text("updater.info.header", settings.name()));
        lines.add(this.messages.text(
                "updater.info.source", settings.source(), settings.group().section()));
        Component versions = this.messages.text(
                "updater.info.versions",
                info.installed(),
                info.available(),
                this.messages.text(info.state().key(), info.state().values().toArray()));
        Instant lastCheck = info.lastCheck();
        Component checked = lastCheck == null
                ? this.messages.text("updater.info.never-checked")
                : this.messages.text("updater.info.last-check", TIME.format(lastCheck));
        if (style.hover) {
            lines.add(versions.hoverEvent(HoverEvent.showText(checked)));
        } else {
            lines.add(versions);
            lines.add(checked);
        }
        lines.add(this.messages.text(style.clickable ? "updater.info.switches-click" : "updater.info.switches"));
        for (EntrySettings.Switch entry : settings.switches()) lines.add(switchLine(settings, entry, style.clickable));
        lines.add(backups(info));
        return lines;
    }

    /** One switch; clickable if allowed and a command changes it. */
    Component switchLine(EntrySettings settings, EntrySettings.Switch entry, boolean clickable) {
        Boolean on = entry.on();
        Component line;
        if (on != null) {
            line = this.messages.text(on ? "updater.info.switch-on" : "updater.info.switch-off", entry.name());
        } else if (entry.kinds().isEmpty()) {
            line = this.messages.text("updater.info.switch-list-none", entry.name());
        } else {
            line = this.messages.text("updater.info.switch-list", entry.name(), String.join(SEPARATOR, entry.kinds()));
        }
        if (!clickable) return line;
        if (entry.toggle() == EntrySettings.Toggle.NONE) {
            return line.hoverEvent(HoverEvent.showText(this.messages.text("updater.info.hover-file")));
        }
        Optional<String> command = toggleCommand(settings, entry);
        if (command.isPresent()) {
            String slashed = SLASH + command.get();
            return line.clickEvent(ClickEvent.runCommand(slashed))
                    .hoverEvent(HoverEvent.showText(this.messages.text("updater.info.hover-toggle", slashed)));
        }
        String suggested = SLASH + COMMAND_PREFIX + entry.toggle().word() + " " + settings.key() + " ";
        return line.clickEvent(ClickEvent.suggestCommand(suggested))
                .hoverEvent(HoverEvent.showText(this.messages.text("updater.info.hover-suggest", suggested)));
    }

    /** Count and newest copy in the backup folder, with the retention. */
    Component backups(EntryInfo info) {
        Duration retention = info.backupRetention();
        Component kept = retention.isPositive()
                ? this.messages.text("updater.info.retention", retention.toDays())
                : this.messages.text("updater.info.retention-never");
        Backups.Summary backups = info.backups();
        Instant newestTime = backups.newestTime();
        if (backups.count() == 0 || backups.newest() == null || newestTime == null) {
            return this.messages.text("updater.info.backups-none", kept);
        }
        return this.messages.text(
                "updater.info.backups", backups.count(), backups.newest(), TIME.format(newestTime), kept);
    }

    /** One button per on/off switch with a command, for Bedrock players with the manage permission. */
    public List<Action> actions(EntryInfo info) {
        List<Action> actions = new ArrayList<>();
        for (EntrySettings.Switch entry : info.settings().switches()) {
            Optional<String> command = toggleCommand(info.settings(), entry);
            if (command.isEmpty()) continue;
            String key = Boolean.TRUE.equals(entry.on()) ? "updater.info.button-off" : "updater.info.button-on";
            actions.add(new Action(this.messages.text(key, entry.name()), command.get()));
        }
        return actions;
    }

    /**
     * The command that flips an on/off switch, e.g. {@code cyberente update notify viaversion off}; empty for lists
     * and switches only in the file. For the resource pack {@code autoupdate} sets Java and Bedrock together.
     */
    static Optional<String> toggleCommand(EntrySettings settings, EntrySettings.Switch entry) {
        Boolean on = entry.on();
        if (on == null || entry.toggle() == EntrySettings.Toggle.NONE) return Optional.empty();
        return Optional.of(COMMAND_PREFIX + entry.toggle().word() + " " + settings.key() + " " + (on ? OFF : ON));
    }
}
