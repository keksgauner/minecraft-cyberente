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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class UpdateOutputTest {

    static final Messages MESSAGES = Messages.bundled(Logger.getLogger("test"));

    static final MessageLine ROW = MessageLine.of(
            "updater.status.row",
            "Geyser",
            "2.4.1",
            "2.4.2",
            CommandLink.install("geyser"),
            MessageLine.of(
                    "updater.status.row-hover",
                    "modrinth geyser",
                    MessageLine.of("updater.state.installable"),
                    "geyser"));

    static UpdateOutput output(boolean bedrock) {
        return new UpdateOutput(mock(TaskScheduler.class), MESSAGES, () -> false, player -> bedrock);
    }

    static Component sent(CommandSender receiver, UpdateOutput output, MessageLine line) {
        output.send(receiver, List.of(line));
        ArgumentCaptor<Component> captor = ArgumentCaptor.forClass(Component.class);
        verify(receiver).sendMessage(captor.capture());
        return captor.getValue();
    }

    static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** The first part of {@code component} (or itself) with a click event. */
    static ClickEvent click(Component component) {
        if (component.clickEvent() != null) return component.clickEvent();
        for (Component child : component.children()) {
            ClickEvent found = click(child);
            if (found != null) return found;
        }
        return null;
    }

    @Test
    void javaGetsAClickableLabelWithDetailsInTheHover() {
        Component line = sent(mock(Player.class), output(false), ROW);
        assertEquals("\u2022 Geyser 2.4.1 \u2192 2.4.2 [installieren]", plain(line));
        ClickEvent click = click(line);
        assertEquals(ClickEvent.Action.RUN_COMMAND, click.action());
        assertEquals("/cyberente update install geyser", ((ClickEvent.Payload.Text) click.payload()).value());
        HoverEvent<?> hover = line.children().stream()
                .map(Component::hoverEvent)
                .filter(event -> event != null)
                .findFirst()
                .orElse(line.hoverEvent());
        String details = plain((Component) hover.value());
        assertTrue(details.contains("modrinth geyser") && details.contains("installierbar"), details);
    }

    @Test
    void bedrockGetsTheCommandAsText() {
        Component line = sent(mock(Player.class), output(true), ROW);
        assertEquals("\u2022 Geyser 2.4.1 \u2192 2.4.2 /cyberente update install geyser", plain(line));
        assertNull(click(line));
    }

    @Test
    void joinedLinesStandBelowEachOther() {
        MessageLine.Joined plan = MessageLine.Joined.of(
                MessageLine.of("updater.schedule.start"), MessageLine.of("updater.auto-restart.off"));
        Component joined = (Component) output(false).value(plan, false);
        assertEquals(
                "Automatische Prüfung: nur beim Start (updater.json)\nAutomatischer Neustart: aus (updater.json)",
                plain(joined));
    }
}
