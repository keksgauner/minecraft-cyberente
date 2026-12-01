# Findings – Analyse vom 2026-11-29

Stand der Analyse: Commit `3b5ac1c` (Branch `fix/task-rebuild`). Zeilenangaben beziehen sich auf diesen Stand,
Pfade auf `src/main/java/de/datenente/cyberente/`.

Status: `offen` · `behoben (<commit>)` · `teilweise` · `bewusst offen` — Stand: `91388e0`

## Entscheidungen des Users

| Thema | Entscheidung |
|---|---|
| Umfang | Kritisch + Should-Fix + Dependency Injection (God-Classes vorerst nicht) |
| Folia-Grenzen | World-Management und Scoreboard auf Folia per `ServerPlatform` deaktivieren |
| Chicken | Ein Listener, Zufalls-Belohnung per Config schaltbar |
| `/ci` | Absichern: async, Timeout, Größenlimit, nur http(s), Permission `cyberente.chatimage` |

Details siehe [decisions.md](decisions.md).

## Build

| ID | Problem | Ort | Status |
|---|---|---|---|
| B1 | `getScheduledExecutorService()` entfernt, 8 Aufrufer kompilieren nicht | `CyberEnte:84`, `Databases:99`, `ChickenPlantListener:82`, `ChickenPlantRandomEntityListener:87`, `PlayTime:38`, `AFKDetector:167`, `DayNight:56` | behoben (44a0fe3) |
| B2 | `TimeUnit`-Import fehlt, ungenutzte Imports | `CyberEnte.java` | behoben (44a0fe3) |
| B3 | `utils/Task.java` ohne License-Header, halbfertig (keine Scheduling-Methoden, nur in `onDisable` benutzt) | `utils/Task.java` | behoben (44a0fe3, Datei gelöscht) |

## Kritisch

| ID | Problem | Ort | Status |
|---|---|---|---|
| C1 | Startup-NPE: `metadataSources` ist null; nach `reconnect()` sind `SQLPlayer`/`SQLHome` nicht gemappt | `PlayerDatabase:42`, `HomeDatabase:42`, `HibernateConnection:118-130` | behoben (bc94c78) |
| C2 | Beide Chicken-Listener registriert → 2 Hühner, 2 Items pro Klick; ~90 % Copy-Paste | `CyberEnte:119/129` | behoben (c6c64c4) |
| C3 | Entity-/World-API von Executor-Threads; `Bukkit.getScheduler()` trotz `folia-supported: true`; `createWorld` off-main | Chicken-Listener, `AFKDetector:169`, `DayNight:58`, `CyberEnte:84` | behoben (44a0fe3) |
| C4 | `teleportAsync(...).get()` blockiert Main-/Region-Thread | `WorldsCommand:98`, `CustomWorldCreator:53` | behoben (95c84d4) |
| C5 | `ConcurrentModificationException` (`remove` in for-each); `return` statt `continue` | `DeathListener:205-207` | behoben (4fa99f3) |
| C6 | Endlosschleife: `VOID_AIR`/`CAVE_AIR` ≠ `AIR` | `DeathListener:98-101` | behoben (4fa99f3) |
| C7 | `hasDeathSkull()`/`getWorldInventory()` legen die gesuchte Datei an → jeder Kopf ist ein Death-Skull | `FileConfig:56-117`, `JsonDocument:152-161` | behoben (a5b873f) |
| C8 | Blockierende DB-Calls auf Main-Thread (Join/Quit/Death/Home inkl. TabComplete); `reconnect()` synchron; NPE bei null-Ergebnis | `JoinLeaveListener:60-63, 93-96`, `DeathListener:77-80`, `HomeCommand:55-158`, `HibernateConnection:132-154` | behoben (4ab4a77) |
| C9 | Lost Updates durch Read-Modify-`merge` in getrennten Sessions | `PlayTime:45-48`, Death/Join/Quit | behoben (2f0540b) |

## Should-Fix

