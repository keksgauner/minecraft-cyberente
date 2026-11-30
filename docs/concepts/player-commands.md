# Konzept: Spieler-Befehle `/seen`, `/playtime`, `/death`, `/info`, `/invsee`

Status: **umgesetzt** (Schritte 1–3). `/invsee` für Offline-Spieler (Schritt 4) ist verworfen (Entscheidung des Users, 30.11.2026): `/invsee` bleibt nur für Online-Spieler.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Ausgangslage

Die Daten für fast alle Befehle werden schon erfasst – es fehlt nur die Anzeige.

| Befehl | Datenquelle | vorhanden |
|---|---|---|
| `/seen` | `SQLPlayer.lastJoin`, `lastLeave` | ✔ `JoinLeaveListener` |
| `/playtime` | `SQLPlayer.playtime` (Minuten) | ✔ `special/PlayTime`, jede Minute |
| `/death` | `SQLPlayer.deaths` | ✔ `DeathListener.onDeathDatabase` |
| `/info` | `SQLPlayer`, `ServerPlatform`, `AFKDetector`, Homes | ✔ |
| `/invsee` | Inventar des Spielers | online ✔, offline nur über Spielerdatei |

## Gemeinsame Bausteine

- **`utils/PlayerLookup`**: Name → Spieler. Ist der Spieler online, kommt die UUID von
  `Bukkit.getPlayerExact`; sonst `PlayerDatabase#getPlayer(name)` (Groß-/Kleinschreibung
  egal). Liefert `CompletableFuture<Optional<SQLPlayer>>`.
- **Asynchron nach ADR-004:** DB-Abfrage auf dem DB-Executor, Antwort per
  `scheduler.runOn(player, …)` bzw. für die Konsole direkt senden. Fällt die DB aus:
  „Datenbank gerade nicht erreichbar“.
- **`utils/TimeFormat`**: Minuten → „3 T 4 Std 12 Min“; Zeitpunkt → „vor 2 Tagen
  (29.11.2026, 21:14)“. Zeitzone fest `Europe/Berlin` (Server-Zeitzone kann abweichen).
- **Tab-Vervollständigung:** nur Online-Spieler (Befehls-Tab-Complete läuft synchron,
  keine DB-Abfrage darin).
- Ohne Namen gilt der Befehl für einen selbst.
- **Entschieden:** Spieler sehen bei `/seen`, `/playtime`, `/death` und `/info <spieler>`
  nur ihre **eigenen** Werte. Andere Spieler und die Bestenlisten (`top`) nur mit
  `cyberente.stats.others` (`default: op`). Ausnahme: `/seen` für andere ist unkritisch
  und könnte später für alle freigegeben werden.

## `/seen <spieler>`

- Online: „**KeksGauner** ist gerade online (seit 1 Std 20 Min)“, zusätzlich „(AFK)“
  über `AFKDetector`.
- Offline: „**KeksGauner** war zuletzt vor 2 Tagen online (29.11.2026, 21:14)“.
- Sonderfall Absturz: Ist `lastLeave` leer oder älter als `lastJoin`, wurde der Quit
  nicht gespeichert → `lastJoin` anzeigen mit Hinweis „(genauer Zeitpunkt unbekannt)“.
- Unbekannter Name: „Spieler war noch nie auf dem Server“.

## `/playtime [spieler]` und `/playtime top`

- „**KeksGauner** hat 3 T 4 Std 12 Min gespielt.“ (+ „Erster Besuch: 12.03.2025“).
- `top` (nur OPs): die 10 Spieler mit der meisten Spielzeit. Neue Methode
  `PlayerDatabase#topByPlaytime(limit)` (`order by p.playtime desc`).
- Die Spielzeit wird minütlich gebucht – die Anzeige kann bis zu einer Minute hinterher sein.

## `/death [spieler]` und `/death top`

- „**KeksGauner** ist 42-mal gestorben.“
- `top` (nur OPs): die 10 Spieler mit den meisten Toden (`topByDeaths`).
- Ausbau: Tode pro Stunde Spielzeit als „Risikofreude“.

## `/info [spieler]`

Ohne Argument: **Server-Info**, mit Spielername: **Spieler-Info**.

| Server | Spieler |
|---|---|
| Plattform (`ServerPlatform#getName`: Paper/Folia/Canvas) | Erster Besuch, zuletzt online |
| Online-Spieler / insgesamt bekannte Spieler | Spielzeit, Tode |
| TPS (Paper `Bukkit.getTPS()`; Folia: TPS der Region des Fragenden) | Online: Welt, Ping, Java/Bedrock, AFK |
| Plugin-Version, geladene Welten | Anzahl Homes |
| Zeit bis Tag/Nacht (`DayNight`) | |

