# Konzept: Flaggen

Status: **Entwurf, Entscheidungen eingetragen** – noch nicht umgesetzt. TODO-Eintrag: „Flaggen – Länderflaggen, die im Wind wehen“.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Ziel

Spieler (bzw. OPs) können an einem selbst gebauten Fahnenmast eine Länderflagge
anbringen. Die Flagge weht sichtbar im Wind, übersteht Neustarts und läuft auf Paper,
Folia und Canvas. Ohne Resource Pack.

## Darstellung – Varianten

| Variante | Weht? | Farben / Detail | Größe | Kosten | Bedrock |
|---|---|---|---|---|---|
| **A: Vanilla-Banner** (Blockbanner am Mast) | ✔ Client animiert | 16 Farben, max. Banner-Muster | fest 1 × 2 | 0 Entities | ✔ |
| **B: Block-Display-Spalten** (empfohlen) | ✔ Server-Animation | Blockfarben (Beton/Wolle/Terrakotta), Pixel-genau | frei | ~10–100 Displays pro Flagge | ✘ → Fallback A |
| **C: Text-Display-Hintergrund** als Pixel | ✔ wie B | beliebige ARGB-Farbe | frei | wie B | ✘ |
| **D: Resource Pack** (`ItemDisplay` + animierte Textur) | ✔ Textur-Animation | beliebig | frei | 1 Display | über Geyser Custom Items |

**Empfehlung: B**, mit A als Fallback für Bedrock und D als spätere Ausbaustufe
(passt zum Resource-Pack-Plan fürs Auto). C ist eine Option für exakte Farben, braucht
aber vorher einen kurzen Test (Text-Displays sind evtl. nur von vorne sichtbar, dann
bräuchte es zwei Displays Rücken an Rücken).

Hinweis: `BlockDisplay` kann keine Block-Entities rendern – ein Banner-Block als
Block-Display bleibt unsichtbar. Ein Banner-**Item** im `ItemDisplay` geht, ist aber
starr und kann nicht wehen.

## Variante B im Detail

### Modell: Spalten mit Lauflängen

Eine Flagge ist ein Pixelraster (z. B. 15 × 9). Für die Animation wird sie in
**senkrechte Spalten** zerlegt; alle Teile einer Spalte bewegen sich gemeinsam.
Gleichfarbige, zusammenhängende Pixel einer Spalte werden zu **einem** `BlockDisplay`
zusammengefasst (Run-Length):

| Flagge | Raster | Displays |
|---|---|---|
| Deutschland (3 Querstreifen) | 15 × 9 | 15 Spalten × 3 = 45 |
| Frankreich (3 Längsstreifen) | 15 × 10 | 15 × 1 = 15 |
| Schweiz (Kreuz) | 10 × 10 | ≈ 26 |
| Komplexe Flagge (z. B. UK) | 16 × 8 | ≈ 80–110 |

Jedes Display ist eine dünne Platte (Dicke ≈ 0,05 Blöcke), etwas breiter als die
Spalte (≈ +5 %), damit beim Biegen keine Lücken entstehen. Ein Limit
`maxDisplaysPerFlag` (z. B. 128) verhindert zu teure Entwürfe.

### Animation (Welle)

Pro Spalte `i` mit Abstand `x_i` vom Mast (0 … Länge `L`):

```
phase_i  = ω · t − k · x_i
offset_i = A · (x_i / L) · sin(phase_i)        // Auslenkung quer zur Flagge, am Mast 0
winkel_i = atan(d offset / dx)                  // Spalte dreht sich mit der Welle
```

- Alle `period` Ticks (Vorschlag: 4) bekommt jede Spalte eine neue `Transformation`
  mit `setInterpolationDelay(0)` und `setInterpolationDuration(period)`. Der Client
  interpoliert dazwischen – die Bewegung wirkt flüssig, der Server sendet wenig.
- `A` (Amplitude), `k` (Wellenlänge) und `ω` (Tempo) hängen vom Wetter ab:
  klar = ruhig, Regen = stärker, Gewitter = stark. Zufälliger Phasen-Offset pro Flagge,
  damit nicht alle Flaggen synchron wehen.
