# Konzept: Farbige Schilder

Status: **umgesetzt** (Phase 1 und 2, zusätzlich `/sign copy|paste`). TODO-Eintrag: „Farbige Schilder – Farbig auf
Schildern schreiben“.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Ziel

Spieler schreiben beim Beschriften eines Schilds mit Farben und Formatierung – mit
derselben Syntax wie im Chat (MiniMessage, ADR-011) plus kurzen `&`-Codes, weil auf einer
Schildzeile kaum Platz ist. Gilt für normale und hängende Schilder, Vorder- und Rückseite.

## Das Platzproblem

Der Client begrenzt jede Schildzeile beim Tippen nach **Pixelbreite** (≈ 90 px bei
normalen Schildern, weniger bei hängenden). Die Tags zählen beim Tippen mit, obwohl sie
später unsichtbar sind:

| Eingabe | ungefähre Breite |
|---|---|
| `<red>Hallo` | Tag ≈ 25 px, bleibt Platz für ~10 Zeichen |
| `<gradient:red:blue>Hallo</gradient>` | passt praktisch nicht |
| `&cHallo` | Code ≈ 8 px |
| `&#ff8800Hallo` | Code ≈ 40 px |

Daraus folgt: **Kurze `&`-Codes** sind fürs Schild der Normalfall, MiniMessage geht für
kurze Tags. Für Verläufe und lange Formatierung gibt es später den Befehl `/sign`
(Phase 2), der im Chat keine Breitenbegrenzung hat.

## Syntax

Eingabe wird in **einem** Codepfad verarbeitet: erst `&`-Codes textuell in MiniMessage-Tags
übersetzen, dann mit dem Style-Parser aus dem Chat parsen.

| `&`-Code | wird zu |
|---|---|
| `&0` … `&f` | `<black>` … `<white>` (Vanilla-Farbcodes) |
| `&#rrggbb` | `<#rrggbb>` |
| `&l` `&o` `&n` `&m` `&k` | `<b>` `<i>` `<u>` `<st>` `<obf>` |
| `&r` | `<reset>` |
| `&&` | ein echtes `&` |

- Erlaubte Tags: **nur Style-Tags** (`STYLE_MINI_MESSAGE` aus `ChatListener`: color,
  decorations, gradient, rainbow, transition, pride, shadow, reset). Den Parser dafür in
  eine gemeinsame Klasse ziehen (z. B. `utils/PlayerFormatting`), damit Chat und Schild
  dieselben Regeln haben.
- **Keine Click-/Hover-Tags auf Schildern**, auch nicht für OPs: Hover wird auf Schildern
  nicht angezeigt, Click-Events lösen beim Anklicken Befehle aus – kein Nutzen, nur Risiko.
- Jede Zeile wird **einzeln** geparst; ein offener Tag gilt nur bis zum Zeilenende.
- Ungültige Tags bleiben als Text stehen (Standardverhalten von MiniMessage) – der Spieler
  sieht sofort, was nicht geklappt hat.

## Umsetzung

### `SignColorListener`

```java
@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
public void onSignChange(SignChangeEvent event) {
    if (!event.getPlayer().hasPermission("cyberente.sign.color")) return;
    for (int i = 0; i < event.lines().size(); i++) {
        String raw = plain(event.line(i));
        if (!PlayerFormatting.hasFormatting(raw)) continue;   // schneller Ausstieg
        event.line(i, PlayerFormatting.parseStyle(LegacyCodes.toMiniMessage(raw)));
    }
    // Rohtext pro Seite im PDC merken (siehe „Erneut bearbeiten“)
}
```

- `priority = HIGH`, `ignoreCancelled = true`: Schutz-Plugins (falls später installiert)
  entscheiden vorher, ob das Schild überhaupt bearbeitet werden darf.
- Folia: `SignChangeEvent` kommt im Region-Thread des Schilds – Zeilen direkt im Event
  setzen, kein Scheduler nötig.
- `event.getSide()` liefert Vorder-/Rückseite; beides wird gleich behandelt.

### Erneut bearbeiten

Öffnet ein Spieler ein fertiges Schild erneut, zeigt der Client nur den **reinen Text**
ohne Formatierung. Klickt er auf „Fertig“, kommt dieser reine Text zurück – die Farben
wären weg.

Lösung (vor der Umsetzung kurz testen):

1. Beim Speichern die Roh-Eingabe (mit Codes) im `PersistentDataContainer` des Schilds
   ablegen: `cyberente:sign_raw_front` / `cyberente:sign_raw_back` (JSON-Liste mit 4 Zeilen).