- Koordinaten anderer Spieler werden **nicht** angezeigt (Privatsphäre); OPs sehen sie
  mit `cyberente.info.location`.
- Bedrock-Erkennung über `platform/BedrockPlayers`.
- Folia: Daten eines anderen Online-Spielers (Welt, Ping) auf dessen Thread lesen
  (`runOn(target, …)`), danach zurück zum Fragenden.

## `/invsee <spieler>`

Das ist der einzige Befehl mit echtem Risiko und wird deshalb getrennt behandelt.

### Online-Spieler

- **Paper:** Direkt `viewer.openInventory(target.getInventory())` → Live-Ansicht.
  **OPs dürfen bearbeiten** (entschieden) über `cyberente.invsee.modify` (`default: op`), sonst werden Klicks abgebrochen
  (`InventoryClickEvent`/`InventoryDragEvent` mit Merker in einer `ConcurrentHashMap`).
- **Folia:** Viewer und Ziel können in verschiedenen Regionen sein – ein Live-Zugriff auf
  fremde Inventare ist dann nicht thread-sicher. Daher: **Schnappschuss** auf dem Thread
  des Ziels (`runOn(target)`: Inhalte kopieren), anzeigen auf dem Thread des Viewers als
  eigenes Nur-Lese-Inventar mit Button „Aktualisieren“. Kein Bearbeiten auf Folia.
- Optional: `/invsee <spieler> ender` für die Endertruhe (gleiches Muster).

### Offline-Spieler (verworfen)

Nicht umgesetzt, `/invsee` bleibt nur für Online-Spieler. Die Überlegungen bleiben als Notiz:

- Paper hat keine API für Offline-Inventare. Möglich über die NBT-API (bereits
  `softdepend`): `world/playerdata/<uuid>.dat` lesen und mit `NbtInventory` anzeigen –
  **nur lesen**.
- Achtung Welt-Gruppen: `WorldChangeListener` speichert Inventare anderer Gruppen unter
  `inventory/`. Für Offline-Spieler die richtige Quelle nach Gruppe wählen.

## Rechte (Vorschlag)

| Permission | Default |
|---|---|
| `cyberente.seen`, `cyberente.playtime`, `cyberente.death`, `cyberente.info` (eigene Werte) | `true` |
| `cyberente.stats.others` (Werte anderer, Bestenlisten) | `op` |
| `cyberente.info.location` | `op` |
| `cyberente.invsee` | `op` |
| `cyberente.invsee.modify` | `op` |

## Klassen

```
utils/PlayerLookup, utils/TimeFormat
commands/SeenCommand, PlaytimeCommand, DeathCommand, InfoCommand, InvseeCommand
hibernate/database/PlayerDatabase   + topByPlaytime(int), topByDeaths(int), countPlayers()
```

`TimeFormat` ohne Bukkit-Abhängigkeit → Unit-Tests.

## Reihenfolge

1. `/seen`, `/playtime`, `/death` (inkl. `top`) – klein, nur Lesen.
2. `/info` (Server + Spieler).
3. `/invsee` online (Paper live, Folia Schnappschuss).
4. ~~`/invsee` offline über NBT-API~~ – verworfen.

## Entscheidungen

- Spieler sehen nur ihre eigenen Werte; Werte anderer und Bestenlisten nur für OPs.
- OPs dürfen fremde Inventare bearbeiten (Paper live, Folia nur ansehen).
- `/info` bleibt dieser Befehl; die InfoWorld nutzt `/hub` (siehe [info-world.md](info-world.md)).

## Umsetzung

- Klassen in `commands/stats/`: `PlayerStatsCommand` (gemeinsame Basis für `/seen`,
  `/playtime`, `/death`: eigene Werte, `cyberente.stats.others`, async DB, Antwort im Thread
  des Absenders, `top`), `InfoCommand`, `InvseeCommand`; dazu `utils/TimeFormat` (mit Tests)
  und `utils/PlayerLookup`.
- Aliase: `/zuletzt`, `/spielzeit`, `/tode` bzw. `/deaths`.
- `/invsee`: „Aktualisieren“-Button weggelassen – auf Folia den Befehl erneut ausführen.
- `/info` auf Folia: TPS der Region des Fragenden, in der Konsole „–“.

## Testen

- Online/offline, unbekannter Name, Konsole als Absender, DB nicht erreichbar.
- `/invsee` auf Folia mit Viewer und Ziel in verschiedenen Regionen.
- Absturz-Fall bei `/seen` (Server killen, danach abfragen).
