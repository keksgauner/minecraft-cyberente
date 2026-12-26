# Weitermachen – Stand und nächste Schritte

Stand: 2026-12-26. Diese Datei ist die Übergabe: Mit Verweis auf sie kann die Arbeit direkt
fortgesetzt werden. Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Nächste Punkte

Auf die Frage „Was sind die nächsten Punkte?“ gilt diese Liste, in dieser Reihenfolge. Erledigte
Punkte entfernen und den Stand anpassen.

1. **CyberEnte-Space** – Aufteilung und Reihenfolge in [concepts/space.md](concepts/space.md).
2. **Flaggen Phase 3** – Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item.
3. Zurückgestellt: InfoWorld, New Dimensions, Zufallsrezepte Phase 2 (Shift-Klick).

## Stand

Plugin **3.10.5** und Resource Pack **3.0.10** sind auf `master` veröffentlicht, Mond und
Zufallsrezepte-Welt sind im Spiel noch nicht getestet (siehe unten). Was das Plugin kann, steht in [features.md](features.md), die Entscheidungen in
[decisions.md](decisions.md).

## Zu prüfen: Mond (3.9.8, 3.10.0, 3.10.1)

Im Spiel noch nicht getestet: Aussehen und Zugänge der Raumstation, Sitz des Kuhhelms (Java und Bedrock, Bedrock-Höhe im
Pack in `scripts/generate_cow_helmet.py`), Raumauto bei 100 km/h auf unebenem Gelände.

Neues Gelände, Meteoroiden und Laser (ADR-046), im Spiel ungetestet (auf dem Paper-Testserver geprüft: Start mit Datapack, vier Biome, Station, Strukturen mit Beute): Aussehen von
Gelände, Biomen und schwarzem Himmel (Java und Bedrock); Strukturen und Beute; Flug, Krater und Schaden der
Meteoroiden; Laser setzen, Status und Schuss; Laser der Station; Laser-Kopf mit Pack und auf Bedrock (Höhe im Pack in
`scripts/generate_laser_head.py`, `BEDROCK_Y_OFFSET`). Vorher den Server ganz neu starten und die Mondwelt neu anlegen.

Strukturen als Datapack (ADR-047, 3.10.1): In 3.10.1 wurden sie gefunden, aber nicht gebaut (Dekorationsschritt
fehlte, in 3.10.2 behoben); Chunks aus 3.10.1 bleiben leer. Die Korrektur ist nur gebaut und mit Unit-Tests geprüft: Serverstart mit dem Datapack, `/locate structure cyberente:moon_*`, Höhe und Drehung der Strukturen auf
dem Gelände, Beute in den Truhen, keine Struktur an der Station.

## Zu prüfen: UFO (ADR-048, 3.10.3)

Nur gebaut und mit Unit-Tests geprüft, noch auf keinem Server gestartet: Rezept und Einsteigen, Flug von Hand (Java
und Bedrock), Drehung der Unterseite und Neigung des Rumpfs (Pack-Modell und Block-Displays; ob beide gleich herum
neigen, ist nur hergeleitet), Mitflieger, Reise zum Mond und zurück mit Mitfliegern, Landung neben der Station und
am Startplatz, Item-Rückgabe (Aussteigen, Tod, Quit, Neustart), Welten mit eigenem Inventar, Fallschaden beim Aufsetzen und Aussteigen in der Luft, Decken über dem UFO. Folia: Der
Server meldet dort keinen Weltwechsel, die Mond-Schwerkraft greift nach einer Reise nicht. Im Pack sind Höhe
auf Bedrock (`BEDROCK_Y_OFFSET` in `scripts/generate_ufo.py`), Glaskuppel und Dreh-Animation ungesehen (Pack 3.0.10).

## Zu prüfen: Inventare in der Datenbank (ADR-050)

