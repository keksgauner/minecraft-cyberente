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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.messages.Messages;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class EntryInfoViewTest {

    static final EntrySettings PLUGIN = new EntrySettings(
            "ViaVersion",
            "viaversion",
            EntrySettings.Group.PLUGINS,
            "modrinth viaversion",
            List.of(
                    EntrySettings.Switch.of("notify", true, EntrySettings.Toggle.NOTIFY),
                    EntrySettings.Switch.of("installMissing", false, EntrySettings.Toggle.INSTALL_MISSING),
                    EntrySettings.Switch.list("preReleases", List.of("beta"), EntrySettings.Toggle.PRE_RELEASES),
                    EntrySettings.Switch.of("requireChecksum", true, EntrySettings.Toggle.NONE)));

    static EntryInfo info() {
        return new EntryInfo(
                PLUGIN,
                "5.1.0",
                "5.2.0",
                MessageLine.of("updater.state.installable"),
                new Backups.Summary(2, "ViaVersion-5.0.0.jar", Instant.parse("2026-12-10T10:00:00Z")),
                Duration.ofDays(7),
                null);
    }

    static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void toggleCommandsFlipOnOffSwitches() {
        List<EntrySettings.Switch> switches = PLUGIN.switches();
        assertEquals(
                Optional.of("cyberente update notify viaversion off"),
                EntryInfoView.toggleCommand(PLUGIN, switches.get(0)));
        assertEquals(
                Optional.of("cyberente update installmissing viaversion on"),
                EntryInfoView.toggleCommand(PLUGIN, switches.get(1)));
        // lists and switches only in the file have no toggle
        assertEquals(Optional.empty(), EntryInfoView.toggleCommand(PLUGIN, switches.get(2)));
        assertEquals(Optional.empty(), EntryInfoView.toggleCommand(PLUGIN, switches.get(3)));
    }

    @Test
    void linesShowEverythingAndAreClickableOnlyWithManage() {
        EntryInfoView view = new EntryInfoView(Messages.bundled(Logger.getLogger("test")));
        List<Component> clickable = view.lines(info(), EntryInfoView.Style.CHAT_MANAGE);
        String text = String.join(
                "\n", clickable.stream().map(EntryInfoViewTest::plain).toList());
        assertTrue(text.contains("ViaVersion"), text);
        assertTrue(text.contains("modrinth viaversion"), text);
        assertTrue(text.contains("5.1.0") && text.contains("5.2.0"), text);
        assertTrue(text.contains("installierbar"), text);
        assertTrue(text.contains("ViaVersion-5.0.0.jar"), text);
        assertTrue(text.contains("7 Tage"), text);
        Component notify = clickable.stream()
                .filter(line -> plain(line).contains("notify"))
                .findFirst()
                .orElseThrow();
        ClickEvent click = notify.clickEvent();
        assertEquals(ClickEvent.Action.RUN_COMMAND, click.action());
        Component preReleases = clickable.stream()
                .filter(line -> plain(line).contains("preReleases"))
                .findFirst()
                .orElseThrow();
        assertEquals(ClickEvent.Action.SUGGEST_COMMAND, preReleases.clickEvent().action());
        // without the manage permission: only text
        assertTrue(view.lines(info(), EntryInfoView.Style.FORM).stream().allMatch(line -> line.clickEvent() == null));
        assertNull(view.lines(info(), EntryInfoView.Style.FORM).get(5).clickEvent());
        // Bedrock buttons: one per on/off switch with a command
        assertEquals(
                List.of("cyberente update notify viaversion off", "cyberente update installmissing viaversion on"),
                view.actions(info()).stream().map(EntryInfoView.Action::command).toList());
    }

    @Test
    void inTheChatTheLastCheckIsInTheHoverOfTheVersions() {
        EntryInfoView view = new EntryInfoView(Messages.bundled(Logger.getLogger("test")));
        List<Component> chat = view.lines(info(), EntryInfoView.Style.CHAT);
        List<Component> form = view.lines(info(), EntryInfoView.Style.FORM);
        assertEquals(form.size() - 1, chat.size());
        // Bedrock form (no hover): every line on its own
        assertTrue(form.stream().anyMatch(line -> plain(line).contains("noch keine")));
        String text =
                String.join("\n", chat.stream().map(EntryInfoViewTest::plain).toList());
        assertFalse(text.contains("noch keine"), text);
        Component versions = chat.stream()
                .filter(line -> plain(line).contains("5.2.0"))
                .findFirst()
                .orElseThrow();
        HoverEvent<?> hover = versions.hoverEvent();
        assertTrue(plain((Component) hover.value()).contains("noch keine"));
    }
}
