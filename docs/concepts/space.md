# Konzept: CyberEnte-Space

Status: **in Arbeit**. Das Grundgerüst steht im Submodul `other/minecraft-cyberente-space`, umgezogen ist noch nichts.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Entschieden (User, 2026-12-26, ADR-049)

- Eigenes Plugin CyberEnte-Space, das CyberEnte als Abhängigkeit und Bibliothek nutzt. Es läuft auf einem eigenen
  Server; dort laufen CyberEnte, Extended und Space zusammen.
- CyberEnte behält die Grundlagen. Mond, Mars, UFO, Auto und `/worlds` ziehen um und verhalten sich dort wie bisher.
- Welt-Gruppen mit getrennten Inventaren bleiben, die Items kommen in die Datenbank.
- Missionen laufen in der offenen Welt.

## Aufteilung (User, 2026-12-26)

„Zieht um“ heißt: auf dem Survival-Server gibt es die Funktion danach nicht mehr.

- **Zieht um:** `/gm`, `/heal`, `/feed`, `/god`, Bearbeiten in `/invsee`, Zufallsrezepte, Lucky-Block- und
  Test-Generator, Hühnchen anbauen samt Belohnung, Brot- und Cola-Rezepte.
- **Bleibt:** `/tp`, `/vanish`, Ansehen in `/invsee`, Flaggen, Totenkopf, Drop-Kiste, Treppensitzen.
- **Items zwischen den Servern:** nein.

Annahmen, vom User nicht beantwortet:

- CyberEnte behält Weltlader und Inventar-Wechsel, falls auf Survival eigene Welten bleiben.
- Die Endertruhe bleibt für alle Welt-Gruppen gemeinsam wie heute.
- Der Weg für den Serverwechsel (Proxy oder `Player#transfer`) ist offen, nötig erst im letzten Schritt.

## Technik

- **Bibliothek:** die öffentlichen Klassen der CyberEnte-Jar, kein weiteres Modul. Space kompiliert gegen das
  GitHub-Release von CyberEnte.
- **Datenbank:** Vorschlag: eine eigene je Server (`database` in `mysql.json`). Mit einer gemeinsamen würde ein Server
  die Flaggen des anderen löschen, wenn die Welt gleich heißt, und Homes gleichen Namens überschreiben.
- **Schlüssel:** Items, Stationsmarke und Spielerwahl hängen am Namensraum `cyberente`. Umgezogener Code muss ihn fest
  behalten, sonst werden bestehende Items nicht erkannt und die Station entsteht ein zweites Mal.

Anschlüsse in CyberEnte, zu nutzen im `onEnable` von Space über `JavaPlugin.getPlugin(CyberEnte.class)`:

| Anschluss | So |
|---|---|
| Eigene Texte | `new Messages(<Klasse aus Space>, …)`, liest `storage/messages.json` aus der Space-Jar |
| Spieler mit Resource Pack | `getResourcePackPlayers()` |
| Welttypen | `getWorldTypes().register(…)`; für Welten aus der `bukkit.yml` braucht Space `load: STARTUP` |
| Hilfe-Themen, Befehlsliste | `getHelpTopics().add(…)`, `getCyberEnteCommand().addCommands(…)` |
| Knöpfe im Schnellmenü | `getQuickMenu().addButton(…)`, eigene Dialoge über `MenuDialogs` |

Noch offen, bis es gebraucht wird: eigene Datenbank-Entities (heute nur vor dem Verbinden und nur mit dem Classloader von
CyberEnte). Die Regeln für Mond und Mars in `WorldChangeListener` ziehen mit den Welten um.

## Reihenfolge

1. ~~Entscheidungen klären, Anschlüsse öffnen.~~
2. ~~CyberEnte veröffentlichen, erst danach baut Space gegen die Anschlüsse.~~ (3.10.4)
3. ~~Inventare in die Datenbank (ADR-050).~~ (3.10.5)
4. Umzug: Auto (in Space 0.1.0, in CyberEnte noch da), Mond, Mars, UFO, zuletzt `/worlds`. In CyberEnte erst entfernen, wenn Space es kann.
5. Missionen: zuerst Erz sammeln auf dem Mond, dann Tiere retten und Gefangene befreien.
6. Weitere Schiffe und Planeten, je einer pro Schritt.
7. Serverwechsel per UFO.

**Vor dem Umzug des Mondes:** Zuerst die Version mit ADR-050 laufen lassen. Wer danach einmal da war, bekommt seine
Survival-Items auch ohne Mondwelt zurück, die Mond-Items bleiben unter ihrer Gruppe in der Datenbank. Wer bis dahin nicht
da war, dessen Mond-Items landen unter `?unknown` ([Konfiguration](../configuration.md#inventare-der-welt-gruppen)).
Vorher sichern. Welten, deren Generator fehlt, lädt CyberEnte nicht (Fehler im Log); bei Welten aus der `bukkit.yml` gilt
das nicht.

## Ideen für Inhalte (nicht bestätigt)

- **Ablauf:** Mission an der Station annehmen, Schiff wählen, landen, Auftrag erfüllen, abgeben, Belohnung.
- **Planeten:** Mond (Mondkristall, Kühe schützen), Mars (Marserz, Gefangene befreien), Saturn (Forscher retten),
  Verdania (letzte Tiere einer Art retten).
- **Schiffe:** Erkunder (1 Platz, schnell), UFO (4 Plätze), Rettungsschiff (6 Plätze, Boxen für Tiere und Gefangene),
  Frachter (2 Plätze, Laderaum).
