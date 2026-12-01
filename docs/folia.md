# Paper & Folia – Regeln

CyberEnte wird gegen `dev.folia:folia-api` kompiliert und deklariert `folia-supported: true` in `plugin.yml`. Damit muss **jeder** Code auf beiden Plattformen korrekt sein.

## Grundprinzip

Folia hat keinen Main-Thread. Die Welt ist in **Regionen** aufgeteilt, jede tickt in einem eigenen Thread. Code darf eine Entity / einen Block nur im Thread der besitzenden Region anfassen.

Paper bietet dieselben Scheduler-APIs an – dort laufen sie einfach im Main-Thread. **Ein Codepfad reicht**, eine Unterscheidung `if (folia)` ist nur für nicht unterstützte Features nötig.

## Welcher Scheduler wofür?

| Scheduler | Zugriff | Verwenden für |
|---|---|---|
| `Bukkit.getGlobalRegionScheduler()` | globale Region | Weltzeit (`getTime`), globale Zustände, BossBar, Iteration über Spieler zum *Dispatchen* |
| `Bukkit.getRegionScheduler()` (+ `Location`) | Region an der Position | Blöcke setzen, Strukturen, Spawns, Truhen-Inventar |
| `entity.getScheduler()` | Region der Entity, folgt ihr | alles an einer Entity/einem Spieler (Teleport, Attribute, Scoreboard-Ersatz, Nachrichten mit Location) |
| `Bukkit.getAsyncScheduler()` | eigener Thread-Pool | DB, HTTP, Datei-IO – **keine** Welt-/Entity-API |

Im Plugin abstrahiert durch `scheduler/TaskScheduler` (siehe [architecture.md](architecture.md)).

## Harte Regeln

1. **`Bukkit.getScheduler()` / `BukkitRunnable` verboten** – wirft auf Folia `UnsupportedOperationException`.
2. **Delay ≥ 1 Tick** bei Global/Region/Entity-Scheduler (`runDelayed`, `runAtFixedRate`). `0` → `IllegalArgumentException`. Nur der `AsyncScheduler` akzeptiert 0.
3. **Keine eigenen Executors** (`Executors.newScheduledThreadPool`) für Bukkit-Arbeit – deren Threads besitzen keine Region.
4. **`teleportAsync` nie mit `.get()`** blockieren – auf Paper friert das den Main-Thread ein (Deadlock-Gefahr beim Chunk-Laden), auf Folia den Region-Thread. Stattdessen `.thenAccept(...)`. Arbeit im Callback, die die Welt anfasst, wieder über Region-/Entity-Scheduler einplanen.
5. **Entity-Scheduler hat einen `retired`-Callback** – wird aufgerufen, wenn die Entity entfernt wurde. Ersetzt `isValid()`-Prüfungen aus fremden Threads.
6. **Geteilter Zustand thread-sicher**: Maps, die aus Events geschrieben werden (`AFKDetector`, `DeathSkullListener`), als `ConcurrentHashMap`. Events kommen auf Folia aus verschiedenen Region-Threads.
7. **Welt-weite Entity-Iteration** (`world.getEntities()` + `remove()`) ist auf Folia nicht erlaubt – Entities selbst tracken und über ihren Scheduler entfernen.
8. **Blockierendes IO nie im Main-/Region-Thread** (DB, `ImageIO.read(URL)`, Hibernate-Reconnect).

## Nicht unterstützt auf Folia – vorhandene Guards

| API | Guard | Stelle | Verhalten auf Folia |
|---|---|---|---|
| `WorldCreator.createWorld` | `supportsWorldManagement()` | `special/WorldLoader.java:44` | Auf Folia: Welten aus `storage.json` werden nicht geladen (Warnung im Log). Auf Canvas: werden geladen. |
| `createWorld` / `Bukkit.unloadWorld` / Löschen | `supportsWorldManagement()` | `commands/worlds/WorldManagement.java` (`denyWorldManagement`) | Auf Folia: `generate`, `remove`, `delete` melden „nicht verfügbar“; auf Canvas funktionieren sie (Unload via `unloadWorldAsync`); `tp` geht überall |
| Scoreboard-Teams | `supportsScoreboards()` | `special/AFKDetector.java:72, 167, 218` | kein AFK-Prefix, AFK-Status/Broadcast funktioniert |
| `world.getEntities()` + `remove()` beim Disable | `supportsWorldEntityIteration()` | `StairSittingListener#clean`, `VehicleListener#clean`, `FlagRegistry#despawnAll` | Cleanup übersprungen; Sitz-Schweine und Autos (Sitz-Schwein + Block-Displays) sind `setPersistent(false)` und verschwinden beim Chunk-Unload/Neustart von selbst |

## Canvas (Folia-Fork)

