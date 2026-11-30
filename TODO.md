# ✅ TODO – CyberEnte Plugin

> Reihenfolge und Pläne für die nächsten Punkte: [docs/next-steps.md](docs/next-steps.md)

## 🐣 Features in Entwicklung

> *Hinweis: Entwicklung ggf. später geplant*
- [ ] **InfoWorld** – Eigene Hub-Welt mit Infos (z.B. Koordinaten), zurückgestellt – Konzept: [docs/concepts/info-world.md](docs/concepts/info-world.md)
- [X] **MondWorld** – Mond-Welt mit Mond-Items (Astronautenanzug, Mondstein, etc.) -> andere Gravitation und Mobs
- [X] **DayNight-Timer** - Zeigt an, wie lange es bis zur Nacht oder Tag dauert
- [X] **Flaggen** – Länderflaggen, die im Wind wehen (Block-Displays an einem selbst gebauten Fahnenmast, `/flag`) – Konzept: [docs/concepts/flags.md](docs/concepts/flags.md)
  - [ ] Auf Paper, Folia, Canvas und mit Geyser (Abbauen per Hand) live testen
  - [ ] Bedrock: wehendes Modell aus dem Resource Pack (ab v2.2.0, Item `cyberente:flag_<id>` auf einem Marker-Rüstungsständer, nur mitgelieferte Entwürfe) mit Geyser testen – Ersatz für das Fake-Banner, das auf Bedrock schwarz blieb
  - [X] Flaggen auch oben auf Säulen und seitlich an Wänden (je mind. 3 volle Blöcke hoch), Größe als Länge × Höhe (`/flag item de 4x2`)
  - [ ] Säule, Wand und gestreckte Flaggen im Spiel testen (Java und Bedrock)
  - [ ] Später: Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item

---

## 💬 Commands

- [ ] **/cyberente help** – Hilfeseite im Spiel (Befehle je nach Berechtigung, Themen wie Flaggen, Schilder, Auto) plus `docs/help.md` für Spieler

- [x] **/clearchat** – Löscht den Chat für alle Spieler
- [x] **/ping** – Zeigt den Ping eines Spielers (nur Java-Spieler)
- [X] **/chatimage** (`/ci`) – Bilder im Chat senden können (30 s Cooldown, Bypass `cyberente.chatimage.bypasscooldown`)
- [X] **/afk** – Setzt den Spieler in den AFK Modus
- [X] **/vehicle [farbe]** (`/av`) - Spawnt ein fahrbares Auto (WASD, Hupe, Tacho, 12 Farben)
- [X] **/worlds** - Teleportiert/Generiert andere Welten (auf Folia nur `tp`, auf Canvas vollständig)
- [X] **/trash** - Öffnet einen Mülleimer
- [X] **/home** - Homes setzen, auflisten, löschen und dorthin teleportieren
- [X] **/seen** - Zeigt den letzten Online-Zeitpunkt eines Spielers an – Konzept: [docs/concepts/player-commands.md](docs/concepts/player-commands.md)
- [X] **/playtime** - Zeigt die Spielzeit eines Spielers an – Konzept: [docs/concepts/player-commands.md](docs/concepts/player-commands.md)
- [X] **/death** - Zeigt die Tode eines Spielers an – Konzept: [docs/concepts/player-commands.md](docs/concepts/player-commands.md)
- [X] **/info** - Zeigt Infos über den Server/Spieler an – Konzept: [docs/concepts/player-commands.md](docs/concepts/player-commands.md)
- [X] **/invsee** - Zeigt das Inventar eines Spielers an (online; offline später über die NBT-API) – Konzept: [docs/concepts/player-commands.md](docs/concepts/player-commands.md)

---

## 🎧 Event Listener (Spielverhalten)

