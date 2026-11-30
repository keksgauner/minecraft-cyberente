# Konzept: Flaggen

Status: **umgesetzt** (Phase 1 und 2, Bedrock-Modell aus dem Resource Pack ungetestet) – Phase 3 offen. TODO-Eintrag: „Flaggen – Länderflaggen, die im Wind wehen“.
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

- Der Spieler baut den Mast selbst. Drei Arten (`FlagMount`, `FlagMasts.mountFor`):
  - **Mast** (`post`): oberster Block aus Zäunen, Mauern, Eisengittern, Ketten, Endstäben oder
    Blitzableitern, beliebige Seite angeklickt. Das Tuch beginnt 0,15 Blöcke neben der Mastmitte.
  - **Säule** (`pillar`): Oberseite des obersten von mindestens 3 übereinanderliegenden vollen
    Blöcken (fest und lichtundurchlässig: Stein, Bretter, Wolle …; kein Glas, keine Stufen,
    Treppen oder Laub). Das Tuch beginnt an der Blockkante.
  - **Wand** (`wall`): Seitenfläche eines vollen Blocks in einer mindestens 3 Blöcke hohen Wand
    (der angeklickte Block zählt mit). Die Flagge ragt senkrecht aus der angeklickten Fläche
    heraus, die Oberkante liegt bündig mit der Oberkante des Blocks.
- Reihenfolge: Mast-Spitze vor Säule (nur Oberseite) vor Wand (nur Seitenflächen).
- Mast und Säule: Die Flagge hängt an der Oberkante und zeigt quer zur Blickrichtung des
  Spielers, damit er beim Setzen auf die Fläche schaut (Shift = andere Seite).
- Pro Block eine Flagge, auch an Wänden (eine zweite Seite desselben Blocks ist belegt).
- Platz: Das Tuch darf in Ruhe nur durch durchlässige Blöcke hängen (Luft, Pflanzen, Fackeln …), sonst wird die Flagge nicht gesetzt („Hier ist kein Platz“). Bei Zaun-Masten zählt der Mast selbst nicht; an den Rändern gelten 0,05 Blöcke Toleranz. Beim Wehen kann das Tuch weiter leicht in Nachbarblöcke ragen. Geprüft wird nur beim Setzen, bestehende Flaggen bleiben.
- Die Flagge fällt ab, wenn ihr Block abgebaut wird; bei einer Säule auch, wenn einer der zwei
  Blöcke darunter fehlt. Beim Spawnen wird geprüft, ob der Halt noch da ist
  (`FlagMasts.isValid`). Wird eine Wand rundherum abgebaut, bleibt die Flagge am letzten Block.
- Ausbaustufe: globaler **Wind pro Welt**, der langsam die Richtung wechselt; alle
  Flaggen drehen sich (interpoliert) mit.

### Flaggen-Item (entschieden)

Platziert wird eine Flagge mit einem **eigenen Item**. Alle Angaben zur Flagge stehen in
den Item-Daten; der Befehl ist nur noch eine Quelle für das Item.

**Aussehen:** Das Item ist ein Vanilla-**Banner** mit den Mustern aus dem Entwurf
(`banner` in `flags.json`, siehe unten). So sieht man im Inventar schon, welche Flagge es
ist – auch auf Bedrock. Name und Lore als Komponenten (nicht die Legacy-APIs aus N6):

```
Flagge: Deutschland
  Größe: 3 × 1,8 Blöcke
  Rechtsklick auf die Spitze eines Fahnenmasts
```

**Item-Daten** im `PersistentDataContainer` des Items:

| Schlüssel | Typ | Inhalt |
|---|---|---|
| `cyberente:flag_design` | String | Entwurfs-ID, z. B. `de` |
| `cyberente:flag_scale` | Double | Blöcke pro Pixel, Standard `0.2` |
| `cyberente:flag_version` | Integer | Format-Version der Item-Daten (`1`), für spätere Änderungen |

- Woran das Plugin das Item erkennt: Es hat `flag_design`. Material, Name und Lore sind
  nur Anzeige – umbenannte Items funktionieren weiter, ein normales Banner ohne die
  Daten wird nie zur Flagge.
- Gleiche Flaggen (gleiche Daten) stapeln sich wie Banner (max. 16).
- Kapselung in `flags/FlagItem`: `create(design, scale)`, `read(ItemStack)` →
  `Optional<FlagItemData>`; nur diese Klasse kennt die Schlüssel.

**Platzieren** (`PlayerInteractEvent`, Rechtsklick auf einen Block):

