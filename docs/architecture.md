# Architektur

Stand: Version 3.2.0. Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Überblick

```
CyberEnte (Composition Root, erzeugt alles in onEnable)
 ├─ platform/ServerPlatform           Paper/Folia-Erkennung, Capability-Checks
 ├─ scheduler/TaskScheduler           Strategy-Interface für alle Tasks
 │    └─ PaperFoliaTaskScheduler      eine Implementierung für beide Plattformen
 ├─ MySQLConfig, PluginConfig, VehicleConfig, WorldsConfig  JSON-Configs (mysql.json, config.json, vehicle.json,
 │                                            worlds.json; Grenzwerte über BoundedConfig)
 ├─ UpdaterConfig, UpdaterState      updater.json (Fremd-Plugins, Resource Pack; Auswertung UpdaterReader,
 │                                            Umstellung UpdaterMigration), updater-lock.json (aktives Pack)
 ├─ SecretsConfig                   updater.secrets (Geheimnisse mit Schlüssel, nur wenn der Updater an ist)
 ├─ messages/Messages                 alle Spielertexte aus messages.json (Jar + Plugin-Ordner)
 ├─ hibernate/Databases               HibernateConnection + eigener DB-Executor + Watchdog
 │    ├─ PlayerDatabase               async Repository (SQLPlayer) + Bestenlisten
 │    ├─ HomeDatabase                 async Repository (SQLHome) + Home-Namen-Cache
 │    ├─ FlagDatabase                 async Repository (SQLFlag)
 │    └─ GroupInventoryDatabase       Inventare der Welt-Gruppen (SQLGroupInventory), blockierend
 ├─ special/  AFKDetector, DayNight, PlayTime, WorldLoader
 ├─ staff/    GodMode, Vanish, SilentContainers (/god, /vanish)
 ├─ flags/    FlagDesigns, FlagItem, FlagRegistry (+ FlagIndex, FlagSpawner, Modell, Welle, Bedrock-Modell)
 ├─ inventories/ GroupInventories (eigenes Inventar je Welt-Gruppe, ADR-050)
 ├─ deathmessages/ DeathMessages, DeathCategory
 ├─ menu/     QuickMenu mit CarMenu, HomesMenu, SignMenu (Dialoge für /menu über MenuDialogs), QuickActionsDatapack
 ├─ updater/  Updater, Ziele (PluginTarget, pack/ResourcePackTarget), Quellen (GitHub, Modrinth), FileInstaller (ADR-025/026),
 │            server/ Server-Software Paper/Folia nur per Befehl (ADR-034)
 ├─ restart/  ServerRestart (/cyberente restart, Countdown), RestartMode, AutoRestart, CriticalWork (ADR-030)
 ├─ recipes/  BreadRecipe, PotionRecipe, RandomRecipes (Zufallsrezepte-Welt)
 └─ listeners/*, commands/* (+ commands/stats, commands/worlds, commands/teleport, commands/staff)   Abhängigkeiten per Konstruktor
```

## Scheduler (`scheduler/`)

**`TaskScheduler`** (Strategy) – vier Ausführungskontexte:

| Methode | Kontext | Wofür |
|---|---|---|
| `runGlobal(Runnable)`, `runGlobalLater(r, ticks)`, `runGlobalTimer(Consumer<TaskHandle>, delay, period)` | GlobalRegionScheduler | Weltzeit, BossBar, Iteration über Spieler zum Dispatchen |
| `runAt(Location, r)`, `runAtLater(loc, r, ticks)` | RegionScheduler | Blöcke, Strukturen, Spawns an einer Position |
| `runOn(Entity, r, retired)`, `runOnLater(…, ticks)`, `runOnTimer(Entity, Consumer<TaskHandle>, retired, delay, period)` | EntityScheduler | alles an einer Entity / einem Spieler; liefert `null`, wenn die Entity schon weg ist |
| `runAsync(r)`, `runAsyncLater(r, Duration)`, `runAsyncTimer(Consumer<TaskHandle>, Duration, Duration)` | AsyncScheduler | Netzwerk, Datei-IO – **keine** Welt-API |
| `shutdown()` | – | blockiert neue Tasks, bricht alle ab |