2. `PlayerOpenSignEvent` (Paper), Ursache `INTERACT`: Gibt es Rohtext, das Event abbrechen,
   die Zeilen kurz auf den Rohtext setzen und das Schild **einen Tick später** per
   `player.openSign(sign, side)` öffnen (`runAtLater(sign.getLocation(), …, 1)`).
3. Der Spieler sieht und bearbeitet seine Codes; beim Schließen formatiert
   `SignChangeEvent` neu.
4. Wenn der Spieler währenddessen den Server verlässt, Formatierung aus dem Rohtext
   wiederherstellen (`PlayerQuitEvent`, gemerkte offene Schilder in einer
   `ConcurrentHashMap`).

Fällt der Test negativ aus, Fallback: Hinweis in den Docs „zum Ändern Codes neu eingeben“.

**Umgesetzt (abweichend von Schritt 2–4):** Das echte Schild wird nicht angefasst. Der
Spieler bekommt per `player.sendBlockUpdate(location, snapshot)` nur für sich eine Kopie des
Schilds mit dem Rohtext, danach `player.openSign(sign, side)`. Alle anderen sehen weiter die
Farben; verlässt der Spieler den Server währenddessen, ist nichts wiederherzustellen. Noch live
zu testen.

### Gewachste Schilder

Gewachste Schilder kann man nicht bearbeiten – daran ändert sich nichts. `/sign` (Phase 2)
prüft das ebenfalls.

## Phase 2: Befehl `/sign`

Für Dinge, die beim Tippen nicht auf die Zeile passen:

| Befehl | Wirkung |
|---|---|
| `/sign <1-4> <text>` | setzt eine Zeile des anvisierten Schilds (Vorderseite bzw. Seite, auf die man schaut) |
| `/sign gradient <farbe1> <farbe2>` | legt einen Verlauf über alle Zeilen |
| `/sign clear` | entfernt alle Formatierungen, behält den Text |

- Vor dem Setzen ein eigenes `SignChangeEvent` auslösen (`callEvent()`), damit Schutz und
  andere Plugins greifen – wird es abgebrochen, passiert nichts.
- Nur in Reichweite (max. 5 Blöcke) und nicht bei gewachsten Schildern.
- Gleiche Permission `cyberente.sign.color`.

## Rechte

`cyberente.sign.color` mit `default: true` (entschieden): Alle Spieler dürfen farbig
schreiben – nur Style-Tags, entspricht dem farbigen Chat für alle aus ADR-011.

## Bedrock (Geyser)

Geyser übersetzt Schildtext für Bedrock. Vanilla-Farben werden 1:1 dargestellt,
Hex-Farben und Verläufe auf die nächste Bedrock-Farbe gerundet. Bedrock-Spieler können
`&`-Codes beim Beschriften genauso tippen. Testen.

## Zusammenspiel mit vorhandenen Features

- `StairSittingListener` nutzt Schilder als Armlehnen – ändert sich nichts.
- Später nutzbar für Info-Schilder in der geplanten InfoWorld.

## Neue/angepasste Klassen

```
utils/PlayerFormatting     gemeinsamer Style-Parser (aus ChatListener herausgezogen)
utils/LegacyCodes          &-Codes → MiniMessage (rein textuell, mit Tests)
listeners/SignColorListener
commands/SignCommand       (Phase 2)
```

`LegacyCodes` ist reine Logik ohne Bukkit-Abhängigkeit → gut per Unit-Test abzudecken.

## Entscheidungen

- Alle Spieler dürfen farbig schreiben.
- Beim Beschriften gehen **`&`-Codes und MiniMessage** (beides, frei kombinierbar).
- `/sign` kommt als **Phase 2**.
- Zusätzlich `/sign copy` und `/sign paste`: Text samt Formatierung (Rohtext) einer Seite
  kopieren und auf ein anderes Schild übertragen; die Ablage gilt pro Spieler bis zum Verlassen.

**Umgesetzt:** `/sign` löst ein eigenes `SignChangeEvent` mit den Roh-Zeilen aus;
`SignColorListener` formatiert sie und speichert den Rohtext wie beim Tippen. Der Verlauf läuft
über die Zeichen aller Zeilen, jede Zeile bekommt ihren Abschnitt als eigenen
`<gradient:…>`-Tag, damit sie beim erneuten Bearbeiten lesbar bleibt.

## Testen

- Normale und hängende Schilder, Vorder- und Rückseite, alle `&`-Codes, `&&`.
- Erneut bearbeiten: Farben bleiben erhalten; Abbruch durch Verlassen des Servers.
- Schild ohne Formatierung: unverändert (kein PDC-Eintrag).
- Paper, Folia, Canvas; Bedrock über Geyser.
