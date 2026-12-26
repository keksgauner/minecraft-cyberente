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
package de.datenente.cyberente.messages;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MessagesTest {

    static final Logger LOGGER = Logger.getLogger(MessagesTest.class.getName());
    /** String literals that look like message keys. */
    static final Pattern KEY_LITERAL = Pattern.compile("\"([a-z][a-z0-9-]*(?:\\.[a-z0-9-]+)+)\"");
    /**
     * Keys that are built in code ({@code "gamemode.name." + mode}, {@code "menu.color." + color},
     * {@code "vehicle.model.name." + id}).
     */
    static final List<String> DYNAMIC_PREFIXES = List.of("gamemode.name.", "menu.color.", "vehicle.model.name.");

    static boolean isKeyLiteral(String literal) {
        if (literal.startsWith("cyberente.")) return false;
        return !literal.endsWith(".json")
                && !literal.endsWith(".dat")
                && !literal.endsWith(".mcmeta")
                && !literal.endsWith(".yml")
                && !literal.endsWith(".secrets");
    }

    static boolean isDynamic(String key) {
        for (String prefix : DYNAMIC_PREFIXES) {
            if (key.startsWith(prefix)) return true;
        }
        return false;
    }

    static Set<String> keysInCode() throws IOException {
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : (Iterable<Path>) files::iterator) {
                if (!file.toString().endsWith(".java")) continue;
                Matcher matcher = KEY_LITERAL.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    if (isKeyLiteral(matcher.group(1))) keys.add(matcher.group(1));
                }
            }
        }
        return keys;
    }

    @Test
    void everyKeyInCodeExistsAndEveryKeyIsUsed() throws IOException {
        Messages messages = Messages.bundled(LOGGER);
        Set<String> inCode = keysInCode();
        List<String> missing = new ArrayList<>();
        for (String key : inCode) {
            if (!messages.keys().contains(key)) missing.add(key);
        }
        assertTrue(missing.isEmpty(), () -> "Fehlen in messages.json: " + missing);
        List<String> unused = new ArrayList<>();
        for (String key : messages.keys()) {
            if (!inCode.contains(key) && !isDynamic(key)) unused.add(key);
        }
        assertTrue(unused.isEmpty(), () -> "Nicht benutzt (entfernen): " + unused);
    }

    @Test
    void textsAreValidMiniMessage() {
        Messages messages = Messages.bundled(LOGGER);
        MiniMessage strict = MiniMessage.builder().strict(true).build();
        for (String key : messages.keys()) {
            // Command usages are plain text, shown as placeholder values
            if (key.startsWith("command.") && key.endsWith(".usage")) continue;
            for (String line : messages.rawLines(key)) {
                String text = line.replaceAll("\\{\\d}", "x").replaceAll("%[a-z]+%", "x");
                assertDoesNotThrow(() -> strict.deserialize(text), key);
            }
        }
    }

    @Test
    void placeholdersStayText() {
        Messages messages = Messages.bundled(LOGGER);
        Component component = messages.text("home.saved", "<red>Haus</red>");
        String text = PlainTextComponentSerializer.plainText().serialize(component);
        assertEquals("Home <red>Haus</red> gespeichert.", text);
    }

    @Test
    void customFileOverridesAndGetsMissingKeys(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("messages.json");
        String json = "{\"home.saved\": \"Gemerkt: {0}\", \"gibt.es.nicht\": \"x\"}";
        Files.writeString(file, json, StandardCharsets.UTF_8);
        Messages messages = new Messages(LOGGER, folder);
        messages.load();
        assertEquals("Gemerkt: {0}", messages.raw("home.saved"));
        assertEquals(Messages.bundled(LOGGER).raw("home.deleted"), messages.raw("home.deleted"));
        String written = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(written.contains("\"home.deleted\""));
        assertTrue(written.contains("Gemerkt"));
        assertTrue(!written.contains("gibt.es.nicht"));
    }

    /** Another plugin has its own class loader, like on the server. */
    @Test
    void readsTheTextsOfAnotherPlugin(@TempDir Path jar, @TempDir Path folder) throws Exception {
        String classFile = OtherPlugin.class.getName().replace('.', '/') + ".class";
        Path copy = jar.resolve(classFile);
        Files.createDirectories(copy.getParent());
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(classFile)) {
            Files.write(copy, in.readAllBytes());
        }
        Path texts = jar.resolve("storage/messages.json");
        Files.createDirectories(texts.getParent());
        Files.writeString(texts, "{\"greeting\": \"Hallo {0}\"}");

        try (URLClassLoader loader = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            Class<?> owner = loader.loadClass(OtherPlugin.class.getName());
            Messages messages = new Messages(owner, LOGGER, folder);
            messages.load();

            assertEquals(List.of("greeting"), messages.keys());
            assertEquals("Hallo {0}", messages.raw("greeting"));
            assertTrue(Files.readString(folder.resolve("messages.json")).contains("greeting"));
        }
    }

    static final class OtherPlugin {}

    @Test
    void missingKeyShowsTheKey() {
        assertEquals("gibt.es.nicht", Messages.bundled(LOGGER).raw("gibt.es.nicht"));
    }
}
