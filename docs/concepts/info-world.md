# Konzept: InfoWorld (Hub-Welt)

Status: **Entwurf, zurückgestellt** – wird später umgesetzt (Entscheidung). Entscheidungen eingetragen.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Ziel

Eine eigene, geschützte Hub-Welt als Treffpunkt: Infotafeln mit wichtigen Koordinaten und
Server-Infos, Wege in die anderen Welten (Mond, Mars …) und auf Wunsch der Spawn beim Join.
Gebaut wird die Welt von OPs selbst; das Plugin liefert Welt, Schutz, Tafeln und Teleports.

## Bausteine

### 1. Welt

- Neuer Generator `VOID` in `CustomGenerator` (leere Welt mit einer Startplattform).
- Paper/Canvas: `/worlds generate hub NORMAL VOID` – vorhandener Weg, Eintrag landet in
  `storage.json`. Folia: Welt muss per `bukkit.yml` existieren (siehe `configuration.md`),
  weil Folia Welten nicht zur Laufzeit erzeugen kann (ADR-002).
- Eigene Welt-Gruppe `hub` in `worldGroups`, damit kein Inventar zwischen Hub und
  Survival wandert. Alternativ: Inventar im Hub leer und gesperrt (Vorschlag).
- Gamerules beim Laden über die `GameRule`-API setzen (Namen je nach Version prüfen):
  keine Mobs, kein Wetter- und Tageszyklus (fester Tag), Inventar behalten, kein Fallschaden.

### 2. Schutz (`HubProtectionListener`)

- Bauen/Abbauen, Eimer, Rahmen, Rüstungsständer nur mit `cyberente.hub.build` (OP).
- Kein Schaden, kein Hunger, kein PvP; Fall ins Void → zurück zum Hub-Spawn.
- Alle Checks nur, wenn `event.getWorld()` die Hub-Welt ist – kostet anderswo nichts.

### 3. `/hub`

- Teleportiert zum Hub-Spawn (`teleportAsync`, nie `.get()`, Folia-Regel 4).
- `/hub set` (OP) speichert den Spawn als `LocationObject` in `storage.json`
  (`hubSpawn`).
- Config `hubOnJoin`: `never` / `firstJoin` / `always`. Standard **`firstJoin`** (entschieden):
  Neue Spieler starten im Hub, danach dort, wo sie aufgehört haben.
- Name: `/hub` statt `/info`, weil `/info` schon als Befehl geplant ist
  (siehe [player-commands.md](player-commands.md)).

### 4. Wegpunkte („Koordinaten“)

Wichtige Orte (Basen, Farmen, Portale, Dörfer) zentral gesammelt:

| Befehl | Wirkung |
|---|---|
| `/waypoint add <name>` | aktuelle Position speichern |
| `/waypoint remove <name>` | löschen |
| `/waypoint list [welt]` | Liste mit Koordinaten im Chat |

- Speicher: Tabelle `waypoints` (`name`, `world`, `x`, `y`, `z`, `createdBy`) über ein
  `WaypointDatabase` – gleiches Muster wie Homes, async.
- Anlegen und Löschen **nur OPs** (entschieden, `cyberente.waypoint.manage`, `default: op`).
  Ansehen mit `/waypoint list` für alle (`cyberente.waypoint`, `default: true`).
- Teleport zu Wegpunkten bewusst **nicht** – es geht um Infos, nicht um Abkürzungen.
  (Kann man später mit Permission freischalten.)

### 5. Infotafeln

Schwebende Texte in der Hub-Welt, die sich selbst aktualisieren.

- Java: `TextDisplay` mit MiniMessage-Inhalt, `billboard CENTER`, nicht persistent;
  Definition in `storage.json` (`infoBoards`: Position + Vorlage).
- Platzhalter in den Vorlagen: `{online}`, `{players_total}`, `{time_to_night}`,
  `{waypoints:<welt>}`, `{top_playtime}`, `{platform}`.
- Aktualisierung alle 10 s per `runOnTimer(display, …)`, nur wenn
  `display.getTrackedBy()` nicht leer ist.
- Befehle (OP): `/infoboard create <vorlage>`, `/infoboard remove`.
- **Bedrock** sieht keine Text-Displays (wie beim Auto). Fallback: Betritt ein
  Bedrock-Spieler den Umkreis einer Tafel, bekommt er den Inhalt einmal im Chat.
  Alternativ die Tafeln als Schilder bauen – mit den farbigen Schildern
  ([colored-signs.md](colored-signs.md)) gehen auch dort Farben.

### 6. Wege in andere Welten

- Druckplatten oder Portalrahmen, die per `/hub portal <welt>` (OP) mit einer Welt
  verknüpft werden; Betreten → gleiche Teleport-Logik wie `/worlds tp`.
- Welten, die gerade nicht geladen sind (Folia), zeigen „nicht verfügbar“.

## Phasen

1. Welt + Schutz + `/hub` + `hubOnJoin`.
2. Wegpunkte.
3. Infotafeln (mit Bedrock-Fallback).
4. Portale.

## Entscheidungen

- Die Hub-Welt kommt **später**; das Konzept bleibt als Grundlage.
- Join im Hub nur beim **ersten Join**.
- Wegpunkte pflegen **nur OPs**.

## Testen

- Paper, Folia (Welt aus `bukkit.yml`), Canvas.
- Schutz: Bauen, Eimer, Explosionen, Kolben von außen, Void-Fall.
- Bedrock: Chat-Fallback der Tafeln, Teleports.
