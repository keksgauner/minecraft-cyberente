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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.updater.Candidate;
import de.datenente.cyberente.updater.Checksum;
import de.datenente.cyberente.updater.HashAlgorithm;
import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class ServerViewTest {

    static final Messages MESSAGES = Messages.bundled(Logger.getLogger(ServerViewTest.class.getName()));
    static final ServerPlatform PAPER = new ServerPlatform("paper", "Paper", "26.3", 270);

    static ServerBuild build(String version, int id, ServerChannel channel) {
        return new ServerBuild(
                version,
                id,
                channel,
                new Candidate.Artifact(
                        "paper-" + version + "-" + id + ".jar",
                        URI.create("https://fill-data.papermc.io/v1/objects/x/paper.jar"),
                        List.of(new Checksum(HashAlgorithm.SHA256, "a".repeat(64)))));
    }

    static String plain(Component line) {
        return PlainTextComponentSerializer.plainText().serialize(line);
    }

    static String click(Component line) {
        ClickEvent click = line.clickEvent();
        return click == null ? null : ((ClickEvent.Payload.Text) click.payload()).value();
    }

    @Test
    void patchAndNewerVersionsAreClickable() {
        ServerCheck check = new ServerCheck(
                PAPER,
                Path.of("/srv/server.jar"),
                EnumSet.of(ServerChannel.STABLE, ServerChannel.RECOMMENDED),
                ServerChannel.STABLE,
                build("26.3", 277, ServerChannel.STABLE),
                List.of(
                        new ServerCheck.Offer("26.4", build("26.4", 5, ServerChannel.STABLE)),
                        new ServerCheck.Offer("26.5", null)),
                Instant.now());
        List<Component> lines = new ServerView(MESSAGES).check(check);
        List<String> texts = lines.stream().map(ServerViewTest::plain).toList();
        assertTrue(texts.get(1).contains("Paper 26.3"), texts.toString());
        Component patch = lines.stream()
                .filter(line -> plain(line).contains("Build 277"))
                .findFirst()
                .orElseThrow();
        assertEquals("/cyberente update server install", click(patch));
        Component newer = lines.stream()
                .filter(line -> plain(line).contains("26.4"))
                .findFirst()
                .orElseThrow();
        assertEquals("/cyberente update server install 26.4", click(newer));
        Component experimental = lines.stream()
                .filter(line -> plain(line).contains("26.5"))
                .findFirst()
                .orElseThrow();
        assertNull(experimental.clickEvent());
    }

    @Test
    void anotherVersionShowsTheWarningAndTheConfirmation() {
        ServerInstall confirm =
                ServerInstall.of(ServerInstall.Kind.CONFIRM, "26.4", build("26.4", 5, ServerChannel.STABLE));
        List<Component> lines = new ServerView(MESSAGES).install(confirm, PAPER, Path.of("server.jar"));
        assertTrue(plain(lines.getFirst()).contains("26.3"), plain(lines.getFirst()));
        assertTrue(lines.size() > 3);
        assertEquals("/cyberente update server install 26.4 confirm", click(lines.getLast()));

        ServerInstall locked =
                ServerInstall.of(ServerInstall.Kind.LOCKED, "26.3", build("26.3", 277, ServerChannel.STABLE));
        String text = plain(new ServerView(MESSAGES)
                .install(locked, PAPER, Path.of("server.jar"))
                .getFirst());
        assertTrue(text.contains("server.jar.new"), text);
    }
}