- **`PaperFoliaTaskScheduler(Plugin)`** nutzt die Region-Scheduler-API, die es auf Paper (dort Main-Thread) und Folia gibt → ein Codepfad. Tick-Delays werden auf `>= 1` geklemmt, Handles werden gesammelt (erledigte entfernt). `shutdown()` bricht die gesammelten Tasks ab und ruft zusätzlich `cancelTasks(plugin)` auf Global- und Async-Scheduler.
- **`TaskHandle`** wrappt `ScheduledTask` (`cancel()`, `isCancelled()`, `TaskHandle.NONE`). Timer bekommen ihr Handle übergeben und beenden sich selbst – ersetzt die alten `AtomicReference<ScheduledFuture>`-Konstrukte.
- `utils/Task.java` und der `ScheduledExecutorService` sind entfernt.

## Plattform (`platform/ServerPlatform`)

Erkennt Folia einmalig über `io.papermc.paper.threadedregions.RegionizedServer`.

| Methode | Paper | Folia | Genutzt von |
|---|---|---|---|
| `isFolia()`, `getName()` | false / "Paper" | true / "Folia" | Log beim Start |
| `supportsWorldManagement()` | ✔ | ✘ | `WorldLoader`, `WorldsCommand` (generate/remove/delete) |

> Canvas (Folia-Fork) wird zur Laufzeit erkannt: `ServerPlatform` sucht per Reflection `Server#unloadWorldAsync(World, boolean, callback)`. Ist die Methode da, liefert `supportsWorldManagement()` auch auf Folia `true`, `getName()` = „Canvas“. Entladen läuft über die Strategy `WorldUnloader` (`BukkitWorldUnloader` für Paper, `CanvasWorldUnloader` für Canvas); `ServerPlatform#getWorldUnloader()` liefert die passende. Keine Canvas-Dependency im Build.
| `supportsScoreboards()` | ✔ | ✘ | `AFKDetector` (AFK-Team/Prefix) |
| `supportsWorldEntityIteration()` | ✔ | ✘ | `StairSittingListener.clean()`, `VehicleListener.clean()` |

## Dependency Injection

- **Anschlüsse für andere Plugins** (CyberEnte-Space) liegen als Getter an `CyberEnte`, Liste im
  [Konzept](concepts/space.md).
- `CyberEnte` ist die einzige Stelle, die Objekte erzeugt, und reicht sie per Konstruktor weiter. `CyberEnte.getInstance()` und die Lazy-Singletons (`Task`, `AFKDetector`, `DayNight`, `Databases`, `MySQLConfig`, `WorldsConfig`) gibt es nicht mehr.
- `Base64Inventory` ist entfernt; Inventare laufen über `utils/serialization/NbtInventory`.
- Statische Helfer, die das Plugin brauchen, bekommen es als Parameter (`FileConfig.getDeathSkull(plugin, …)`, `BreadRecipe.register(plugin)` …). Sitz-Schweine und Autos werden über ihre UUID in einem `ConcurrentHashMap`-Set bzw. einer Map erkannt (keine `FixedMetadataValue`s mehr).

Wichtige Konstruktoren:

```
Databases(Logger, MySQLConfig, TaskScheduler)
AFKDetector(TaskScheduler, ServerPlatform)      DayNight(TaskScheduler)
PlayTime(Logger, TaskScheduler, Databases)       WorldLoader(Logger, ServerPlatform, WorldsConfig, WorldTypes)
ChatListener(TaskScheduler)                      ChickenPlantListener(TaskScheduler, ChickenReward)
DeathListener(Databases)                         DeathSkullListener(Plugin)
JoinLeaveListener()                              PlayerSessionListener(Databases, AFKDetector, DayNight)
StairSittingListener(Plugin, ServerPlatform)     VehicleListener(Plugin, ServerPlatform, TaskScheduler, BedrockPlayers,
                                                   CarModels, ResourcePackPlayers)  → HornSpeaker (Pack-Sound oder Noten)
ResourcePackPlayers(BedrockPlayers)              (Listener: wer das Resource Pack geladen hat)
WorldChangeListener(MoonRules, Messages)         MoveListener(AFKDetector)
SignColorListener(Plugin, TaskScheduler)         FlagListener(FlagRegistry, FlagDesigns, FlagItem)
HomeCommand(Databases, TaskScheduler)            ChatImageCommand(Logger, TaskScheduler)
WorldsCommand(Logger, WorldsConfig, WorldTypes, ServerPlatform, TaskScheduler, FlagRegistry)
  → WorldManagement (tp, generate, remove, delete, forcedelete) + WorldGroups (list, groups, group)
VehicleCommand(VehicleListener)                  AFKCommand(AFKDetector)
SignCommand(SignColorListener)                   FlagCommand(FlagRegistry, FlagDesigns, FlagItem, TaskScheduler)
```

