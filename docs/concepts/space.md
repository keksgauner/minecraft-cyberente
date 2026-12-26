# Konzept: CyberEnte-Space

Status: **in Arbeit**. Das Grundgerüst steht im Submodul `other/minecraft-cyberente-space`, umgezogen ist noch nichts.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Entschieden (User, 2026-12-26, ADR-049)

- Eigenes Plugin CyberEnte-Space, das CyberEnte als Abhängigkeit und Bibliothek nutzt. Es läuft auf einem eigenen
  Server; dort laufen CyberEnte, Extended und Space zusammen.
- CyberEnte behält die Grundlagen. Mond, Mars, UFO, Auto und `/worlds` ziehen um und verhalten sich dort wie bisher.
- Welt-Gruppen mit getrennten Inventaren bleiben, die Items kommen in die Datenbank.
- Missionen laufen in der offenen Welt.

## Offene Entscheidungen

„Space“ heißt: auf dem Survival-Server gibt es die Funktion danach nicht mehr.

| Nr. | Funktion | Vorschlag |
|---|---|---|
| 1 | `/gm` | Space |
| 2 | `/heal`, `/feed` | Space |
| 3 | `/god` | Space |
| 4 | `/invsee`: Inventare bearbeiten (Ansehen bleibt) | Space |
| 5 | `/tp` für Admins | bleibt, sonst gilt das Vanilla-`/tp` |
| 6 | `/vanish` | bleibt (Moderation) |
| 7 | Zufallsrezepte | Space, brauchen `/worlds` |
| 8 | Lucky-Block- und Test-Generator | Space |
| 9 | Hühnchen anbauen samt Belohnung | Space |
| 10 | Brot- und Cola-Rezepte | Space |
| 11 | Flaggen | bleibt, stehen schon auf Survival |
| 12 | Totenkopf, Drop-Kiste, Treppensitzen | bleibt |

Dazu die Fragen:

- **A:** Gibt es auf dem Survival-Server eigene Welten, die bleiben? Dann behält CyberEnte Weltlader und Inventar-Wechsel.
- **B:** Wie wechseln Spieler den Server: Proxy (Velocity) oder `Player#transfer`? Bedrock vorher testen.
- **C:** Dürfen Items zwischen den Servern mit? Vorschlag: nein.
- **D:** Endertruhe je Welt-Gruppe trennen? Heute ist sie gemeinsam.

## Technik

- **Bibliothek:** die öffentlichen Klassen der CyberEnte-Jar, kein weiteres Modul. Space kompiliert gegen das
  GitHub-Release von CyberEnte.
- **Datenbank:** Vorschlag: eine eigene je Server (`database` in `mysql.json`). Mit einer gemeinsamen würde ein Server
  die Flaggen des anderen löschen, wenn die Welt gleich heißt, und Homes gleichen Namens überschreiben.
- **Schlüssel:** Items, Stationsmarke und Spielerwahl hängen am Namensraum `cyberente`. Umgezogener Code muss ihn fest
  behalten, sonst werden bestehende Items nicht erkannt und die Station entsteht ein zweites Mal.

Was CyberEnte dafür öffnen muss:

| Anschluss | Heute |
|---|---|
| Texte aus der Jar eines anderen Plugins | erledigt (`Messages`, `JsonFiles`) |
| Knöpfe im Schnellmenü | festes Enum `QuickMenu.Entry`, Konstruktor braucht `VehicleListener` |
| Hilfe-Themen | nur `help.json` von CyberEnte |
| Welt-Generatoren und Weltraum-Regeln | Enum `CustomGenerator`, Mond und Mars fest in `WorldChangeListener` |
| Datenbank-Entities | nur vor dem Verbinden und nur mit dem Classloader von CyberEnte |

## Reihenfolge

1. Entscheidungen oben klären.
2. Anschlüsse öffnen, CyberEnte veröffentlichen.
3. Inventare in die Datenbank. Dabei beheben: Scheitert heute das Speichern, wird das Inventar trotzdem geleert.
4. Umzug: Auto, Mond, Mars, UFO, zuletzt `/worlds`. In CyberEnte erst entfernen, wenn Space es kann.
5. Missionen: zuerst Erz sammeln auf dem Mond, dann Tiere retten und Gefangene befreien.
6. Weitere Schiffe und Planeten, je einer pro Schritt.
7. Serverwechsel per UFO.

**Vor dem Umzug des Mondes:** Wer sich dort ausgeloggt hat, trägt die Mond-Items bei sich; seine Survival-Items liegen
nur in `inventory/default_<uuid>.json`. Erst alle zurückholen oder die Dateien übernehmen, vorher sichern. Den
`MOON`-Eintrag aus `worlds.json` entfernen, sonst lädt die Welt vermutlich mit dem Vanilla-Generator.

## Ideen für Inhalte (nicht bestätigt)

- **Ablauf:** Mission an der Station annehmen, Schiff wählen, landen, Auftrag erfüllen, abgeben, Belohnung.
- **Planeten:** Mond (Mondkristall, Kühe schützen), Mars (Marserz, Gefangene befreien), Saturn (Forscher retten),
  Verdania (letzte Tiere einer Art retten).
- **Schiffe:** Erkunder (1 Platz, schnell), UFO (4 Plätze), Rettungsschiff (6 Plätze, Boxen für Tiere und Gefangene),
  Frachter (2 Plätze, Laderaum).