| ID | Problem | Ort | Status |
|---|---|---|---|
| S1 | Kein Transaktions-Rollback | `PlayerDatabase:53-63, 135-137`, `HomeDatabase:98-119` | behoben (580539c) |
| S2 | `openSession()` kann null liefern | `HibernateConnection:137, 152` | behoben (580539c) |
| S3 | Race: `openSession`/`test` nicht synchronisiert, `sessionFactory` nicht volatile | `HibernateConnection` | behoben (580539c) |
| S4 | Toter Code `getHibernateConnection() == null` | `Databases:103` | behoben (580539c) |
| S5 | Unsynchronisierte Lazy-Singletons | `Databases`, `MySQLConfig`, `StorageConfig`, `AFKDetector`, `DayNight` | behoben (db8cba4, Singletons durch DI ersetzt) |
| S6 | Shutdown-Reihenfolge: DB vor Tasks geschlossen → Reconnect-Leak nach Disable | `CyberEnte:91-102` | behoben (2f1de46, 580539c) |
| S7 | Doppelte Query / doppeltes Speichern | `PlayerDatabase:51/58`, `JoinLeaveListener:61-63` | behoben (2f0540b) |
| S8 | Check-then-act über zwei Sessions | `HomeDatabase:83, 111` | behoben (580539c) |
| S9 | `hbm2ddl=update`, `FORMAT_SQL`, `AUTOCOMMIT` + Transaktionen, kein Connection-Pool | `HibernateConnection:71-75` | teilweise (580539c) – kein Connection-Pool, muss CyberEnte-Extended liefern; `hbm2ddl=update` bewusst |
| S10 | `HashMap` mit Zugriff aus mehreren Threads | `AFKDetector:40-41`, `DeathListener:58` | behoben (44a0fe3, 4fa99f3) |
| S11 | `Bukkit.getOnlinePlayers()` vom Executor-Thread | `PlayTime:44` | behoben (09ae604) |
| S12 | `playSound(getLocation())` im async Chat-Thread | `ChatListener:82-85` | behoben (4c3f4ce) |
| S13 | `futureRef.get()` beim ersten Lauf null | `ChickenPlantListener:79-91` | behoben (44a0fe3) |
| S14 | Task-Handles für AFK/DayNight/PlayTime nicht gespeichert | `special/*` | behoben (44a0fe3) |
| S15 | `bossBar` null während Task läuft → NPE | `DayNight:62, 87-92` | behoben (44a0fe3) |
| S16 | `cleanUp` entfernt das gemeinsame AFK-Team bei jedem Quit | `AFKDetector:58-65, 138-147` | behoben (2caf758) |
| S17 | XP-Wiederherstellung falsch (`(int) getExp()` = 0, Level addiert) | `DeathListener:156-157` | behoben (4fa99f3) |
| S18 | Map-Eintrag-Leak; Death-Datei vor dem Öffnen gelöscht | `DeathListener:148, 174-175` | behoben (4fa99f3) |
| S19 | Drops werden trotz keepInventory geleert | `DeathListener:95-96` | behoben (4fa99f3) |
| S20 | `TextReplacementConfig.match(String)` interpretiert Regex | `ChatListener:75-77, 101-105` | behoben (4c3f4ce) |
| S21 | MiniMessage-Injection über User-Input | `Message:49-54`, `ChatListener:56-58` | behoben (4c3f4ce) |
| S22 | Chat-Event gecancelt + rebroadcast (bricht Signing/andere Plugins) | `ChatListener:49` | behoben (4c3f4ce) |
| S23 | ChatImage-Rendering: Zeilen verloren, x/y vertauscht | `ChatImage:166-181, 209` | behoben (b89d83b) |
| S24 | `/ci`: blockierender Download, SSRF, keine Limits, keine Permission | `ChatImageCommand:53, 78`, `ChatImage:103-109` | behoben (b89d83b) |
| S25 | Jeder Klick spawnt neues Sitz-Schwein | `StairSittingListener:69-113` | behoben (6a8d9f3) |
| S26 | Mond/Mars: Copy-Paste-Message | `WorldChangeListener:115-126` | behoben (6a8d9f3) |
| S27 | `return false` druckt zusätzlich Usage | `VehicleCommand:55` | behoben (72a6173, a461615) |
| S28 | `CustomGenerator.valueOf` wirft bei unbekannter ID | `CyberEnte:111` | behoben (6a8d9f3) |
| S29 | Keine Permissions (`/clearchat`, `/ci`, `/vehicle`) | `CyberEnte:132-143` | behoben (72a6173, a461615) |
| S30 | `CheatBlockListener` nicht registriert, TODO.md sagt erledigt | `CyberEnte:122` | bewusst offen – Listener bricht jeden Gamemode-Wechsel außer Survival ab und kollidiert mit Creative in Mond/Mars (Kommentar in `CyberEnte`) |
| S31 | Homes `list`/`set`/`delete` anlegbar, aber nicht erreichbar | `HomeCommand` | behoben (91388e0) |
| S32 | World-Erstellung/-Unload, Scoreboard, weltweite Entity-Iteration auf Folia nicht unterstützt | `WorldLoader`, `WorldsCommand`, `CustomWorldCreator`, `AFKDetector`, `VehicleListener:46-50`, `StairSittingListener:50-54` | behoben (44a0fe3, 95c84d4) – Features auf Folia deaktiviert |