## Datenbank

- **`HibernateConnection`** (`utils/hibernate/`)
  - Entities werden per `addAnnotatedClass` registriert, **bevor** verbunden wird; `reconnect()` baut die `MetadataSources` immer daraus neu.
  - `sessionFactory` ist `volatile`; `reconnect()`/`close()`/Konfiguration sind `synchronized`. `closed`-Flag: nach `close()` nie wieder Reconnect.
  - `openSession()` liefert nie `null`, sondern wirft `DatabaseUnavailableException` (unchecked); reconnectet nicht selbst.
  - Execute-Around: `<T> T fromTransaction(Function<Session,T>)` und `void inTransaction(Consumer<Session>)` – Commit oder Rollback zentral.
  - `isConnected()`, `isClosed()`, `test()`.
- **`HibernateDatabase`** (Repository-Interface): `getExecutor()` + Default-Methode `supplyAsync(action, Function<Session,T>)` – führt die Arbeit in einer Transaktion auf dem DB-Executor aus und loggt Fehler zentral.
- **`Databases`**: besitzt einen **eigenen Executor** (2 Daemon-Threads `CyberEnte-DB-n`) und den Watchdog (Async-Timer 10 s / 30 s, `test()` → `reconnect()`). `close()`: Watchdog abbrechen, Executor leeren (max. 5 s warten), dann Verbindung schließen.
- **`PlayerDatabase`** (alle Methoden `CompletableFuture`): `createOrUpdate(uuid, name)` (ein UPDATE, Insert nur beim ersten Join), `updateLastLeave`, `incrementDeaths`, `addPlaytime(Collection<UUID>, minutes)` – atomare HQL-`UPDATE`s statt Read-Modify-Merge; `getPlayer(UUID|String)` → `Optional`.
- **`HomeDatabase`**: `getHomes`, `getHome`, `createOrUpdate(…, maxHomes)` → `SetHomeResult {CREATED, UPDATED, LIMIT_REACHED}` (Lookup, Limit und Schreiben in einer Transaktion), `deleteHome` (ein HQL-Delete). **Home-Namen-Cache** (`ConcurrentHashMap`) für Tab-Complete: `getCachedHomeNames` (nie DB), `refreshHomeNames` bei Join und nach set/delete, `evictHomeNames` bei Quit.
- Aufrufer: Join/Quit/Death/PlayTime schreiben fire-and-forget; `HomeCommand` springt für Nachrichten/Teleport per `runOn(player, …)` zurück. DB weg → Spieler bekommt „Die Datenbank ist gerade nicht erreichbar…“.

## Inventare der Welt-Gruppen (`inventories/`, ADR-050)

Die Spielerdatei besitzt die Items der Gruppe, in der der Spieler gerade ist, die Tabelle `group_inventories` alle
anderen. Welche Gruppe er trägt, steht im PDC (`cyberente:inventory_group`) und wird so immer zusammen mit den Items
gespeichert.

- **`GroupInventories`** (Bukkit-Seite) vergleicht Marke und Welt bei Join, Respawn, Weltwechsel und jede Sekunde, lädt
  beim Join und verschickt Nachrichten. `GroupInventoryListener` ruft es auf, `LockedItemsListener` sperrt Items,
  solange ein Wechsel wartet. `PlayerCarrier` liest und setzt Items, Level und XP.
- **`PlayerSession`** und **`PlayerSlots`**: Zustand eines Spielers im Speicher. Ein `Slot` ist `Stored`, `Empty`,
  `Unknown` (Datenbank schweigt) oder `Unreadable`; nur `Empty` heißt „leer starten“.
