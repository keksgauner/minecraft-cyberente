# Weitermachen – Stand und nächste Schritte

Stand: 2026-12-22. Diese Datei ist die Übergabe: Mit Verweis auf sie kann die Arbeit direkt
fortgesetzt werden. Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Nächste Punkte

Auf die Frage „Was sind die nächsten Punkte?“ gilt diese Liste, in dieser Reihenfolge. Erledigte
Punkte entfernen und den Stand anpassen.

1. **Zufallsrezepte-Welt** – [Plan](#plan-zufallsrezepte-welt).
2. **Flaggen Phase 3** – Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item.
3. Zurückgestellt: InfoWorld, New Dimensions.

## Stand

Plugin **3.9.6** und Resource Pack **3.0.7** sind auf `master` veröffentlicht und getestet. Was das Plugin
kann, steht in [features.md](features.md), die Entscheidungen in [decisions.md](decisions.md). Die
Zufallsrezepte-Welt ist noch nicht angefangen.

## Zu prüfen: Mond (3.9.8)

Im Spiel noch nicht getestet: Aussehen und Zugänge der Raumstation, Sitz des Kuhhelms (Java und Bedrock, Bedrock-Höhe im
Pack in `scripts/generate_cow_helmet.py`), Raumauto bei 100 km/h auf unebenem Gelände.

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
5. **`recipes/RandomRecipeListener`:**
   - `PrepareItemCraftEvent`: Welt des Spielers ist Zufallswelt und es gibt ein Ergebnis →
     `inventory.setResult(new ItemStack(mapped, min(menge, maxStack)))`.
   - `CraftItemEvent`: Shift-Klick und `CONTROL_DROP` abbrechen (Vanilla rechnet dann neu),
     mit Hinweis. Sonst die Entdeckung merken (Original aus `event.getRecipe().getResult()`).
   - `CrafterCraftEvent`: `setResult(mapped)` für die Welt des Blocks.
   - Folia: alle Events kommen im richtigen Thread, kein Scheduler nötig.
6. **Entdeckungen:** im PDC des Spielers als Liste `welt:ORIGINAL:ERGEBNIS`; beim Anzeigen
   nur Einträge, die zur aktuellen Zuordnung passen (nach `reshuffle` veraltet).
7. **`recipes/RecipesCommand`:** `/recipes` (eigene Entdeckungen in der aktuellen Welt,
   Item-Namen über `Component.translatable(material.translationKey())`),
   `/recipes reshuffle <welt> [seed]` (schaltet ein und mischt neu, ohne Seed zufällig),
   `/recipes disable <welt>`. Permissions `cyberente.recipes` (`true`),
   `cyberente.recipes.admin` (`op`).
8. **Doku:** `commands.md`, `features.md`, `configuration.md` (`randomRecipes`,
   `recipeSeed`), Konzept-Status, TODO.

Welt anlegen (Paper/Canvas): `/worlds generate chaos NORMAL NONE`, dann
`/worlds group chaos add chaos`, dann `/recipes reshuffle chaos`.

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