- [x] **Farbiger Chat** – Unterstützung für Farben & MiniMessage (Style-Tags für alle, voller Tag-Satz mit `cyberente.chat.advanced`)
- [ ] **CheatBlock** – Blockiert Teleports & GameMode-Wechsel für alle – *deaktiviert*: kollidiert mit dem Creative-Modus in Mond/Mars-Welten
- [x] **JoinLeave** – Eigene Join-/Leave-Messages
- [x] **DropChest** – Items in Kisten werfen
- [x] **DeathListener** – Spieler stirbt → Kopf + Items an Ort
- [x] **StairSitting** – Schild auf Treppe = Spieler kann sitzen
- [X] **ChickenGrow** – Hühner auf Feldern anpflanzen und wachsen lassen
- [X] **AFK-Manager** – AFK-Spieler automatisch als AFK kennzeichnen
- [X] **Playtime** – Spielzeiten der Spieler erfassen und speichern
- [X] **Seen** – Zeigt den letzten Online-Zeitpunkt eines Spielers an
- [X] **Replanter** – Felder nach dem Ernten automatisch wieder bepflanzen
- [X] **Todes Nachricht** – Zeigt beim Tod des Spielers eine zufällige Beleidigung an – Konzept: [docs/concepts/death-messages.md](docs/concepts/death-messages.md)
- [X] **Death Zähler** – Zählt die Tode der Spieler
- [X] **Fahrzeuge** – Fahrzeuge mit dem man rumfahren kann (`/vehicle`, kurz `/av`)
- [X] **Chicken anbauen** - erzeugt random Entitäten/Strukturen (Hase, Blitz, Partikel, Loot-Struktur), schaltbar über `chickenRewardEnabled` in `storage.json`
- [ ] **Random Rezepte** - Auf einer eigenen Welt sind alle Rezepte zufällig – Konzept: [docs/concepts/random-recipes.md](docs/concepts/random-recipes.md) – angefangen auf Branch `wip/random-recipes` (nur die Zuordnung)
- [ ] **New Dimensions** – weitere Planeten-Welten wie Mond und Mars mit eigenen Generatoren
- [X] **Farbige Schilder** – Farbig auf Schildern schreiben (`&`-Codes und MiniMessage-Style-Tags, Farben bleiben beim erneuten Bearbeiten erhalten) – Konzept: [docs/concepts/colored-signs.md](docs/concepts/colored-signs.md)
  - [ ] Erneutes Bearbeiten live testen (Fake-Update + `openSign`), Bedrock über Geyser
  - [X] Phase 2: `/sign` für Zeilen, Verläufe, `clear` und `copy`/`paste`
- [ ] **Auto: Resource-Pack-Modell** – Bedrock kennt keine Display-Entities. Bedrock-Spieler sehen jetzt einen unsichtbaren Rüstungsständer, der das Item `cyberente:car_<farbe>` auf dem Kopf trägt; Geyser zeigt dafür das 3D-Modell aus dem [Resource Pack](https://github.com/keksgauner/minecraft-cyberente-resource-pack) (ab v2.2.0). Für Java-Spieler versteckt.
  - [X] Mit Geyser getestet (vom User bestätigt): Modell sichtbar, Vorderseite vorne, Höhe (sonst `BEDROCK_Y_OFFSET` in `scripts/generate_car.py` im Pack anpassen), dreht mit
  - [X] Steuerung (`Player#getCurrentInput()`) für Bedrock-Spieler über Geyser (vom User bestätigt)
  - [ ] Später, Java: Auto-Modell als Item-Model auf einem `ItemDisplay` statt der 16 Block-Displays (Item-Modell ist im Pack schon da)

---

## 🔧 Utils

- [x] **Konfiguration** – JSON-basiert, umgesetzt mit GSON
- [x] **NbtInventory** – Serialisiert ItemStacks/Inventare über die NBT-API nach Base64 (und zurück); hat `Base64Inventory` ersetzt (entfernt)
- [x] **Image2Chat** – Konvertiert ein Bild in ein Chat-kompatibles Textformat
- [x] **CustomItem** – Erstellen von benutzerdefinierten Items
- [x] **CustomShapedRecipe** – Erstellen von benutzerdefinierten Rezepten

---

## 🧹 Technische Schulden & offene Punkte

> Details siehe [docs/findings.md](docs/findings.md)

- [x] **God-Classes aufteilen** – `WorldsCommand` → `WorldManagement` + `WorldGroups`, `DeathListener` → + `DeathSkullListener`, `JoinLeaveListener` → + `PlayerSessionListener` (N2)
- [x] **Magic Numbers** durch benannte Konstanten ersetzen (N5)
- [x] **Einheitliche Sprache** – alle Spieler-Meldungen auf Deutsch (N7)
- [x] **Legacy-APIs ersetzen** – `Base64Inventory` entfernt, `§`/`setDisplayName`/`setLore`/`setCustomName` kommen nicht mehr vor (N6)
- [x] **Duplikate & verschluckte Exceptions** abgebaut (N3, N4)
- [ ] **/ci DNS-Rebinding** – bewusst akzeptiert (nur OPs), siehe `ChatImage#validateUri`
- [ ] **Connection-Pool** für Hibernate – muss CyberEnte-Extended liefern (S9), nicht in diesem Repo
- [ ] **Live testen** – auf echtem Paper-, Folia- und Canvas-Server sowie gegen echte MariaDB
- [x] **Deprecation-Warnung** in `DeathListener` (`Skull#setOwningPlayer` → `setProfile`)
- [x] Weitere deprecated APIs ersetzt: `FixedMetadataValue` (`StairSittingListener`), `customModelData(int)` → `CustomModelDataComponent`