- **`GroupSwitch`**: Ziel dekodieren → Journal schreiben → Items ersetzen → Marke setzen → Spielerdatei speichern; die
  Datenbank folgt im Hintergrund. Scheitert ein Schritt, behält der Spieler seine Items.
- **`InventoryRepository`** (DB-Executor): Journal nachholen, Zeilen laden, alte Dateien importieren. `PlayerQueue`
  hält die Reihenfolge je Spieler ein, `WriteRule` entscheidet über die Version, ob geschrieben wird.
- **Dateien** im Ordner `inventory/`: `InventoryJournal`, `LegacyInventories`, `DatabaseMarker`, siehe
  [Konfiguration](configuration.md#inventare-der-welt-gruppen).
- Alles außer `GroupInventories`, `PlayerCarrier` und den Listenern läuft ohne Bukkit und wird mit einer Datenbank im
  Speicher getestet.

## Hühnchen anbauen

- **Ein** `ChickenPlantListener` (`@EventHandler(ignoreCancelled = true)`); `ChickenPlantRandomEntityListener` ist gelöscht.
- Ablauf: Baby-Huhn spawnen → `runOnTimer(chicken, …, 1, 20)` mit `GROWTH_STEPS = 13` → `runOnLater(chicken, growUp, 2)` → Belohnung über `runAt(target, () -> reward.grant(target))`.
- Strategy `listeners/chicken/ChickenReward` mit `ChickenReward.NONE` und `RandomChickenReward` (Hase, Blitz, Partikel, Loot-Struktur; Texte als Adventure-Components).
- Config: **`features.chickenReward`** (Default `true`) in `config.json` (`PluginObject`). Wird beim Start gelesen → Änderung braucht Neustart.

## Flaggen (`flags/`)

- **`FlagDesigns`** lädt `flags.json` (Ressource + Plugin-Ordner), **`FlagGrid`** zerlegt ein Bild in Spalten-Runs, **`WaveAnimation`** berechnet Winkel und Kette (beides reine Logik mit Unit-Tests).
- **`FlagItem`** kennt als einzige Klasse die PDC-Schlüssel (`flag_design`, `flag_scale`, `flag_version`).
- **`FlagRegistry`**: Laden, Platzieren/Entfernen (DB über `FlagDatabase`), Einstieg für Listener und Befehle. **`FlagIndex`**: Cache aller Flaggen (`ConcurrentHashMap`s nach ID, Mast, Chunk), Hinzufügen/Vergessen atomar. **`FlagSpawner`**: Spawnen bei Chunk-Load per `runAt`, Animation per `runOnTimer` am Anker-Display, Hitbox → Flagge. **`FlagModel`** = gespawnte Displays + `Interaction`-Hitboxen einer Flagge, nur im Region-Thread des Masts angefasst.
- **`BedrockFlagModel`**: Marker-Rüstungsständer mit dem Flaggen-Modell aus dem Resource Pack (`cyberente:flag_<id>`), nur für Bedrock-Spieler sichtbar.
- `FlagListener` (Platzieren, Abbauen, Mast-Schutz, Crafting/Webstuhl sperren, Chunk-Load), `FlagCommand` (`/flag`).

## Befehle (`commands/`)

- Registriert über Paper-Brigadier im Lifecycle-Event `COMMANDS` (`commands/brigadier/BrigadierCommands`, ADR-021). Die Befehlsklassen sind weiter `org.bukkit.command.Command` mit `execute`; `Nodes` baut die Knoten, jeder ruft `execute` mit den getippten Wörtern auf.
- Feste Werte (Farben, Modi, Designs, Unterbefehle) beschreibt ein Befehl als `TreeCommand` – Java zeigt sie beim Tippen, Bedrock (Geyser) als Auswahlliste. Freitext (`Nodes#rest`) holt Vorschläge aus `tabComplete`; Befehle ohne eigenen Baum bekommen nur Freitext.
- Berechtigungen stehen im Baum (`requires`); `/cyberente help` (`CyberEnteCommand`, Themen aus `help.json` über `help/HelpTopics`) listet ebenfalls nur, worauf der Spieler Zugriff hat.

## Spieler-Befehle (`commands/stats/`)

- **`PlayerStatsCommand`**: gemeinsame Basis für `/seen`, `/playtime`, `/death` – eigene Werte für alle, andere Spieler und `top` mit `cyberente.stats.others`; Abfrage über `utils/PlayerLookup` (online per UUID, sonst Name), Antwort per `runOn(player)` bzw. `runGlobal`.
- **`InfoCommand`**: Server-Info bzw. Spieler-Info; Daten eines Online-Spielers werden auf dessen Thread gelesen (`runOn(target)`), Folia-TPS über `getRegionTPS`.
- **`InvseeCommand`** (auch Listener): Paper live, Folia Nur-Lese-Schnappschuss; Klicks in Nur-Lese-Ansichten werden abgebrochen.
- Zeiten über `utils/TimeFormat` (Europe/Berlin).

## Todesnachrichten (`deathmessages/`)

- `DeathCategory` (Schadenstyp → Kategorie), `DeathMessages` (lädt `death-messages.json`, nie zweimal derselbe Spruch), `listeners/DeathMessageListener`, `commands/DeathMessagesCommand` (Opt-out im PDC des Spielers).

## Schnellmenü (`menu/`)

- `QuickMenu` (Hauptmenü und kleine Untermenüs; Auto, Homes und Schild in `CarMenu`, `HomesMenu`, `SignMenu`) baut über `MenuDialogs` bei jedem Öffnen Paper-Dialoge (`Dialog.create`, kein Registry-Eintrag) mit Knöpfen, die nur mit der Permission ihres Befehls erscheinen. Knöpfe sind Server-Callbacks (`DialogAction.customClick`, einmal nutzbar, 10 Minuten gültig); sie führen den Befehl per `performCommand` im Thread des Spielers aus, Eingaben laufen so durch dieselben Prüfungen wie im Chat. Ausnahme Schild: `SignCommand#setLines` setzt alle Zeilen auf einmal.
- `QuickActionsDatapack` schreibt ein Datapack mit einem Dialog im Tag `minecraft:quick_actions`; dessen Knopf sendet die Custom-Click-ID `cyberente:menu`, `listeners/QuickMenuListener` öffnet dann das Menü (ADR-023).
- Bedrock: Geyser übersetzt Dialoge in Formulare, kein Floodgate-Code nötig.

## Zufallsrezepte (`recipes/`, ADR-045)

- `RandomRecipes` sammelt nach dem Start die Ergebnisse aller Rezepte und hält je Welt und Seed eine `RandomRecipeMapping` (reine Logik: Vertauschung ohne Fixpunkte). `RandomRecipeListener` tauscht Ergebnisse an Werkbank, 2×2-Feld und Crafter und sperrt Endertruhe und Portale. `RecipeDiscoveries` merkt Entdeckungen im PDC des Spielers, `RecipesCommand` zeigt sie.

## Updater (`updater/`, ADR-025/026)

- **`Updater`** (Service, per Konstruktor: Logger, `TaskScheduler`, `Messages`, `UpdateHttp`, `FileInstaller`, `PendingRestart`, `LastCheckStore` (`lastCheck` in `updater-lock.json`), Liste von `UpdateTarget`s, `UpdaterSettings` (`enabled`, `notify`, `checkOnStart`, Prüf-Intervall, Backup-Frist), `AutoRestart`, `CriticalWork`, Bedrock-Erkennung für `UpdateOutput`): Prüfung beim Start und alle `checkIntervalMinutes` (async, Timer), Installation per `/cyberente update install <ziel|all>` und automatisch für Ziele mit `UpdateTarget#autoUpdate()` (Resource Pack je Teil Java/Bedrock, ADR-027), ein Lauf zur Zeit, Status pro Ziel (`UpdateStatus` mit Zustand für Übersicht und Hinweise), Meldungen an OPs (`listeners/UpdateNotifyListener` beim Join, auch Neustart-Hinweis) und an `/cyberente update`. `check` per Befehl installiert danach wie ein automatischer Lauf (`checkAndInstallAutomatically`, ADR-033); nach jeder Prüfung und beim Start räumt `cleanUpBackups` den Backup-Ordner auf; nach einer Änderung per Befehl übernimmt der neue `Updater` die Stände des alten (`keepStatuses`). Die Klasse enthält die Abläufe (Start/Stop, Befehle, automatische Läufe; ihr Javadoc listet, was wann passiert); das Prüfen und Installieren selbst, die Sperre und die Stände pro Ziel liegen in **`UpdateRuns`**.
- **Texte und Versand getrennt vom Ablauf:** `UpdateReport` baut alle Zeilen (kurzer Stand mit einer Zeile je Eintrag mit Update bzw. „alles aktuell“, Seiten der vollen Liste, Ergebnis von `install`, Sammelzeile der automatischen Installationen, Hinweise nach einer automatischen Prüfung und beim Join, ADR-038) als `MessageLine` – reine Logik, getestet in `UpdateReportTest`. Werte einer `MessageLine` können selbst Zeilen sein (`MessageLine`, mehrzeilig `MessageLine.Joined` für Hover) oder Befehle (`CommandLink`). `UpdateOutput` macht daraus Komponenten (`CommandLink`: Java anklickbares Label mit Hover, Bedrock der Befehl als Text) und schickt sie auf dem richtigen Thread (Spieler über `runOn`, Konsole global, OPs nur mit `cyberente.update`, nach `stop()` nichts mehr). Befehls-Wörter wertet `commands/UpdateSubcommand` aus, die Schalter `UpdateSwitchCommands`, den Brigadier-Baum baut `UpdateNodes` (ohne Argument der kurze Stand, `help` die Übersicht aller Update-Befehle nach Permission, `list [seite]`, `check`, `info <eintrag>`, `install <ziel>`, `install all`, die Schalter, sonst die Übersicht als Benutzung, ADR-032/038).
- **Ziele** (`UpdateTarget`): `PluginTarget` (Jar in Paper-Update-Ordner unter dem Namen der laufenden Jar, braucht SHA-256/SHA-512) und `pack/ResourcePackTarget` (Java: Zip einmal laden, SHA-1 prüfen, im `ActivePackStore` merken; Bedrock: `.mcpack` und Mappings in Geysers Ordner, nur mit SHA-256). Verdrahtet in `UpdaterModule` (liest `updater.json`, `updater-lock.json`, `updater.secrets`, lässt `UpdaterFactory` `ResourcePackSender`, `Updater` und `ServerCommands` bauen; `CyberEnte` legt nur das Modul an und ruft `start`/`stop`; Listener und `/cyberente update` sprechen mit dem Modul, weil es `Updater` und `ResourcePackSender` nach einer Änderung per Befehl neu baut, ADR-030) über `UpdateTargets` (eigene Plugins über GitHub, Fremd-Plugins aus `updater.json`, nicht installierte übersprungen, außer mit `installMissing`: dann `MissingPluginTarget` – neueste Version direkt nach `plugins/`, nicht, solange eine andere Jar dort den Plugin-Namen trägt, ADR-031).
- **Quellen** (Strategy `UpdateSource`): `GitHubSource` (Releases, `ReleaseParser`, Vorabversionen nach `PreReleases` (Arten aus dem Tag-Suffix), SHA-256 aus `SHA256SUMS.txt`, SHA-1 aus der Beschreibung; mit Token Dateien über die Asset-API), `ModrinthSource` (`ModrinthParser`, Filter Loader/MC-Version/`version_type`, SHA-512), `UrlSource` (direkter Jar-Link, Version aus `plugin.yml`, Prüfsumme aus `checksum`/`checksumUrl`, ETag im Speicher, ADR-028), `GeyserMcSource` (GeyserMC-Download-API, SHA-256 gegen die laufende Jar), `ManualSource` (nur Link). `PluginEntry` prüft die Einträge aus `updater.json` und baut die Quelle.
- **Auswahl:** `UpdateCandidates.select` (gleiche Hauptversion installierbar, höhere nur melden – mit `Installed#majorUpdates` (Schalter `majorUpdates`, Standard an) auch höhere installierbar, unlesbare installierte Version nur melden); `Version` liest streng (eigene Plugins, SemVer) oder locker (Fremd-Plugins: führende Zahlen + Build-Nummer).
- **`FileInstaller`** (ohne Bukkit-API): Download in temporäre Datei neben dem Ziel, alle erwarteten Hashes prüfen (`Checksums`), Backup nach `plugins/CyberEnte/backup/` (`UpdateFiles`), atomares Verschieben; nach `stop()` wird nichts mehr verschoben.
- **`Backups`** (ohne Bukkit-API, ADR-033): Backup-Ordner – `cleanUp(frist, jetzt)` löscht Kopien älter als `backupRetentionDays`, außer der jüngsten je Datei (`group`: Name bis zur Version + Endung), `summary(dateien)` für `info`; die Zeit kommt als Parameter (Tests mit fester Zeit).
- **`/cyberente update info`** (ADR-033): `UpdaterConfig#entrySettings` (über `configuration/EntrySettingsReader`) liest einen Eintrag als `EntrySettings` (Schalter mit `Toggle` = Unterbefehl, Quelle), `UpdaterModule#info` ergänzt asynchron (`EntryInfoReader`) Prüfstand (`Updater#status`), Backups (`UpdateTarget#backupFiles`) und letzte Prüfung zu `EntryInfo`; `EntryInfoView` baut die Zeilen (Klick auf einen Schalter führt den Schalter-Befehl aus) bzw. die Knöpfe für das Bedrock-Formular (`menu/HelpMenu#commandPage`).
- **Server-Software** (`updater/server/`, ADR-034), nur per Befehl: `ServerPlatform` (Paper/Folia, Minecraft-Version,
  Build aus `ServerBuildInfo`), `FillApi` (PaperMC-Download-API Fill v3: Versionen eines Projekts, Builds je Version
  mit `ServerChannel` und SHA-256), `ServerUpdates` (ohne Bukkit-API: Prüfen = Patch + neuere Versionen als
  `ServerCheck`, Installieren mit Ablehnung älterer/unbekannter Versionen und Bestätigung bei neuer Minecraft-Version,
  Ergebnis `ServerInstall`; eine Sperre, `CriticalWork`-Ticket), `RunningJar` (laufende Paperclip-Jar über die
  Klasse `io.papermc.paperclip.Main` bzw. den Klassenpfad, Manifest geprüft), `ServerInstaller` (Download als
  `<name>.new` über `FileInstaller`, Backup per `FileInstaller#backupAs`, Umbenennen über die laufende Jar; gesperrt =
  `.new` bleibt liegen), `ServerView` (Zeilen mit Klick-Befehlen, Versionen nur nach `FillApi.VERSION`) und
  `ServerCommands` (Befehle async, Antwort über `UpdateOutput`, Join-Hinweis). `UpdaterModule` baut sie einmal mit
  eigenem HTTP-Client; Änderungen per Befehl bauen sie nicht neu, `server.preReleases` wird bei jedem Lauf gelesen.
- **`UpdateHttp`** / `JavaUpdateHttp`: JDK-HttpClient, nur HTTPS (jede Weiterleitung geprüft, selbst verfolgt), User-Agent `CyberEnte-Updater (+https://github.com/keksgauner/minecraft-cyberente)`, Timeouts, Größenlimit; GitHub-Header nur an `api.github.com`; Anfragen als `UpdateRequest` (URI, `Credential`, Accept); in Tests ersetzt.
- **Geheimnisse** (ADR-028): `configuration/SecretsConfig` liest `updater.secrets` zu `Credentials`; `PluginEntry#createSource` holt daraus mit `useSecret`/`secretKey` das `Credential` des Eintrags (Header nur für einen Host).
- **`pack/ResourcePackSender`** schickt das aktive Java-Pack beim Join (`listeners/ResourcePackListener`, feste Pack-UUID, `required` aus der Config, Prompt aus `messages.json`), Bedrock-Spieler ausgenommen; warnt beim Start, wenn `server.properties` auch ein Pack setzt.

## Neustart (`restart/`)

- **`ServerRestart`** (Service): `/cyberente restart [sekunden|cancel]`, Countdown per `runGlobalTimer` (1 s), Broadcasts nach `Countdown.announces`, am Ende `Bukkit.restart()` oder `Bukkit.shutdown()` je nach `RestartMode` (`config.json` `restart.mode`; `auto` prüft `settings.restart-script` aus `spigot.yml`, gelesen async beim Start des Countdowns). Am Ende wartet der Countdown, solange `CriticalWork` läuft (Installationen, Welt-Aktionen).
- **`AutoRestart`**: nach automatischen Installationen mit ausstehendem Neustart (`autoRestart` in `updater.json`, Schalter `emptyServer` und `countdown`, beide Standard aus) – wartet, bis der Server `emptyDelaySeconds` leer war (Prüfung jede Sekunde), oder startet den Countdown von `ServerRestart` (`startAutomatically`); Entscheidung in `AutoRestart#decide` ohne Server getestet.

## Chat & Nachrichten

- **Texte:** Spieler sehen nur Texte aus `messages.json` (ADR-022). `messages/Messages` (per Konstruktor weitergereicht) liefert `send`, `text`, `lines`, `broadcast`, `raw` zu einem Schlüssel; fehlende Schlüssel zeigen den Schlüssel selbst und landen im Log. `MessagesTest` prüft: jeder Schlüssel im Code existiert, jeder Schlüssel der Datei wird benutzt (dynamische Präfixe wie `gamemode.name.` im Test eingetragen), alles ist gültiges MiniMessage.
- `utils/Message.text(template, args…)` ist der Formatierer dahinter: Werte als MiniMessage-Placeholder (`Placeholder.unparsed`, Components per `Placeholder.component`) → keine Injection über Namen/Eingaben. Feste Namen in Click-Argumenten (dort gehen keine Platzhalter) über Tokens wie `%command%` (siehe `CyberEnteCommand`).
- JSON aus Jar und Plugin-Ordner liest `utils/configuration/JsonFiles` (`flags.json`, `death-messages.json`, `messages.json`, `help.json`). In der Jar liegen sie unter `storage/` (`src/main/resources/storage/`), im Plugin-Ordner direkt in `plugins/CyberEnte/`.
- `ChatListener` nutzt `AsyncChatEvent.renderer(…)` statt Cancel + Rebroadcast. Spieler-MiniMessage: Style-Tags für alle (`STYLE_MINI_MESSAGE`), voller Tag-Satz mit `cyberente.chat.advanced` (= OPs, `ADVANCED_MINI_MESSAGE`), siehe ADR-011. Beide Parser liegen in `utils/PlayerFormatting` und werden auch von Schildern genutzt.
- `SignColorListener`: `&`-Codes (`utils/LegacyCodes`) + Style-Tags auf Schildern, Rohtext im PDC für erneutes Bearbeiten (ADR-018). Ping-Sound über `runOn(player, …)`.

## Lifecycle (`CyberEnte`)

**`onEnable`**
1. `ServerPlatform`, `PaperFoliaTaskScheduler`
2. `MySQLConfig`, `WorldsConfig`, `Messages`
3. `Databases` → `openDatabaseConnection()` → `startDatabaseConnectTask()`
4. `AFKDetector`, `DayNight`, `PlayTime`, `WorldLoader`, `BedrockPlayers` erzeugen
5. Flaggen: `FlagDesigns.load()`, `FlagItem`, `FlagRegistry`; Todesnachrichten: `DeathMessages.load()`; `UpdaterModule` (`UpdaterConfig`, `UpdaterState`, `ResourcePackSender` mit Warnung bei `resource-pack` in `server.properties`, `Updater`), `ServerRestart`
6. `registerListeners()`, `registerCommands()` (Befehle über Paper-Brigadier im Lifecycle-Event `COMMANDS`, siehe ADR-021)
7. Rezepte (`BreadRecipe`, `PotionRecipe`)
8. Timer starten: PlayTime, AFK-Check, DayNight; `updaterModule.start()` (Prüfung beim Start/im Intervall, async)
9. `runGlobalLater(worldLoader::load, WORLD_LOAD_DELAY_TICKS)` (auf Folia übersprungen), `flagRegistry.load()` (async aus der DB, wiederholt bei DB-Ausfall)

**`onDisable`** – jeder Schritt einzeln in try/catch und null-geprüft (falls `onEnable` abbrach):
1. `taskScheduler.shutdown()` – **zuerst** (bricht auch einen laufenden Neustart-Countdown ab), direkt danach `updaterModule.stop()` (bricht laufende Prüfungen und Downloads ab, danach wird nichts mehr verschoben)
2. Death-Inventare sichern, Sitz-/Auto-/Flaggen-Cleanup (Folia: übersprungen), `afkDetector.removeAll()`, `dayNight.removeAll()`
3. `databases.close()` – laufende DB-Arbeit wird noch abgeschlossen
4. `resetRecipes()`