- **Nur animieren, wenn jemand zuschaut:** `anchor.getTrackedBy().isEmpty()` → Tick
  überspringen. Spart fast alles, wenn niemand in der Nähe ist.

### Mast und Ausrichtung

- Der Spieler baut den Mast selbst. Gültige Mast-Blöcke: Zäune, Mauern, Eisengitter,
  Ketten, Endstäbe, Blitzableiter.
- Die Flagge hängt am **obersten** Mast-Block (Oberkante bündig) und zeigt quer zur
  Blickrichtung des Spielers, damit er beim Setzen auf die Fläche schaut. Optional
  `links`/`rechts`.
- Ausbaustufe: globaler **Wind pro Welt**, der langsam die Richtung wechselt; alle
  Flaggen drehen sich (interpoliert) mit.

### Entities, Persistenz und Lebenszyklus

Wie bei Sitz-Schweinen und Auto (ADR-013): **Displays sind nicht persistent**
(`setPersistent(false)`), die Flaggen-Daten liegen in der Datenbank.

- **Speicher:** Tabelle `flags` über ein neues `FlagDatabase` (async, `CompletableFuture`,
  ADR-004) mit `SQLFlag`: `id`, `uuid`, `world`, `x`, `y`, `z` (Mast-Spitze), `yaw`,
  `design`, `scale`, `createdBy`, `created`.
- **Cache:** `FlagRegistry` lädt beim Start alle Flaggen in den Speicher
  (`ConcurrentHashMap<ChunkKey, List<FlagData>>`), so wie der Home-Namen-Cache.
- **Spawnen:** `ChunkLoadEvent` → Flaggen dieses Chunks per `runAt(location, …)` spawnen.
  Beim Plugin-Start für jede gespeicherte Flagge `runAt(location, …)` und dort prüfen, ob
  der Chunk geladen ist (keine welt-weite Iteration, Folia-Regel 7).
- **Anker:** Ein Display pro Flagge ist der Anker; die übrigen sind seine Passagiere oder
  stehen an derselben Position. Die Animation läuft per
  `runOnTimer(anchor, …, retired, 1, period)` – auf Folia im richtigen Region-Thread.
  `retired` feuert, wenn der Chunk entladen wird → Timer endet, Displays sind weg
  (nicht persistent), beim nächsten Laden wird neu gespawnt.
- **Entfernen:** `/flag remove`, Abbau des obersten Mast-Blocks (`BlockBreakEvent`,
  Explosionen) sowie `/worlds delete`/`forcedelete` (alle Flaggen der Welt löschen).
- **Shutdown:** Der Scheduler wird zuerst beendet (ADR-007); die Displays verschwinden
  von selbst, weil sie nicht persistent sind.

### Bedrock (Geyser)

Bedrock sieht keine Display-Entities (siehe ADR-016). Fallback: Für Bedrock-Spieler
(`platform/BedrockPlayers`) wird an der Mast-Spitze ein **Fake-Wandbanner** gesendet –
`player.sendBlockChange(…)` plus `player.sendBlockUpdate(location, bannerState)` mit den
Mustern aus dem Entwurf. Das Banner weht auf Bedrock von selbst.
Neu senden bei `PlayerChunkLoadEvent` (Paper) und nach dem Setzen einer Flagge.
Muss mit Geyser getestet werden.

## Flaggen-Entwürfe (`flags.json`)

Mitgelieferte Entwürfe als Ressource, eigene in `plugins/CyberEnte/flags.json`
(gleiches Format, überschreibt per `id`). Zwei Formen:

```json
{
  "de": {
    "name": "Deutschland",
    "stripes": { "direction": "horizontal", "colors": ["black_concrete", "red_concrete", "yellow_concrete"] },
    "width": 15, "height": 9,
    "banner": { "base": "yellow", "patterns": [["stripe_top", "black"], ["stripe_middle", "red"]] }
  },
  "ch": {
    "name": "Schweiz",
    "palette": { "R": "red_concrete", "W": "white_concrete" },
    "rows": [
      "RRRRRRRRRR",
      "RRRRWWRRRR",
      "RRRRWWRRRR",
      "RRWWWWWWRR",
      "RRWWWWWWRR",
      "RRRRWWRRRR",
      "RRRRWWRRRR",
      "RRRRRRRRRR"
    ]
  }
}
```

