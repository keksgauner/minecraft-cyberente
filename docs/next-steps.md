# Weitermachen – Stand und nächste Schritte

Stand: 2026-12-01, Branch `fix/open-points-7` (PR #10). Diese Datei ist die Übergabe: Mit
Verweis auf sie kann die Arbeit direkt fortgesetzt werden, z. B. „mach weiter mit
docs/next-steps.md, Schritt 1“.

Pfade relativ zu `src/main/java/de/datenente/cyberente/`, wenn nicht anders angegeben.

## Nächste Punkte

Auf die Frage „Was sind die nächsten Punkte?“ gilt diese Liste, in dieser Reihenfolge. Erledigte
Punkte hier abhaken und den Stand unten anpassen.

1. [ ] **PR #10 live testen und mergen** – Checkliste in der PR-Beschreibung („Vor dem Merge“).
2. [x] **Hilfeseite `/cyberente help`** + `docs/help.md` – in PR #10 (Wunsch des Users), siehe [Schritt 1](#schritt-1-hilfeseite-cyberente-help).
3. [ ] **Zufallsrezepte-Welt fertigstellen** (Branch `wip/random-recipes`) – Plan: [Schritt 2](#schritt-2-zufallsrezepte-welt-fertigstellen).
4. [-] ~~**`/invsee` für Offline-Spieler**~~ – verworfen (User, 30.11.2026), bleibt nur online.
5. [ ] **Flaggen Phase 3** – Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item.
6. [ ] **Flaggen-Modell für Bedrock testen** (in PR #10, Pack ab v2.2.0) – das Auto ist vom User bestätigt; dazu Säulen- und Wand-Flaggen und Größe `4x2` testen, siehe `TODO.md`.
7. [ ] Zurückgestellt: Resource-Pack-Modell für Flaggen, InfoWorld, New Dimensions.

## Stand

| Was | Wo | Status |
|---|---|---|
| PR #7 (Umbau, Auto, Huhn …) | `master` | gemergt |
| PR #10: offene Punkte aus #7, Auto-Fixes, EU-Flaggen, Flaggengröße, `/sign`, Spieler-Befehle, Todesnachrichten, BossBar, Aufräumen, Doku | `fix/open-points-7` | offen, wartet auf Live-Test und Merge |
| Zufallsrezepte-Welt (nur `recipes/RandomRecipeMapping`) | `wip/random-recipes` (lokal, **nicht gepusht**, basiert auf `fix/open-points-7`) | angefangen |
| Hilfeseite `/cyberente help` + `docs/help.md` | `fix/open-points-7` (PR #10) | umgesetzt, nicht live getestet |

Die Test-Checkliste für PR #10 steht in der PR-Beschreibung („Vor dem Merge“). Das Auto
fährt (vom User bestätigt); Sitzhöhe und Modell nach dem Höhen-Fix (`c04fb07`) sind noch zu
prüfen.

## Schritt 1: Hilfeseite `/cyberente help`

**Entscheidung (User):** Befehl im Spiel **und** eine Doku-Seite. Der Befehl heißt
`/cyberente help` (nicht `/help`, das gehört Vanilla).

**Umgesetzt** (01.12.2026, in PR #10): `commands/CyberEnteCommand`, Themen in
`commands/help/HelpTopics` (zusätzlich `chat`), Test `HelpTopicsTest` (gültiges MiniMessage, jedes
Thema steht in `docs/help.md`). Die Befehlsliste baut `CyberEnte.registerCommands()` und registriert
alle Befehle über Paper-Brigadier (ADR-021). Neue Themen in `HelpTopics` **und** `docs/help.md`
eintragen. Befehle und Themen werden nach Berechtigung gefiltert (`Topic#permission`, `null` = alle). Themen heißen englisch (`flags`, `signs`, `car` …) mit deutschen Aliasen (`flaggen` …), wie bei den Befehlen. Ursprünglicher Plan:

- `commands/CyberEnteCommand`: `/cyberente [help|hilfe] [thema]`, Alias `/ce`. Ohne Argument
  bzw. mit `help` → Übersicht.
- **Übersicht:** alle Plugin-Befehle, die der Absender ausführen darf
  (`command.testPermissionSilent(sender)`), je Zeile `/befehl – Beschreibung`. Die Zeile ist
  anklickbar (`<click:suggest_command:'/befehl '>`), Hover zeigt die Nutzung (`getUsage()`).
  Die Befehle bekommt die Klasse als Liste im Konstruktor aus `CyberEnte.registerCommands()`
  (nicht über die CommandMap suchen).
- **Themen** (`/cyberente help <thema>`), kurze Anleitungen für Dinge ohne eigenen Befehl:
  `flaggen` (Mast bauen, Rechtsklick auf die Spitze, Shift = links, Linksklick abbauen),
  `schilder` (`&`-Codes, Style-Tags, `/sign`), `auto` (Steuerung W/S/A/D, Leertaste, Shift),
  `sitzen` (Treppe mit Schild daneben), `huhn` (Hähnchen auf Ackerboden), `dropchest`,
  `welten` (Welt-Gruppen mit eigenem Inventar), `tod` (Death-Skull, `/deathmessages`).
  Tab-Vervollständigung für die Themen.
- Texte als Konstanten bzw. kleine Map in der Klasse, Meldungen auf Deutsch über
  `Message.send`, Spieler-Eingaben nur als Platzhalter.
- Permission `cyberente.help` (`default: true`) in `plugin.yml`, Zeile in `docs/commands.md`.
- **`docs/help.md`:** Spieler-Anleitung mit denselben Themen (für Leute ohne Spiel offen),
  verlinkt aus `README.md` und `docs/README.md`.
- Optional ein Test, dass jedes Thema einen Text hat.

## Schritt 2: Zufallsrezepte-Welt fertigstellen

Konzept: [concepts/random-recipes.md](concepts/random-recipes.md). Entscheidungen: eigene Welt
(`chaos`) mit eigener Welt-Gruppe, nur Werkbank + Crafter, feste Zuordnung, OPs können neu
mischen. Umfang wie vorgesehen: Phase 1 + Phase 3 (Entdeckt-Liste); Phase 2 (Shift-Klick
nachbauen) bleibt offen.

Vorhanden auf `wip/random-recipes`: `recipes/RandomRecipeMapping#create(pool, seed, name)` –
mischt den Pool mit dem Seed und bildet reihum ab (`shuffled[i] → shuffled[i + 1]`): eine
Bijektion ohne Fixpunkte, deterministisch, unabhängig von der Reihenfolge des Pools.

Fehlt noch (der Entwurf dazu ging verloren, beim Neubau so umsetzen):

1. **Test** `src/test/.../recipes/RandomRecipeMappingTest`: Bijektion, keine Fixpunkte,
   gleicher Seed = gleiche Zuordnung, Reihenfolge/Duplikate egal, Pools mit 0–2 Einträgen.
2. **Config:** `StorageObject.Worlds` bekommt `boolean randomRecipes` und `Long recipeSeed`
   (`null` = Welt-Seed). `@AllArgsConstructor` durch einen expliziten Konstruktor
   `(generator, environment)` ersetzen, sonst bricht `StorageConfig#setWorld`.
   `StorageConfig#setRandomRecipes(world, enabled, seed)` → `false`, wenn die Welt nicht in
   `storage.json` steht.
3. **`recipes/RandomRecipes`** (Service): Pool beim Start aus `Bukkit.recipeIterator()`
   (Ergebnis-`Material`, ohne Luft; eigene Items wie das halbe Brot zählen über ihr Material),
   Zuordnung pro Welt lazy berechnen und cachen, Cache bei `reshuffle` leeren. Beim Start und
   beim Einschalten warnen, wenn die Welt in keiner eigenen Welt-Gruppe ist
   (`StorageConfig#getWorldGroupKey(world) == null`) – sonst lassen sich Items aus der
   Zufallswelt mitnehmen.
4. **`listeners/RandomRecipeListener`:**
   - `PrepareItemCraftEvent`: Welt des Spielers ist Zufallswelt und es gibt ein Ergebnis →
     `inventory.setResult(new ItemStack(mapped, min(menge, maxStack)))`.
   - `CraftItemEvent`: Shift-Klick und `CONTROL_DROP` abbrechen (Vanilla rechnet dann neu),
     mit Hinweis. Sonst die Entdeckung merken (Original aus `event.getRecipe().getResult()`).
   - `CrafterCraftEvent`: `setResult(mapped)` für die Welt des Blocks.
   - Folia: alle Events kommen im richtigen Thread, kein Scheduler nötig.
5. **Entdeckungen:** im PDC des Spielers als Liste `welt:ORIGINAL:ERGEBNIS`; beim Anzeigen
   nur Einträge, die zur aktuellen Zuordnung passen (nach `reshuffle` veraltet).
6. **`commands/RecipesCommand`:** `/recipes` (eigene Entdeckungen in der aktuellen Welt,
   Item-Namen über `Component.translatable(material.translationKey())`),
   `/recipes reshuffle <welt> [seed]` (schaltet ein und mischt neu, ohne Seed zufällig),
   `/recipes disable <welt>`. Permissions `cyberente.recipes` (`true`),
   `cyberente.recipes.admin` (`op`).
7. **Doku:** `commands.md`, `features.md`, `configuration.md` (`randomRecipes`,
   `recipeSeed`), Konzept-Status, TODO.

Welt anlegen (Paper/Canvas): `/worlds generate chaos NORMAL NONE`, dann
`/worlds group chaos add chaos`, dann `/recipes reshuffle chaos`.

## Danach (aus der TODO, bewusst zurückgestellt)

- Flaggen Phase 3: Wind-Richtung pro Welt, Resource-Pack-Modell, evtl. Rezept.
- Auto und Flaggen als Resource-Pack-Modelle (auch für Bedrock), InfoWorld, New Dimensions.
- Live-Tests auf Paper, Folia, Canvas, mit Geyser und gegen MariaDB.

## Arbeitsweise im Repo

- **Branches:** Arbeit für PR #10 auf `fix/open-points-7`; neue größere Themen nach
  Absprache auf eigenem Branch. Der User wollte „alles in einen PR“ für #10.
- **Build:** `./gradlew build` führt `spotlessApply` und die JUnit-Tests aus. Reine Logik
  (ohne Server) bekommt Tests unter `src/test/java`; `folia-api` ist im Test-Classpath.
- **Commits:** GPG-signiert (`commit.gpgsign=true`). Läuft die Passphrase-Abfrage ab, schlägt
  der Commit fehl – den User bitten, GPG zu entsperren, nicht unsigniert committen.
  Ein Thema pro Commit; jeden Commit bauen können (bei Bedarf in einem `git worktree` prüfen).
- **PRs:** Die `gh`-CLI ist nicht installiert. PRs über die GitHub-API anlegen bzw. ändern;
  das Token liefert `git credential fill` (derselbe Zugang wie `git push`), nie ausgeben.
- **Befehle** werden über Paper-Brigadier registriert (ADR-021): neue Befehle in `registerCommands()` in die Liste, bei festen Werten `TreeCommand` implementieren (Bedrock zeigt Literale als Auswahl).
- **Befehlsnamen:** Hauptbefehle englisch, Kurzformen und Aliase dürfen deutsch sein (Wunsch des Users).
- **Meldungen** an Spieler auf Deutsch über `Message.send`/`Message.text`, Spieler-Eingaben
  und Namen nur als Platzhalter (keine MiniMessage-Injection). Logs auf Englisch.
- **Sonderzeichen** (Symbole wie `\u2588` für `/ci`, `\u00B7`, `\u2013`, Glyphen) in
  String-/Char-Literalen und JSON-Ressourcen immer als Unicode-Escape schreiben, nie direkt –
  so bleibt der Code sichtbar und geht beim Kopieren nicht verloren. Umlaute und Kommentare
  dürfen bleiben. `SourceCharactersTest` prüft das.
- **Folia:** Regeln in [folia.md](folia.md). Welt- und Entity-Zugriffe nur im Thread der
  Region bzw. Entity (`runAt`, `runOn`), DB nur asynchron (ADR-004), Antwort an den Spieler per
  `runOn(player)`.
- **Doku mitpflegen:** `commands.md`, `features.md`, `configuration.md`, Konzept-Status,
  `TODO.md`, bei Architektur-Änderungen `architecture.md` und ein ADR in `decisions.md`.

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
- Im selben Arbeitsverzeichnis wurde parallel gearbeitet (Commits, Branch-Wechsel). Vor
  Commits `git status` und `git log` prüfen.