Geprüft auf Paper 26.2 mit MariaDB und einem simulierten Spieler: Import der alten Dateien aus 3.10.4, 200 Wechsel
hintereinander, Items mit Verzauberung, Shulker, Rüstung und Nebenhand, Datenbank-Ausfall mit Sperre und
Freigabe, harter Absturz. Offen: Item am Cursor, Tod und Respawn in einer anderen Gruppe, Creative auf dem Mars bei
Ausfall, fehlende Welt beim Join, Folia und echte Clients.

## Zu prüfen: Zufallsrezepte-Welt (3.9.9)

Im Spiel noch nicht getestet: Werkbank, 2×2-Feld und Crafter, Shift-Klick und Strg+Q (abgelehnt), Endertruhe und Portale
gesperrt (Spieler, Items, Mobs), Shulkerkiste färben und Werkzeug reparieren normal, `/recipes`, Bedrock. Welt anlegen
(Paper/Canvas): `/worlds generate chaos NORMAL NONE`, `/worlds groups add chaos`, `/worlds group chaos add chaos`,
`/recipes reshuffle chaos`.

## Arbeitsweise im Repo

Regeln und Konventionen stehen in [agents/rules.md](agents/rules.md) und
[agents/conventions.md](agents/conventions.md).

## Gelernte Stolperfallen

- **Mobs mit `setAI(false)` bewegen sich gar nicht** (keine Velocity, keine Schwerkraft). Für
  gesteuerte Entities `setAware(false)` nehmen (Auto, `vehicles/Car`).
- **Passagier-Positionen nicht direkt nach dem Aufsteigen messen:** Der Server meldet die
  Displays im ersten Tick noch an der Spawn-Position. Höhen berechnen statt messen.
- Bukkit-Inventare nicht mit `==` vergleichen, sondern mit `equals` (Wrapper-Objekte).
- `List.copyOf(...).indexOf(null)` wirft eine NPE.
- `SignChangeEvent` selbst auslösen, damit Schutz-Plugins greifen; danach einen **frischen**
  Block-State holen, sonst überschreibt `update()` den PDC.
- Kaputte JSON-Configs werden als `*.broken-<zeit>` gesichert, bevor Standardwerte gespeichert
  werden (`JsonDocument`).
- **Dialoge auf Bedrock (Geyser):** Ohne Eingabefelder werden die Knöpfe echte Knöpfe. Mit
  Eingaben **und** mehreren Knöpfen macht Geyser daraus ein Formular mit einem Auswahlfeld
  „Aktion“ – unhandlich. Eingaben daher mit nur einem Knopf (Typ *notice*, Schließen löst den
  Knopf ebenfalls aus) und Auswahl/Bestätigung ohne Eingaben bauen.
- **Bukkit feuert Rechtsklicks in die Luft als bereits abgebrochen** (`PlayerInteractEvent`):
  kein `ignoreCancelled`, sondern `useItemInHand()` prüfen.
- **Paper-Plugin + Hibernate aus Extended:** Hibernate findet die Entities nur, wenn es den
  Classloader des Plugins bekommt (`HibernateConnection`, ADR-024). Gleiches gilt für jede
  Bibliothek aus Extended, die Plugin-Klassen per Name lädt.
- **Weltordner seit Paper 26.1:** Welten liegen nicht mehr als eigene Ordner im Server-Ordner,
  sondern unter `<hauptwelt>/dimensions/<namespace>/<schlüssel>/` – ohne eigene `level.dat`.
  Pfade immer über die API holen (`World#getWorldPath`, `Server#getLevelDirectory`), nicht aus
  World-Container + Name zusammensetzen.
- **Ping von Bedrock-Spielern:** `Player#getPing()` misst nur Geyser → Server (≈ 0, wenn Geyser
  auf dem Server läuft). Den echten Wert liefert `GeyserConnection#ping()`
  (`BedrockPlayers#ping`); Geyser meldet 0, wenn es ihn nicht kennt.
- **Bedrock klickt nicht in die Luft:** Der Bedrock-Client schickt einen Rechtsklick in die Luft
  nur bei Items mit eigener Benutzung (Essen, Werfen …), bei einer Uhr gar nichts. Der Linksklick
  (Armschwung) kommt an und erscheint als `LEFT_CLICK_AIR` – das Menü-Item reagiert darauf.