## Nice-to-have (Anti-Patterns)

| ID | Problem | Status |
|---|---|---|
| N1 | Service-Locator `CyberEnte.getInstance()` 40+× in ~20 Dateien | behoben (db8cba4) |
| N2 | God-Classes: `WorldsCommand`, `DeathListener`, `JoinLeaveListener` | behoben (fix/open-points-7) – `WorldManagement`/`WorldGroups`, `DeathSkullListener`, `PlayerSessionListener` |
| N3 | Duplikate (Chicken, DayNight-Zweige, ChatImage-Zweige, DB try/catch) | behoben (c6c64c4 Chicken, b89d83b ChatImage, 580539c DB-try/catch; DayNight-Zweige, Join/Leave-Vorlage, Treppen-Yaw in fix/open-points-7) |
| N4 | Verschluckte Exceptions / null-Returns; `InterruptedException` ohne Re-Interrupt | behoben (580539c, 4ab4a77; fix/open-points-7: Welt-/Inventar-Fehler werden geloggt, kaputte JSON-Dateien gesichert statt NPE) |
| N5 | Magic Numbers | behoben (fix/open-points-7) – benannte Konstanten; Partikel-Werte der Animationen bleiben als Gestaltung inline |
| N6 | Legacy-APIs (`§`, `setDisplayName`, `setLore`, `setCustomName`, `Base64Inventory`) | behoben (c6c64c4; fix/open-points-7: `Base64Inventory` entfernt) |
| N7 | Gemischte Sprache in Messages | behoben (fix/open-points-7) – alle Spieler-Meldungen Deutsch, Logs bleiben Englisch |
| N8 | README veraltet (Config-Dateien, NBTAPI, Homes, Permissions) | behoben (README/TODO aktualisiert) |

## Neu gefunden & behoben (während der Umsetzung)