1. Item in der Hand hat `flag_design`? Sonst nichts tun.
2. Event **immer abbrechen**, damit kein normales Banner gesetzt wird.
3. Angeklickter Block ist ein gültiger Mast-Block und der oberste seiner Säule?
   Sonst Hinweis „Nur an der Spitze eines Fahnenmasts“.
4. Entwurf noch vorhanden, Chunk-Limit frei, keine andere Flagge am Mast?
5. Flagge anlegen (Ausrichtung nach Blickrichtung, siehe oben), im Survival ein Item
   aus dem Stapel verbrauchen.

Zusätzlich `BlockPlaceEvent` abbrechen, falls ein Flaggen-Item doch als Banner gesetzt
würde (z. B. durch einen Werfer), und Flaggen-Items als Zutat sperren – sonst landen sie
im Webstuhl oder auf einem Schild (Craft-/Webstuhl-Ergebnis leeren).

**Entfernen gibt das Item zurück:** Mit dem Mast-Abbau oder `/flag remove` droppt ein
Flaggen-Item mit denselben Daten (Design und Größe aus der DB). Bei `/worlds delete`
nicht.

**Mit der Hand abbauen (entschieden):** Eine Flagge lässt sich wie ein Banner einfach
abschlagen – mit leerer Hand oder jedem Item, ohne Werkzeug.

- Displays haben keine Hitbox. Ein unsichtbares `Interaction`-Entity, so groß wie das
  Tuch (nicht persistent, wie die Displays), macht die Flagge anklickbar. Es bewegt sich
  nicht mit der Welle – die Hitbox ist das ruhende Rechteck der Flagge.
- **Linksklick** = abbauen: sofort, wie bei einem Banner. Item droppt an der Flagge,
  dazu Abbau-Geräusch und Partikel eines Banners. Im Kreativmodus kein Drop.
  Jeder darf jede Flagge abbauen (siehe Entscheidungen).
- Erkennen über `PrePlayerAttackEntityEvent` (Paper) bzw. den Angriff auf das
  `Interaction`-Entity – beim Umsetzen prüfen, welches Event für `Interaction` zuverlässig
  feuert.
- Folia: Das Event kommt im Thread des Spielers; Flagge und Spieler liegen in Reichweite,
  also in derselben Region. Entfernen trotzdem per `runAt(flaggenOrt, …)`, damit es
  immer im richtigen Thread passiert.
- **Rechtsklick:** Info im Chat (Land, Größe, wer sie gesetzt hat).
- **Bedrock:** Ob Geyser `Interaction`-Entities weitergibt, ist ungeklärt. Sonst bleiben
  `/flag remove` und der Mast-Abbau.

**Unbekannter Entwurf:** Wurde ein Entwurf aus `flags.json` entfernt, lässt sich das Item
nicht mehr platzieren (Meldung). Bereits gesetzte Flaggen mit diesem Entwurf werden mit
Log-Warnung nicht gespawnt, bleiben aber in der DB.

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
- **Entfernen:** mit der Hand abschlagen (Linksklick), `/flag remove`, Abbau des obersten
  Mast-Blocks (`BlockBreakEvent`, Explosionen) – jeweils mit Item-Drop – sowie
  `/worlds delete`/`forcedelete` (alle Flaggen der Welt löschen, ohne Drop).
- **Shutdown:** Der Scheduler wird zuerst beendet (ADR-007); die Displays verschwinden
  von selbst, weil sie nicht persistent sind.

### Bedrock (Geyser)