- **Bedrock-Bewegungstasten bei Touch/Controller:** Geyser setzt vorwärts/rückwärts/links/rechts,
  sobald der Stick um irgendeinen Wert ausgelenkt ist (keine Totzone). Für Lenkung per
  `Player#getCurrentInput()` unbrauchbar (das Auto lenkte ständig) – Bedrock-Fahrer lenken über
  die Blickrichtung (`Car#steerTowards`).
- **Hilfe auf Bedrock:** Klick- und Hover-Events im Chat gibt es auf Bedrock nicht. Anleitungen
  für Bedrock-Spieler als Dialog (`menu/HelpMenu`), Texte in `help.json` ohne Java-Tasten
  (Schleichen statt Shift, „Rechtsklick bzw. Benutzen“).
- **Update-Ordner von Paper:** Paper tauscht beim Start nur eine Jar, die in `plugins/update/` **genauso
  heißt** wie die Jar in `plugins/` – der Updater nimmt daher den Namen der laufenden Jar, nicht den des
  Release-Assets. Record-Komponenten dürfen nicht `notify`/`wait` heißen (kollidiert mit `Object`); der
  Config-Schlüssel `notify` liegt daher in einer Lombok-Klasse (`UpdaterObject#isNotify`).
- **Modrinth:** Geyser veröffentlicht dort nur `beta`-Builds, Floodgate für Paper gar nicht (nur
  Fabric/NeoForge) und GeyserMC hat keine GitHub-Releases – beide stehen in `updater.json` nur als Hinweis.
  BlueMap hat je Loader eine eigene Datei (`-paper`/`-spigot`), daher Standard-Loader nur `paper`.
  Versionsnummern fremder Plugins sind kein SemVer (`5.31-paper`, `5.9+build.3904`, `2026.1.5.0`) –
  `Version.parseLoose` vergleicht nur Zahlen (+ Build-Nummer), ein Suffix ist dort kein Pre-Release.
- **PaperMC-Download-API (Fill v3):** `builds/latest` ignoriert `?channel=` (liefert auch ALPHA) – Kanal immer selbst
  filtern. Folia hat nicht für jede Version stabile Builds (26.2 nur `BETA`). Fill verlangt einen User-Agent mit
  Kontakt-Link. `./gradlew runServer`/`runFolia` starten die Server-Jar aus dem Gradle-Cache
  (`~/.gradle/caches/run-task-jars/…`) – `/cyberente update server install` dort nicht ausführen.
- **`List.of(...).contains(null)`** wirft NPE (auch in `ResourcePackTarget#oldest` getroffen) –
  `stream().anyMatch(Objects::isNull)` nehmen.
- **`settings.restart-script`:** Paper hat dafür keine API (`Bukkit.spigot().getConfig()` ist zum Entfernen
  markiert); `RestartMode.restartScript` liest `spigot.yml` selbst. `Bukkit.restart()` stoppt ohne Skript.
- **Geänderte Texte brauchen neue Schlüssel:** `plugins/CyberEnte/messages.json` auf dem Server enthält alle
  Schlüssel und überschreibt die mitgelieferten Texte – ein geänderter Text unter altem Schlüssel kommt dort nie
  an. Text inhaltlich ändern = neuen Schlüssel nehmen, den alten löschen (verschwindet beim nächsten Start aus der
  Datei, einmal eine Log-Warnung). `help.json` liegt nur in der Jar, dort reicht die Änderung.
- **MessagesTest:** String-Literale wie `"a.b"` gelten als Nachrichtenschlüssel – Dateinamen auf `.json`,
  `.yml` u. ä. sind ausgenommen, URLs immer mit `https://` am Anfang schreiben. Auch Config-Pfade wie
  `"java.enabled"` gelten als Schlüssel – zusammensetzen (`JAVA + "enabled"`, `EntrySettingsReader`).