[Canvas](https://docs.canvasmc.io/canvas/developers/api/world-loading/) stellt Welten-Erstellen und -Entladen wieder her:

- **Erstellen:** normales `WorldCreator#createWorld`, aber auf dem **Global Tick Thread** (`scheduler.runGlobal`, außer beim Startup). `/worlds generate` läuft deshalb jetzt immer über `runGlobal`.
- **Entladen:** eigene API `Server#unloadWorldAsync(World, boolean save, callback)`, Rückgabe `void`, Callback bekommt `WorldUnloadResult` (`SUCCESS` = ok). Ebenfalls auf dem Global Tick Thread. Die Welt darf keine Spieler mehr enthalten (wir teleportieren vorher alle in die Overworld) und nicht die Overworld sein.
- **Erkennung:** keine dokumentierte Klasse – das Plugin prüft per Reflection, ob `unloadWorldAsync` existiert (`CanvasWorldUnloader.detect`). So braucht der Build keine Canvas-Dependency (primär läuft Paper).
- **Ungetestet:** Callback-Typ und Enum-Werte stammen aus der Doku, nicht aus einem echten Canvas-Server.

## AsyncChatEvent

`AsyncChatEvent` läuft in einem Async-Thread. Dort **keine** Entity-Daten lesen (`player.getLocation()`) und nichts an der Welt ändern. `ChatListener` spielt den Ping-Sound deshalb per `scheduler.runOn(player, …)` ab und formatiert über `chatEvent.renderer(…)` statt das Event abzubrechen und neu zu broadcasten.

## Plugin-Tasks → Scheduler (verifiziert @ 91388e0)

| Task | Vorher (3b5ac1c) | Jetzt | Stelle |
|---|---|---|---|
| WorldLoader | Executor, 100 ms | `runGlobalLater(…, 2)`; Folia: übersprungen | `CyberEnte.java:123` |
| DB-Watchdog | Executor fixed-delay 10 s / 30 s | `runAsyncTimer(10 s, 30 s)`, bricht sich nach `close()` selbst ab | `hibernate/Databases.java:104` |
| DB-Arbeit (Join/Quit/Death/Home/PlayTime) | synchron im Event/Command | eigener DB-Executor (2 Threads) über `CompletableFuture`; Ergebnis für Spieler per `runOn(player)` | `hibernate/Databases.java:75`, `commands/HomeCommand.java:238` |
| Chicken-Wachstum | Executor 0 / 1 s + `Bukkit.getScheduler()` | `runOnTimer(chicken, …, 1, 20)`, 13 Schritte, danach `runOnLater(…, 2)` | `listeners/ChickenPlantListener.java:92, 102` |
| Chicken-Belohnung | im `thenAccept` des Teleports | `runAt(target, …)` | `listeners/ChickenPlantListener.java:135` |
| PlayTime | Executor 0 / 1 min, `getOnlinePlayers()` off-thread | `runGlobalTimer(1, 1200)` für den UUID-Snapshot, ein atomares `addPlaytime` auf dem DB-Executor | `special/PlayTime.java:52` |
| AFK-Check | Executor 0 / 1 s → `Bukkit.getScheduler()` | `runGlobalTimer(1, 20)`, pro Spieler `runOn(player, checkStatus)` | `special/AFKDetector.java:196` |
| DayNight | Executor 0 / 1 s → `Bukkit.getScheduler()` | `runGlobalTimer(…, 20)`, Handle wird in `removeAll()` abgebrochen | `special/DayNight.java:53` |
| ChatImage-Download | synchron im Command | `runAsync` → `runGlobal` → pro Spieler `runOn` | `commands/ChatImageCommand.java:110-142` |
| `/worlds tp`, World-Unload | `teleportAsync().get()` | `whenComplete` → `runGlobal`/`runOn`; Unload erst nach `allOf(teleports)` | `commands/worlds/WorldManagement.java` (`teleport`, `remove`), `utils/worlds/CustomWorldCreator.java:88-132` |
| Ping-Sound im Chat | `playSound(getLocation())` im Async-Thread | `runOn(player, …)` | `listeners/ChatListener.java:117` |

## Auf Folia testen

`build.gradle` nutzt `xyz.jpenilla.run-paper`; `runServer` startet Paper. Für Folia kann ein zusätzlicher Task registriert werden:

```groovy
// Idee – ungetestet
runPaper.folia.registerTask()   // erzeugt runFolia
```

Danach `./gradlew runFolia`. Abhängigkeiten (CyberEnte-Extended, NBTAPI) müssen ebenfalls Folia-tauglich sein.

## Neue Features (PR #10)

| Feature | Folia-Verhalten |
|---|---|
| Flaggen | Spawnen per `runAt(mast)` bei Chunk-Load, Animation per `runOnTimer(anker)`, Cleanup beim Disable nur auf Paper (Entities nicht persistent) |
| `/sign` | läuft im Thread des Spielers; das Schild ist in Reichweite und damit in derselben Region |
| `/info <spieler>` | Daten des Ziels per `runOn(target)`, Antwort per `runOn(sender)`; TPS = Region des Fragenden, Konsole „–“ |
| `/invsee` | kein Live-Inventar über Regionen hinweg: Schnappschuss im Thread des Ziels, Anzeige nur lesend |
| Todesnachrichten | `PlayerDeathEvent` im Thread des Sterbenden, kein Scheduler nötig |
| Tag/Nacht-BossBar | Adventure-BossBar, Aktualisierung im Global-Region-Timer |
| `/gm` | Spielmodus per `runOn(target)`, Antwort an einen Spieler per `runOn(sender)` |
| `/cyberente help` | nur Chat-Ausgabe, kein Scheduler nötig |
