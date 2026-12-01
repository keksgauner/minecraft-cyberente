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
package de.datenente.cyberente.commands.help;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Short player guides for features without a command of their own, shown by {@code /cyberente help <topic>}.
 * The lines are fixed MiniMessage strings (no player input); literal angle brackets are escaped with a
 * backslash. {@code docs/help.md} holds the same topics for reading outside the game.
 */
public final class HelpTopics {

    /**
     * One help topic: English lower-case name for the command, German aliases, the permission needed to see
     * it ({@code null} = everyone), title and the text lines.
     */
    public record Topic(
            String name, List<String> aliases, @Nullable String permission, String title, List<String> lines) {

        /** Name and aliases, everything {@code /cyberente help <topic>} accepts. */
        public List<String> keys() {
            return Stream.concat(Stream.of(this.name), this.aliases.stream()).toList();
        }

        /** Whether a sender with these permissions may see the topic. */
        public boolean visibleFor(Predicate<String> hasPermission) {
            return this.permission == null || hasPermission.test(this.permission);
        }
    }

    public static final List<Topic> TOPICS = List.of(
            topic(
                    "flags",
                    List.of("flaggen"),
                    "cyberente.flag",
                    "Flaggen",
                    "Flaggen-Item holen: <yellow>/flag item \\<design> [größe]</yellow>",
                    "Alle Designs zeigt <yellow>/flag designs</yellow>.",
                    "Bau einen Fahnenmast: oben ein Zaun, eine Mauer, ein Gitter, eine Kette, ein Endstab",
                    "oder ein Blitzableiter. Säulen und Wände gehen auch (je mind. 3 Blöcke hoch).",
                    "Rechtsklick mit dem Item auf die Spitze setzt die Flagge \u2013 am Mast und auf der",
                    "Säule hängt sie rechts, mit <white>Shift</white> links.",
                    "Mit der Hand abschlagen oder <yellow>/flag remove</yellow> entfernt sie, das Item",
                    "bekommst du zurück. Rechtsklick auf die Flagge zeigt Infos.",
                    "Größe: klein, mittel, gross, Länge in Blöcken (4) oder Länge \u00D7 Höhe (4x2)."),
            topic(
                    "signs",
                    List.of("schilder"),
                    "cyberente.sign.color",
                    "Farbige Schilder",
                    "Beim Beschriften gehen &-Codes (&c, &l, &#ff8800) und Style-Tags wie \\<red>.",
                    "<yellow>/sign \\<1-4> \\<text></yellow> setzt eine ganze Zeile, ohne Breitenlimit.",
                    "<yellow>/sign gradient \\<farbe1> \\<farbe2></yellow> legt einen Verlauf über alle Zeilen.",
                    "<yellow>/sign clear</yellow> entfernt die Formatierung, der Text bleibt.",
                    "<yellow>/sign copy</yellow> und <yellow>/sign paste</yellow> übertragen ein Schild.",
                    "Das Schild darf höchstens 5 Blöcke entfernt und nicht gewachst sein."),
            topic(
                    "car",
                    List.of("auto"),
                    "cyberente.vehicle",
                    "Auto fahren",
                    "<yellow>/vehicle [farbe]</yellow> (oder <yellow>/auto</yellow>) setzt dich in ein Auto.",
                    "<white>W</white> gibt Gas, <white>S</white> bremst bzw. fährt rückwärts.",
                    "<white>A</white> und <white>D</white> lenken, <white>Leertaste</white> hupt.",
                    "<white>Shift</white> steigt aus \u2013 dann verschwindet das Auto.",
                    "Das Auto fährt Stufen von einem Block hoch, der Tacho steht in der Actionbar."),
            topic(
                    "sit",
                    List.of("sitzen"),
                    null,
                    "Auf Treppen sitzen",
                    "Stell ein Schild direkt neben eine Treppe (an eine der vier Seiten).",
                    "Rechtsklick auf die Treppe setzt dich hin, mit <white>Shift</white> stehst du auf."),
            topic(
                    "chicken",
                    List.of("huhn"),
                    null,
                    "Huhn beschwören",
                    "Rechtsklick mit rohem oder gebratenem Hähnchen auf Ackerboden beschwört ein Huhn.",
                    "Ein Küken steigt aus dem Boden und wird nach 10 Sekunden zum Huhn.",
                    "Je nach Server-Einstellung gibt es eine Überraschung dazu."),
            topic(
                    "dropchest",
                    List.of(),
                    null,
                    "DropChest",
                    "Schau eine Truhe an (bis 10 Blöcke entfernt) und wirf ein Item weg.",
                    "Es landet direkt in der Truhe, was nicht hineinpasst, fällt auf den Boden."),
            topic(
                    "worlds",
                    List.of("welten"),
                    null,
                    "Welten",
                    "Welten können eine Gruppe mit eigenem Inventar bilden. Wechselst du die Gruppe,",
                    "bekommst du das Inventar der neuen Gruppe.",
                    "Auf Mond und Mars gilt eigene Schwerkraft, dort bist du im Kreativmodus."),
            topic(
                    "death",
                    List.of("tod"),
                    null,
                    "Tod",
                    "Wenn du stirbst, erscheint ein Spielerkopf mit deinen Items und deiner XP.",
                    "Rechtsklick öffnet ihn, er ist vor Abbau und Explosionen geschützt.",
                    "Unter der Todesmeldung steht ein frecher Spruch.",
                    "<yellow>/deathmessages</yellow> schaltet ihn für deine Tode ab.",
                    "<yellow>/death</yellow> zeigt, wie oft du gestorben bist."),
            topic(
                    "chat",
                    List.of(),
                    null,
                    "Chat",
                    "Farben und Styles im Chat: \\<red>, \\<bold>, \\<gradient:red:blue>, \\<rainbow> \u2026",
                    "<white>@Name</white> pingt einen Spieler mit Sound, Links sind anklickbar."));

    private HelpTopics() {}

    static Topic topic(String name, List<String> aliases, @Nullable String permission, String title, String... lines) {
        return new Topic(name, aliases, permission, title, List.of(lines));
    }

    /** The topics a sender with these permissions may see, in display order. */
    public static List<Topic> visible(Predicate<String> hasPermission) {
        return TOPICS.stream().filter(topic -> topic.visibleFor(hasPermission)).toList();
    }

    /** All topic names in display order. */
    public static List<String> names() {
        return TOPICS.stream().map(Topic::name).toList();
    }

    /** Names and aliases of the visible topics for tab completion. */
    public static List<String> completions(Predicate<String> hasPermission) {
        return visible(hasPermission).stream().flatMap(topic -> topic.keys().stream()).toList();
    }

    /** The topic with this name or alias, ignoring case. */
    public static Optional<Topic> find(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        return TOPICS.stream()
                .filter(topic -> topic.name().equals(key) || topic.aliases().contains(key))
                .findFirst();
    }
}