Bedrock sieht keine Display-Entities (siehe ADR-016). Stattdessen steht an der Mast-Spitze
ein unsichtbarer **Marker-Rüstungsständer** (`flags/BedrockFlagModel`), der das Item
`cyberente:flag_<id>` (Basis `minecraft:paper`) auf dem Kopf trägt. Geyser bildet es auf ein
Bedrock-Item mit Attachable aus dem [Resource Pack](https://github.com/keksgauner/minecraft-cyberente-resource-pack)
ab (ab v2.2.0, `scripts/generate_flags.py`), das die Flagge zeichnet und wehen lässt.

- Der Ständer schaut in Flaggenrichtung (`FlagData.yaw`), die Geometrie hängt vom Ursprung
  (Mitte der Mast-Oberseite) nach unten und zeigt nach vorne. Das Pack ist für
  0,2 Blöcke pro Pixel (`mittel`) gebaut, andere Größen skaliert das `SCALE`-Attribut.
  Der Ständer wird entlang der Flaggenrichtung so verschoben, dass das Tuch an derselben Stelle
  beginnt wie auf Java (Mast, Säule, Wand). Gestreckte Flaggen (`4x2`) skaliert Bedrock nur
  gleichmäßig nach der Länge, das Seitenverhältnis bleibt dort das des Entwurfs.
- `setVisibleByDefault(false)`: Java-Spieler sehen ihn nie, Bedrock-Spieler bekommen ihn per
  `showEntity` – beim `PlayerChunkLoadEvent` und kurz nach dem Spawnen der Flagge.
- **Nur mitgelieferte Entwürfe** sind im Pack. Entwürfe aus `plugins/CyberEnte/flags.json`
  (neu oder ersetzt) sind auf Bedrock nicht zu sehen.
- Früher gab es ein Fake-Wandbanner (`sendBlockChange` + `sendBlockUpdate`). Das geht mit
  Geyser-Spigot nicht: Geyser liest den Block für Block-Entity-Daten aus der echten Welt
  (Luft) und verwirft die Banner-Daten, Bedrock zeigte ein schwarzes Banner.

### Umsetzung – Abweichungen und Ergänzungen

- **Welle als Kette:** Statt einer seitlichen Auslenkung pro Spalte bekommt jede Spalte nur
  einen Winkel (`WaveAnimation.angles`), die Spalten werden aneinandergehängt
  (`WaveAnimation.chain`). So bleibt das Tuch gleich lang und es entstehen keine Lücken.
  Wind: ruhig / Regen / Gewitter (`WaveAnimation.CALM|RAIN|STORM`).
- **Links/rechts:** Die Flagge hängt rechts vom Spieler, beim Setzen mit **Shift** links.
  Gespeichert wird als `yaw` die Richtung, in die die Flagge zeigt (Vielfaches von 90°).
- **Hitbox:** mehrere `Interaction`-Entities nebeneinander (je ≤ 0,6 Blöcke breit), weil eine
  Interaction so tief wie breit ist.
- **Fehlender Mast:** Ist der Mast-Block beim Spawnen weg (z. B. per WorldEdit), wird die
  Flagge entfernt und das Item droppt.
- **Kolben** dürfen einen Mast mit Flagge nicht verschieben.
- **DB-Fehler beim Setzen:** Die Flagge wird wieder abgebaut, das Item droppt, der Spieler
  bekommt eine Meldung. Solange die Flaggen beim Start noch nicht geladen sind (DB nicht
  erreichbar), lässt sich keine Flagge setzen; das Laden wird alle 30 s wiederholt.
- `cyberente.flag` gilt auch für `/flag item` (frei für alle, offene Frage unten damit
  vorerst so beantwortet).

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
- `banner` ist **Pflicht**: Daraus entsteht das Flaggen-Item. Für die Schweiz z. B. rote Basis mit weißem Kreuz
  (`straight_cross` + roter Rand), für den Regenbogen die Streifen so gut es die
  6 Muster-Ebenen erlauben.
- Beim Laden validieren: gleiche Zeilenlängen, bekannte Materialien, Display-Limit.
  Fehlerhafte Entwürfe werden mit Log-Warnung übersprungen.
- Mitgeliefert (entschieden): `de`, `at`, `ch` und `regenbogen`, dazu (entschieden) die Flaggen
  aller 27 EU-Staaten; Wappen sind bei 15 × 10 Pixeln stark vereinfacht. Weitere Flaggen kann
  der Betreiber in `flags.json` ergänzen.

## Befehle und Rechte

| Befehl | Wirkung |
|---|---|
| `/flag item <design> [größe] [anzahl]` | gibt sich selbst Flaggen-Items |
| `/flag give <spieler> <design> [größe] [anzahl]` | gibt anderen Flaggen-Items (OP) |
| `/flag remove` | Flagge am anvisierten Mast entfernen (Item droppt) |
| `/flag list` | Flaggen in der Nähe bzw. in der Welt auflisten |
| `/flag designs` | verfügbare Entwürfe |

- Permission `cyberente.flag` mit `default: true` (entschieden): Alle Spieler dürfen
  Flaggen setzen, **ohne Limit pro Spieler**. Entfernen per `/flag remove` darf ebenfalls
  **jeder** (entschieden); wer den Mast abbaut, entfernt die Flagge ohnehin.
- `/flag give` braucht `cyberente.flag.give` (`default: op`).
- `[größe]` als `klein`/`mittel`/`groß` (0,13 / 0,2 / 0,3 Blöcke pro Pixel) **oder
  (entschieden) die Länge in Blöcken**, 1–8 (`4`, `2,5`); die Höhe folgt dem Seitenverhältnis
  des Entwurfs. Die Obergrenze verhindert riesige Flaggen.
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
 ├─ FlagItem              Item bauen/lesen, PDC-Schlüssel (einzige Stelle)
 ├─ FlagRegistry          Cache + Spawn/Despawn, hält Anker und Interaction-Entities
 └─ BedrockFlagModel      Rüstungsständer mit Pack-Modell für Geyser-Spieler
hibernate/mappings/SQLFlag, hibernate/database/FlagDatabase
listeners/FlagListener    Platzieren (Interact), Klick auf Interaction, ChunkLoad,
                          BlockBreak/Explosion am Mast, Webstuhl/Craften sperren,
                          PlayerChunkLoad (Bedrock)
commands/FlagCommand
```

Verdrahtung über Konstruktoren in `CyberEnte` (ADR-003).

## Umsetzung in Phasen

1. **MVP:** `de`, `at`, `regenbogen` (Streifen), Flaggen-Item mit `/flag item|give`,
   Platzieren per Rechtsklick, Abbauen mit der Hand (`Interaction`-Entity),
   `/flag remove|designs`, Spalten-Modell, Welle mit fester
   Stärke, DB + Chunk-Load-Respawn, Entfernen beim Mast-Abbau mit Item-Drop.
2. **Ausbau:** Pixel-Entwürfe (`rows`, damit `ch`), Wetter-abhängiger Wind, Bedrock-Fallback,
   Limits, `/flag list`, Aufräumen bei `/worlds delete`.
3. **Später:** Wind-Richtung pro Welt; Resource-Pack-Modell (Variante D) mit animierter
   Textur für Java und Geyser-Mapping für Bedrock; evtl. Rezept für das Flaggen-Item.

## Entscheidungen

- Alle Spieler dürfen Flaggen setzen, kein Limit pro Spieler (nur das technische Limit
  pro Chunk).
- Mitgeliefert: Deutschland, Österreich, Schweiz, Regenbogen und alle 27 EU-Staaten.
- Jeder darf jede Flagge entfernen.
- Standardgröße: 15 × 9 Pixel bei 0,2 Blöcken pro Pixel = **3 × 1,8 Blöcke**.
- Platziert wird mit einem **Flaggen-Item**; Design und Größe stehen in den Item-Daten.
- Flaggen lassen sich **mit der Hand abbauen** (Linksklick, sofort, Item droppt).

## Offene Fragen

- ~~Wie kommen Spieler an das Item?~~ Entschieden: frei per `/flag item` (wie vorgeschlagen).
- ~~Soll der Mast vom Plugin erzeugt werden?~~ Entschieden: nein, Spieler bauen den Mast selbst.

## Testen

- Item: Platzieren am Mast, daneben, auf normalem Block; umbenanntes Item; normales Banner
  ohne Daten; Werfer; Webstuhl; Abbau gibt das gleiche Item zurück (stapelt mit dem alten).
- Abbauen mit der Hand: leere Hand, mit Schwert, im Kreativmodus (kein Drop), zwei
  Spieler gleichzeitig (nur ein Drop); Bedrock über Geyser.

- Paper, Folia, Canvas: Setzen, Chunk entladen/laden, Neustart, Mast abbauen.
- Leistung: 20 Flaggen in Sichtweite, Spark-Profil; Flaggen ohne Zuschauer dürfen
  nichts kosten.
- Bedrock über Geyser: Flaggen-Modell aus dem Resource Pack sichtbar, weht, verschwindet beim Entfernen; Java-Spieler sehen den Rüstungsständer nicht.

## Größe: Länge × Höhe

`/flag item de 4x2` (auch `4×2`, `2,5x1,5`): 4 Blöcke lang, 2 Blöcke hoch, das Bild wird
gestreckt. Länge 1–8, Höhe 0,5–6 Blöcke. Daneben gelten weiter `klein`/`mittel`/`groß` und eine
einzelne Zahl (Länge, Höhe nach dem Seitenverhältnis).

- Gespeichert als zwei Werte: `scale` (Blöcke pro Pixel entlang der Flagge, Spaltenbreite) und
  `scaleY` (Blöcke pro Pixel von oben nach unten). Im Item steht `flag_scale_y` nur bei
  gestreckten Flaggen, ohne gilt `scaleY = scale` (alte Items bleiben gültig und stapelbar).
- Datenbank: Spalten `scaleY` und `mount` in `flags`, nullable. Hibernate legt sie beim Start
  an (`hbm2ddl` UPDATE); `null` heißt bei alten Flaggen `scaleY = scale` und `post`.