| Problem | Ort | Status |
|---|---|---|
| Auto (`/vehicle`) fuhr praktisch nicht: Boot an Land, Steuerung über `PlayerMoveEvent`, das beim Mitfahren nicht feuert. Neu gebaut: unsichtbares Baby-Schwein als Sitz (Physik, Stufen), Modell aus Block-Displays als Passagiere, Steuerung über `Player#getCurrentInput()` | `vehicles/Car.java`, `vehicles/CarModel.java`, `listeners/VehicleListener.java` | behoben (Co-Review PR #7) |
| Path Traversal: `/worlds delete ..` hätte das Server-Verzeichnis löschen können; Weltnamen jetzt `[a-z0-9_-]{1,64}` + Ordner muss direkt im World-Container liegen; Default-Welt kann nicht entladen werden | `utils/worlds/CustomWorldCreator.java:47`, `commands/WorldsCommand.java` | behoben (95c84d4) |
| Death-Skulls konnten durch Block-Explosionen (Bett, Respawn-Anker) zerstört werden – `BlockExplodeEvent` zusätzlich behandelt | `listeners/DeathListener.java` | behoben (4fa99f3) |
| MiniMessage-Tags in Home-Namen; Homes jetzt `[\p{L}\p{N}_-]{1,32}` | `commands/HomeCommand.java:55` | behoben (91388e0) |
| `/ci`: Redirects auf interne Adressen; Redirects werden manuell (max. 3) verfolgt und jeweils geprüft | `utils/ChatImage.java` | behoben (b89d83b) |
| `/worlds delete` konnte beliebige Ordner im World-Container (Server-Root) löschen, z. B. `plugins`, `logs`; jetzt nur Ordner mit `level.dat`, Default-Welt samt `_nether`/`_the_end` geschützt. `/worlds delete` löscht nur in `storage.json` registrierte Welten, andere Welten separat über `/worlds forcedelete` (Permission `cyberente.worlds.forcedelete`) | `utils/worlds/CustomWorldCreator.java`, `commands/WorldsCommand.java` | behoben (Co-Review PR #7) |
| Death-Skull: Items gingen verloren, wenn der Server stoppt oder abstürzt, während das Inventar offen ist. Die Datei bleibt jetzt bis zum Schließen bestehen (nur XP wird beim Öffnen entfernt), bei Stop wird der Rest-Inhalt in `onDisable` zurückgeschrieben. Bei einem Absturz können Items doppelt existieren – bewusst lieber doppelt als verloren | `listeners/DeathListener.java`, `CyberEnte.java` | behoben (Co-Review PR #7) |
| Chicken-Struktur überschrieb Blöcke (inkl. Kisten) und das Huhn erstickte im Fundament; Struktur jetzt daneben und nur bei freiem Platz in der eigenen Region, sonst Partikel | `listeners/chicken/RandomChickenReward.java` | behoben (Co-Review PR #7) |
| Loot-Schwert hatte `Enchantment.POWER` (Bogen) statt `SHARPNESS` | `listeners/chicken/RandomChickenReward.java` | behoben (Co-Review PR #7) |
| Wachsendes Huhn blieb nach Chunk-Unload als schwebendes, unverwundbares Baby stehen; bis zum Ende des Wachsens nicht persistent | `listeners/ChickenPlantListener.java` | behoben (Co-Review PR #7) |
| `/home set` / `/home delete` ohne Namen meldeten „Home set wurde nicht gefunden“ statt der Nutzung | `commands/HomeCommand.java` | behoben (Co-Review PR #7) |
| DropChest duplizierte Items: Passte nur ein Teil des Stapels in die Truhe, blieb trotzdem der ganze Stapel liegen; jetzt liegt nur der Rest am Boden | `listeners/DropChestListener.java` | behoben (fix/open-points-7) |

## Offene Punkte / Risiken

| Punkt | Details |
|---|---|
| Nicht live getestet | Nur `./gradlew build` grün. Kein Test auf Paper-/Folia-Server oder gegen echte MariaDB. |
| `/ci` DNS-Rebinding | Host wird vor dem Verbinden geprüft, `HttpClient` löst erneut auf – theoretisch umgehbar. Bewusst akzeptiert (nur OPs), im Javadoc von `ChatImage#validateUri` dokumentiert. |
| `/ci` ohne Rate-Limit | behoben – Rate-Limit /ci: 30 s Cooldown, Bypass `cyberente.chatimage.bypasscooldown`. |
| Alte Home-Namen | Bestehende Homes mit Zeichen außerhalb `[\p{L}\p{N}_-]` sind per `/home` nicht mehr erreichbar. |
| Sitz-/Auto-Entities nicht persistent | `setPersistent(false)` – werden beim Chunk-Unload nicht gespeichert (akzeptiert, ADR-013). |
| Click/Hover im Chat für OPs | OPs (`cyberente.chat.advanced`) können Click-Events wie `run_command` einbetten – bewusst so gewollt (ADR-011). |
| Alte Home-Namen | Homes mit Zeichen außerhalb `[\p{L}\p{N}_-]` sind nicht mehr per `/home` erreichbar (akzeptiert, ADR-014). |
| Home-Tab-Cache | Ist die DB beim Join down, bleibt der Cache bis zum nächsten Join oder set/delete leer. |
| Deprecated APIs | Behoben: `Skull#setOwningPlayer` → `setProfile` (`53a278e`), `FixedMetadataValue` → UUID-Set, `customModelData(int)` → `CustomModelDataComponent` (fix/open-points-7). |
| Death-Skull schließen | Items werden direkt im Close-Handler gedroppt (nicht über den Scheduler), danach wird die Datei gelöscht. Okay, solange der Spieler beim Skull steht. |
| `Base64Inventory` | entfernt (fix/open-points-7). |