- `stripes` für einfache Streifenflaggen, `palette` + `rows` für alles andere.
- `banner` (optional) ist der Bedrock-Fallback und kann später ein Flaggen-Item liefern.
- Beim Laden validieren: gleiche Zeilenlängen, bekannte Materialien, Display-Limit.
  Fehlerhafte Entwürfe werden mit Log-Warnung übersprungen.
- Mitgeliefert (entschieden): `de`, `at`, `ch` und `regenbogen`. Weitere Flaggen kann
  der Betreiber in `flags.json` ergänzen.

## Befehle und Rechte

| Befehl | Wirkung |
|---|---|
| `/flag create <design> [größe]` | Flagge am anvisierten Mast (max. 5 Blöcke) anbringen |
| `/flag remove` | Flagge am anvisierten Mast entfernen |
| `/flag list` | Flaggen in der Nähe bzw. in der Welt auflisten |
| `/flag designs` | verfügbare Entwürfe |

- Permission `cyberente.flag` mit `default: true` (entschieden): Alle Spieler dürfen
  Flaggen setzen, **ohne Limit pro Spieler**. Vorschlag zum Entfernen: `/flag remove`
  für Ersteller und OPs; wer den Mast abbaut, entfernt die Flagge ohnehin.
- Technische Grenzen in `storage.json` bleiben als Schutz: `flagMaxPerChunk`
  (Vorschlag 8), `flagMaxDisplays` (128), `flagUpdatePeriod` (4 Ticks).
- Meldungen auf Deutsch über `Message.send`.

## Neue Klassen (Vorschlag)

```
flags/
 ├─ FlagDesign            Record: id, name, Pixelraster, Banner-Fallback
 ├─ FlagDesigns           lädt/validiert flags.json (Ressource + Plugin-Ordner)
 ├─ FlagModel             Raster → Spalten-Runs → BlockDisplays (wie vehicles/CarModel)
 ├─ WaveAnimation         berechnet Transformationen pro Tick, Wetter-Parameter
 ├─ FlagRegistry          Cache + Spawn/Despawn, hält die Anker
 └─ BedrockFlagFallback   Fake-Banner für Geyser-Spieler
hibernate/mappings/SQLFlag, hibernate/database/FlagDatabase
listeners/FlagListener    ChunkLoad, BlockBreak/Explosion am Mast, PlayerChunkLoad (Bedrock)
commands/FlagCommand
```

Verdrahtung über Konstruktoren in `CyberEnte` (ADR-003).

## Umsetzung in Phasen

1. **MVP:** `de`, `at`, `regenbogen` (Streifen), `/flag create|remove|designs`, Spalten-Modell, Welle mit
   fester Stärke, DB + Chunk-Load-Respawn, Entfernen beim Mast-Abbau.
2. **Ausbau:** Pixel-Entwürfe (`rows`, damit `ch`), Wetter-abhängiger Wind, Bedrock-Fallback,
   Limits, `/flag list`, Aufräumen bei `/worlds delete`.
3. **Später:** Wind-Richtung pro Welt; Resource-Pack-Modell (Variante D) mit animierter
   Textur für Java und Geyser-Mapping für Bedrock; evtl. herstellbares Flaggen-Item.

## Entscheidungen

- Alle Spieler dürfen Flaggen setzen, kein Limit pro Spieler (nur das technische Limit
  pro Chunk).
- Mitgeliefert: Deutschland, Österreich, Schweiz, Regenbogen.

## Offene Fragen

- Darf jeder per `/flag remove` fremde Flaggen entfernen oder nur Ersteller und OPs?
- Standardgröße? Vorschlag: 15 × 9 Pixel bei 0,2 Blöcken pro Pixel = 3 × 1,8 Blöcke.
- Soll der Mast vom Plugin erzeugt werden können (z. B. `/flag create … mast:6`)?

## Testen

- Paper, Folia, Canvas: Setzen, Chunk entladen/laden, Neustart, Mast abbauen.
- Leistung: 20 Flaggen in Sichtweite, Spark-Profil; Flaggen ohne Zuschauer dürfen
  nichts kosten.
- Bedrock über Geyser: Fake-Banner sichtbar, verschwindet beim Entfernen.
