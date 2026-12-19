# Weitermachen – Stand und nächste Schritte

Stand: 2026-12-18. Diese Datei ist die Übergabe: Mit Verweis auf sie kann die Arbeit direkt
fortgesetzt werden. Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Nächste Punkte

Auf die Frage „Was sind die nächsten Punkte?“ gilt diese Liste, in dieser Reihenfolge. Erledigte
Punkte entfernen und den Stand anpassen.

1. **Version 3.0.0 fertig testen** – offene Testpunkte in [TODO.md](../TODO.md); Resource Pack
   `v3.0.2` (Release vorhanden) auf dem Server tauschen.
2. **Schnellmenü fertig testen** – `/menu` öffnet auf Bedrock; offen: Untermenüs, Quick Actions
   (Datapack, Neustart nötig), Menü-Item, Umstellung auf `paper-plugin.yml` (ADR-024); Prüfpunkte im [Konzept](concepts/quick-menu.md#noch-zu-prüfen-live) und in PR #11 (gemergt).
3. **Version 3.2.0 live testen** – PR #15 (Branch `feat/updater-startup-check`): Updater standardmäßig aus (`enabled`), Geheimnisse in `updater.secrets` (`useSecret`/`secretKey`), Quellen `url` und `geysermc` (ADR-028), Pack-Prompt in `updater.json` und SHA-1-Erkennung (ADR-029), Prüfung beim Start und alle 480 min, automatisch nur Einträge mit `autoUpdate: true` (Standard Resource Pack Java + Bedrock, ADR-027), sonst Installation per
   `/cyberente update install <ziel|all>`, Fremd-Plugins aus `updater.json` (Modrinth), Resource Pack (Java beim
   Join, Bedrock zu Geyser), Neustart-Hinweis, `/cyberente restart` (ADR-026); Testpunkte in [TODO.md](../TODO.md).
   Ein Server mit 3.1.0 lädt das nächste Release noch selbst herunter (dort gibt es den
   automatischen Download noch). Für Bedrock-Installationen braucht das Pack-Release `SHA256SUMS.txt`.
4. **Automatische Updates mit Neustart prüfen** – Branch `feat/updater-auto-install` (noch kein PR, ADR-030):
   Hauptschalter `enabled` aus, an jedem Eintrag `notify`, `autoUpdate`, `majorUpdates`, `requireChecksum`
   (Standard an, `false` = auch ohne Prüfsumme, alle Quellen) und `preReleases` (Liste der Arten, Standard `[]`),
   alle ausdrücklich in der Datei; `autoRestart` mit zwei Schaltern
   `emptyServer` (nach `emptyDelaySeconds` 60) und `countdown` (180 s) (wartet auf `CriticalWork`); `updater.secrets` statt `secrets.json`,
   `updater-lock.json` statt `updater-state.json`; `configVersion` 7, Migration ergänzt nur fehlende Schlüssel; Schalter per
   `/cyberente update enable|disable|notify|autoupdate|installmissing|prereleases|majorupdates|autorestart`. Testpunkte in [TODO.md](../TODO.md).
5. **Fehlende Plugins installieren prüfen** (3.4.0/3.5.0, ADR-031/032): `installMissing` an den Einträgen von
   `plugins` (Standard nur Geyser, Floodgate, ViaVersion, ViaBackwards; `configVersion` 9), Befehl
   `/cyberente update installmissing`, Übersicht `/cyberente update [help]`; Testpunkte in [TODO.md](../TODO.md).
6. **Backups, `update info`, `check` installiert prüfen** (3.6.0, ADR-033): `backupRetentionDays` (`configVersion` 10),
   `/cyberente update info <eintrag>` mit anklickbaren Schaltern (Bedrock: Formular), `check` installiert danach
   Einträge mit `autoUpdate`; Testpunkte in [TODO.md](../TODO.md).
7. **Server-Software per Befehl prüfen** (3.7.0, ADR-034): `/cyberente update server [check]`,
   `server install [<version> [confirm]]`, `info server`, `server.preReleases` (`configVersion` 11); Paper und Folia
   lokal geprüft (ohne Installation), Testpunkte in [TODO.md](../TODO.md).
8. **`config.json` prüfen** (3.8.0, ADR-035): beim ersten Start übernimmt sie die Schalter, Flaggen-Grenzen und
   `restart.mode` aus `storage.json` (Log-Meldung, `storage.json` danach ohne diese Schlüssel); Werte wie
   `flags.maxLength`, `homes.maxHomes`, `maxSpeedKmh` (seit 3.9.1 in `vehicle.json`) nach einem Neustart wirksam.
9. **Spieler-Befehle prüfen** (3.8.0, ADR-036): `/spawn`, `/setspawn`, `/tp`, `/tpa`/`/tpahere`/`/tpaccept`/`/tpdeny`
   (Bedrock-Formular, Countdown, Abbruch beim Gehen), `/heal`, `/feed`, `/god`, `/vanish` (Leuchten, leise Kisten);
   seit 3.8.1: `/spawn` mit Countdown, alter `/tpa`-Knopf nimmt eine ersetzte Anfrage nicht an, Trichter unter leiser Kiste;
   Testpunkte in [TODO.md](../TODO.md).
10. **Hupe prüfen** (3.8.0/3.9.0, ADR-037): alle sechs Hupen (Klassisch, Melodie, Martinshorn, Lkw, Fahrradklingel,
    Bootshupe) klingen im Auto für alle in der Nähe, Leertaste gedrückt halten spielt die Folge nicht doppelt;
    seit 3.9.1: `/car horn` und `/car color` zeigen die Auswahl (Java Chat-Liste, Bedrock Formular), `/menu` → Auto
    hat „Losfahren“, „Farbe wählen“, „Hupe wählen“, beim Wählen hört nur man selbst die Hupe.
    Seit 3.9.4 (ADR-041): `/car model` (fünf Modelle) – sitzt der Fahrer im Auto, Kopf nicht im Dach, Räder auf dem
    Boden, Bedrock-Modell (Pack 3.0.6) passt zum Java-Modell; `/car color blue` lackiert das Auto sofort um und fährt
    nicht mehr los, `/car` nimmt Modell, Farbe und Hupe; das Auto-Menü zeigt die aktuelle Wahl.
    Seit 3.9.5: Sportwagen spürbar schneller als Bus; Fahrer sitzt links; Rechtsklick auf das Auto setzt andere auf
    die freien Plätze, fahren die Mitfahrer ruckelfrei mit (auch in Kurven, an Stufen, Java und Bedrock), Shift steigt
    aus ohne das Auto zu entfernen, „Das Auto ist voll“. Seit 3.9.6: Lenken ohne Flackern (Java), Karosserie hängt
    nicht sichtbar hinterher.
    Eigene Hupen-Sounds (ADR-040, ab Pack 3.0.4, Namen `cyberente:vehicle/horn.<art>`): Java mit geladenem Pack und Bedrock hören die Sounds aus
    dem Pack (auch beim Wählen), Java ohne Pack weiter die Tonfolge; klingen die Sounds passend, kommen sie auf Bedrock
    über Geyser an?
11. **Kompakte Updater-Ausgabe prüfen** (3.9.0, gemergt #34, ADR-038): `/cyberente update`
    nur Einträge mit Update (Klick installiert, Hover Details; Bedrock: Befehl als Text), alles aktuell = eine Zeile,
    `list [seite]` mit Blättern, Sammelzeile nach automatischen Installationen, Join-Hinweis; `info`/`server check`
    mit Hover. Danach die übrigen langen Ausgaben (Hilfen) laut „Chat entlasten“ in [TODO.md](../TODO.md).
12. **Zufallsrezepte-Welt** – [Plan](#plan-zufallsrezepte-welt).
13. **Flaggen Phase 3** – Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item.
14. Zurückgestellt: Auto als Item-Model für Java, InfoWorld, New Dimensions.

## Stand

| Was | Wo | Status |
|---|---|---|
| Plugin 3.0.0: Auto, EU-Flaggen, `/sign`, Spieler-Befehle, Todesnachrichten, BossBar, `/cyberente help`, `/gm`, Befehle über Brigadier, Cheat-Sperre per Config, Spielertexte in `messages.json`, Hilfe in `help.json` | `master` (PR #10, Tag `v3.0.0`) | gemergt, läuft auf dem Server; einzelne Testpunkte offen |
| Resource Pack 3.0.2: Auto auf Bedrock mit sichtbarem Fahrer und neuen Texturen, Brot-Texturen, hellere, leicht leuchtende Flaggen auf Bedrock | `master` (Release `v3.0.2`) | auf dem Server tauschen; nächstes Pack-Release bringt `SHA256SUMS.txt` |
| Version 3.1.0: Schnellmenü `/menu` + Quick-Actions-Datapack + Menü-Item, `paper-plugin.yml`, Updater mit periodischer Prüfung und automatischem Download | `master` (Tag `v3.1.0`) | `/menu` öffnet live auf Bedrock, Rest nicht live getestet |
| Version 3.2.0: Updater prüft beim Start und alle 8 h, Installation per Befehl, automatisch für Einträge mit `autoUpdate` (Standard an); Fremd-Plugins (Modrinth/GitHub) und Resource Pack über `updater.json`, Java-Pack beim Join, Neustart-Hinweis, `/cyberente restart`, `restart.mode` (ADR-026) | `feat/updater-startup-check` (PR) | umgesetzt, Unit-Tests lokal, Ergebnis der CI im PR, nicht live getestet |
| Updater: Schalter `notify`, `autoUpdate`, `majorUpdates`, `requireChecksum` an jedem Eintrag (Standard an, Hauptschalter aus), `preReleases` als Liste der Arten, `autoRestart` (`emptyServer`, `countdown`), `updater.secrets`, `updater-lock.json`, Schalter per Befehl, `configVersion` 7 (ADR-030) | `feat/updater-auto-install` | umgesetzt, Unit-Tests lokal grün, nicht live getestet |
| Updater: fehlende Plugins mit `installMissing` installieren, `configVersion` 8 (ADR-031), Version 3.4.0 | `master` (gemergt #20, Release `v3.4.0`) | Unit-Tests und CI grün, nicht live getestet |
| Updater: `installMissing` nur für den Kern (`configVersion` 9), Befehl `installmissing`, Übersicht `/cyberente update [help]`, `/cyberente update`/`restart` in `/cyberente help` (ADR-032), Version 3.5.0 | `master` (gemergt #22, Release `v3.5.0`) | Unit-Tests und CI grün, nicht live getestet |
| Updater: Backups aufräumen (`backupRetentionDays`, `configVersion` 10), `/cyberente update info <eintrag>`, `check` installiert Einträge mit `autoUpdate` (ADR-033), Version 3.6.0 | `master` (gemergt #24, Release `v3.6.0`) | Unit-Tests und CI grün, nicht live getestet |
| Updater: Server-Software Paper/Folia nur per Befehl (Patch oder neue Minecraft-Version mit Bestätigung, Jar unter ihrem Namen ersetzt, `server.preReleases`, `configVersion` 11, ADR-034), Version 3.7.0 | `master` (gemergt #26, Release `v3.7.0`) | Unit-Tests und CI grün, Prüfen/Info lokal auf Paper und Folia, Installation nicht live getestet |
| Einstellbare Werte in `config.json` (`configVersion` 1, Umzug der Schalter/Flaggen-Grenzen/`restart.mode` aus `storage.json`, ADR-035), Version 3.8.0 | `master` (gemergt #28, Release `v3.8.0`) | Unit-Tests und CI grün, nicht live getestet |
| Spieler-Befehle `/spawn`, `/setspawn`, `/tp`, `/tpa` (+ `/tpahere`, `/tpaccept`, `/tpdeny`, Bedrock-Formular), `/heal`, `/feed`, `/god`, `/vanish` (ADR-036), Version 3.8.0 | `master` (gemergt #29, Release `v3.8.0`) | Unit-Tests und CI grün, nicht live getestet |
| Hupe als Tonfolge, zwei Arten (Klassisch/Melodie), `/vehicle horn` + Knopf im `/menu` (ADR-037), Version 3.8.0 | `master` (gemergt #30, Release `v3.8.0`) | Unit-Tests und CI grün, nicht live getestet |
| Befunde der Codeprüfung 3.8.0: leise Kisten ohne Dupe/Verlust (Verrechnen bzw. Rückgängig am Spieler, keine Shulker in Shulker), `/tpa`-Knöpfe mit Anfrage-Nummer, AFK-Meldungen verraten Vanish nicht, `/spawn` mit Countdown (`teleport.spawnWarmupSeconds`, OPs sofort), Version 3.8.1 | `master` (gemergt #32, Release `v3.8.1`) | Unit-Tests und CI grün, nicht live getestet |
| Kompakte Updater-Ausgabe: `/cyberente update` nur Einträge mit Update, `list [seite]`, Sammelzeile der automatischen Installationen, Bedrock-Befehle als Text (ADR-038) | `feat/updater-chat-compact` (kein PR) | Unit-Tests lokal grün, nicht live getestet |
| Kompakte Updater-Ausgabe (ADR-038), drei Hupen Martinshorn/Lkw/Fahrradklingel + Bootshupe, `/vehicle horn` schaltet der Reihe nach, Aliase `/car` und `/a`, Version 3.9.0 | `master` (gemergt #34, #35, Release `v3.9.0`) | Unit-Tests und CI grün, nicht live getestet |
| Hupe/Farbe auswählen (Chat-Liste, Bedrock-Formular), Auto-Menü aufgeteilt, Version 3.9.1 | `master` (gemergt #36, Release `v3.9.1`) | Unit-Tests und CI grün, nicht live getestet |
| `storage.json` → `worlds.json`, Auto-Einstellungen in `vehicle.json` (ADR-039), Version 3.9.1 | `master` (gemergt #37, Release `v3.9.1`) | Unit-Tests und CI grün, nicht live getestet |
| Flagge auch weiter unten am Mast (jeder Mast-Block, nicht nur die Spitze), Version 3.9.1 | `master` (gemergt #38, Release `v3.9.1`) | Unit-Tests und CI grün, nicht live getestet |
| Eigene Hupen-Sounds aus dem Resource Pack (`packSound`, ADR-040), Pack: `generate_sounds.py`, Version 3.9.1 | `master` (gemergt #39, Release `v3.9.1`), Pack-Release `v3.0.3` | Unit-Tests und CI grün, nicht live getestet |
| Hupen-Sounds heißen `cyberente:vehicle/horn.<art>` (`vehicle.json` `configVersion` 2), Pack 3.0.4, Version 3.9.2 | `master` (Release `v3.9.2`), Pack-Release `v3.0.4` | Unit-Tests und CI grün, nicht live getestet |
| `/vehicle`: alles englisch, nichts doppelt (`color <color>`, `horn <kind>`, Farben nur über `color`), Version 3.9.3 | `master` (gemergt #42, Release `v3.9.3`) | Unit-Tests und CI grün, nicht live getestet |
| Längere Melodie-Hupe (2,5 s, `configVersion` 3, Pack 3.0.5), Version 3.9.3 | `master` (gemergt #43, Release `v3.9.3`), Pack-Release `v3.0.5` | Unit-Tests und CI grün, nicht live getestet |
| Automodelle (Sportwagen, Limousine, Kleinwagen, Bus; ADR-041), Modell/Farbe/Hupe gespeichert, `/car` fährt damit los, Auto-Menü mit Modellwahl, Pack 3.0.6, Version 3.9.4 | `master` (gemergt #45, Release `v3.9.4`), Pack-Release `v3.0.6` | Unit-Tests und CI grün, nicht live getestet |
| Huhn beschwören mit wechselnden Stilen (`listeners/chicken/SummonStyle`, `SummonMotion`) | `master` (gemergt #47) | Unit-Tests und CI grün, nicht live getestet |
| Höchstgeschwindigkeit je Modell (`modelMaxSpeedKmh`, `configVersion` 4) und Mitfahrer per Rechtsklick (Fahrer links; 2/4/6 Plätze), Pack 3.0.7, Version 3.9.5 | `master` (gemergt #46, Release `v3.9.5`), Pack-Release `v3.0.7` | Unit-Tests und CI grün, nicht live getestet |
| Auto lenkt ohne Flackern (Displays drehen über interpolierte Transformation), Version 3.9.6 | `master` (gemergt #48, Release `v3.9.6`) | Unit-Tests und CI grün, nicht live getestet |
| Zufallsrezepte-Welt | – | nicht angefangen |

## Plan: Zufallsrezepte-Welt

Konzept: [concepts/random-recipes.md](concepts/random-recipes.md). Entscheidungen: eigene Welt
(`chaos`) mit eigener Welt-Gruppe, nur Werkbank + Crafter, feste Zuordnung, OPs können neu
mischen. Umfang wie vorgesehen: Phase 1 + Phase 3 (Entdeckt-Liste); Phase 2 (Shift-Klick
nachbauen) bleibt offen.

1. **Zuordnung** `recipes/RandomRecipeMapping#create(pool, seed, name)`: Pool mit dem Seed mischen
   und reihum abbilden (`shuffled[i] → shuffled[i + 1]`) – eine Bijektion ohne Fixpunkte,
   deterministisch, unabhängig von der Reihenfolge des Pools.
2. **Test** `src/test/.../recipes/RandomRecipeMappingTest`: Bijektion, keine Fixpunkte,
   gleicher Seed = gleiche Zuordnung, Reihenfolge/Duplikate egal, Pools mit 0–2 Einträgen.
3. **Config:** `StorageObject.Worlds` bekommt `boolean randomRecipes` und `Long recipeSeed`
   (`null` = Welt-Seed). `@AllArgsConstructor` durch einen expliziten Konstruktor
   `(generator, environment)` ersetzen, sonst bricht `WorldsConfig#setWorld`.
   `WorldsConfig#setRandomRecipes(world, enabled, seed)` → `false`, wenn die Welt nicht in
   `worlds.json` steht.
4. **`recipes/RandomRecipes`** (Service): Pool beim Start aus `Bukkit.recipeIterator()`
   (Ergebnis-`Material`, ohne Luft; eigene Items wie das halbe Brot zählen über ihr Material),
   Zuordnung pro Welt lazy berechnen und cachen, Cache bei `reshuffle` leeren. Beim Start und
   beim Einschalten warnen, wenn die Welt in keiner eigenen Welt-Gruppe ist
   (`WorldsConfig#getWorldGroupKey(world) == null`) – sonst lassen sich Items aus der
   Zufallswelt mitnehmen.
5. **`listeners/RandomRecipeListener`:**
   - `PrepareItemCraftEvent`: Welt des Spielers ist Zufallswelt und es gibt ein Ergebnis →
     `inventory.setResult(new ItemStack(mapped, min(menge, maxStack)))`.
   - `CraftItemEvent`: Shift-Klick und `CONTROL_DROP` abbrechen (Vanilla rechnet dann neu),
     mit Hinweis. Sonst die Entdeckung merken (Original aus `event.getRecipe().getResult()`).
   - `CrafterCraftEvent`: `setResult(mapped)` für die Welt des Blocks.
   - Folia: alle Events kommen im richtigen Thread, kein Scheduler nötig.
6. **Entdeckungen:** im PDC des Spielers als Liste `welt:ORIGINAL:ERGEBNIS`; beim Anzeigen
   nur Einträge, die zur aktuellen Zuordnung passen (nach `reshuffle` veraltet).
7. **`commands/RecipesCommand`:** `/recipes` (eigene Entdeckungen in der aktuellen Welt,
   Item-Namen über `Component.translatable(material.translationKey())`),
   `/recipes reshuffle <welt> [seed]` (schaltet ein und mischt neu, ohne Seed zufällig),
   `/recipes disable <welt>`. Permissions `cyberente.recipes` (`true`),
   `cyberente.recipes.admin` (`op`).
8. **Doku:** `commands.md`, `features.md`, `configuration.md` (`randomRecipes`,
   `recipeSeed`), Konzept-Status, TODO.

Welt anlegen (Paper/Canvas): `/worlds generate chaos NORMAL NONE`, dann
`/worlds group chaos add chaos`, dann `/recipes reshuffle chaos`.

## Arbeitsweise im Repo

- **Branches:** Arbeit auf einem Feature-Branch, PR nach `master`; nie auf `master` pushen, nie selbst
  mergen (Entscheidung des Users, [plan-agent-rules.md](plan-agent-rules.md)).
- **Testserver:** `./gradlew runServer` (Paper) / `./gradlew runFolia` (Folia) mit Extended und NBTAPI, EULA automatisch akzeptiert (siehe README).
- **Build:** `./gradlew build` führt `spotlessApply` und die JUnit-Tests aus. Reine Logik
  (ohne Server) bekommt Tests unter `src/test/java`; `folia-api` ist im Test-Classpath.
- **Commits:** semantisch `<type>(<scope>): <subject>` ohne `[AI]`-Kürzel, **ohne** GPG-Signatur
  (`git commit --no-gpg-sign`, obwohl lokal `commit.gpgsign=true` gesetzt ist). Ein Thema pro Commit; jeden Commit bauen können (bei Bedarf in einem `git worktree` prüfen).
- **PRs:** über die `gh`-CLI bzw. `gh api` anlegen und ändern; Tokens nie ausgeben.
- **CI ist der Maßstab:** Läuft Gradle lokal nicht (z. B. ohne Netz), zeigt der CI-Lauf die
  Spotless-Abweichungen als Diff im Log (`gh api …/actions/jobs/<id>/logs`).
- **Hilfe:** neue Themen in `src/main/resources/storage/help.json` **und** `docs/help.md` (Test prüft beides),
  Thema mit Permission, wenn es nur für manche gilt.
- **Gliederung:** größere Klassen mit IntelliJ-Regionen (`// region Name` … `// endregion`), keine `// ----`-Trennkommentare.
- **Befehle** werden über Paper-Brigadier registriert (ADR-021): neue Befehle in `registerCommands()` in die Liste, bei festen Werten `TreeCommand` implementieren (Bedrock zeigt Literale als Auswahl).
- **Argumente benennen:** `args[x]` nie direkt verwenden, sondern zuerst einer benannten Variable zuweisen (`String targetName = args[1];`, beim Tab-Complete `String typed = args[args.length - 1];`).
- **Befehlsnamen:** Hauptbefehle englisch, Kurzformen und Aliase dürfen deutsch sein (Wunsch des Users).
- **Texte** für Spieler nie im Code: Schlüssel in `src/main/resources/storage/messages.json` (Deutsch,
  MiniMessage), im Code `this.messages.send(spieler, "bereich.name", werte…)` (ADR-022).
  Spieler-Eingaben und Namen nur als Platzhalter `{0}` (keine MiniMessage-Injection). Logs auf
  Englisch und im Code. `MessagesTest` prüft fehlende und unbenutzte Schlüssel.
- **JSON aus Jar/Plugin-Ordner** über `utils/configuration/JsonFiles`, keine eigenen Lader. Mitgelieferte
  JSON-Dateien liegen in `src/main/resources/storage/`.
- **Sonderzeichen** (Symbole wie `\u2588` für `/ci`, `\u00B7`, `\u2013`, Glyphen) in
  String-/Char-Literalen und JSON-Ressourcen immer als Unicode-Escape schreiben, nie direkt –
  so bleibt der Code sichtbar und geht beim Kopieren nicht verloren. Umlaute und Kommentare
  dürfen bleiben. `SourceCharactersTest` prüft das.
- **Folia:** Regeln in [folia.md](folia.md). Welt- und Entity-Zugriffe nur im Thread der
  Region bzw. Entity (`runAt`, `runOn`), DB nur asynchron (ADR-004), Antwort an den Spieler per
  `runOn(player)`.
- **Aufräumen:** Nicht mehr Benötigtes (Code, Doku, Branches) entfernen. Die Doku beschreibt den
  aktuellen Zustand, Geschichte steht in Git.
- **Doku mitpflegen:** `commands.md`, `features.md`, `configuration.md`, Konzept-Status,
  `TODO.md`, `findings.md` (nur Offenes), bei Architektur-Änderungen `architecture.md` und ein ADR
  in `decisions.md`.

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
