# Konzept: Schnellmenü für Java und Bedrock (Quick Actions)

Status: **entschieden, nicht umgesetzt** (Entscheidungen unten). Pfade relativ zu
`src/main/java/de/datenente/cyberente/`.

## Ausgangslage

Bedrock-Spieler mit OP sehen im Chat unter dem Zahnrad eine feste Befehlsliste (Weltspawnpunkt
setzen, Teleportieren, Uhrzeit, Wetter). Diese Liste baut der Bedrock-Client selbst; weder Geyser
noch das Plugin können sie ändern. Unsere Befehle sind auf Bedrock nur über den Chat erreichbar
(seit ADR-021 immerhin mit Auswahllisten).

Seit Minecraft 1.21.6 gibt es **Dialoge**, seit 1.21.7 mit Paper-API (`io.papermc.paper.dialog`).
Geyser übersetzt Dialoge in Bedrock-Formulare (Knopf-Dialoge als einfaches Formular, Eingaben als
benutzerdefiniertes Formular). Ein Dialog reicht also für beide Editionen – ohne Floodgate-Forms
und ohne neue Abhängigkeit.

## Ziel

Ein Menü mit Knöpfen für die wichtigsten Befehle, das Java- und Bedrock-Spieler gleich bedienen.
Jeder sieht nur Knöpfe für Befehle, die er benutzen darf (wie `/cyberente help`).

## Umsetzung

### Phase 1: Befehl `/menu`

- **`commands/MenuCommand`** öffnet per `player.showDialog(dialog)` einen Dialog vom Typ
  *multi action* (Knopfliste, Spalten einstellbar). Der Dialog wird **pro Aufruf** mit
  `Dialog.create(…)` gebaut – kein Registry-Eintrag, daher kein Bootstrap nötig.
- **Knöpfe** stehen in einer JSON-Ressource `src/main/resources/storage/menu.json` (wie
  `help.json`, nur in der Jar), je Eintrag: `name`, `command` (ohne `/`), `permission`, Text-Schlüssel
  für Beschriftung und Tooltip in `messages.json` (ADR-022). Ein Test prüft wie `HelpTopicsTest`,
  dass jeder Befehl existiert und jeder Schlüssel da ist.
- **Aktion:** Knöpfe lösen einen Server-Callback aus (`DialogAction.customClick` mit
  `ClickCallback`), nicht `run_command` – so fragt der Client nicht nach („Befehl ausführen?“), und
  das Plugin prüft die Permission beim Klick erneut. Der Callback führt den Befehl per
  `scheduler.runOn(player, () -> player.performCommand(befehl))` aus.
- **Untermenüs** für Befehle mit Argumenten:
  - **Auto:** Farbwahl (12 Knöpfe) → `/vehicle <farbe>`
  - **Homes:** Liste der Homes (aus dem Cache, keine DB im Dialog-Aufbau) + „Home setzen“ mit
    Texteingabe (Name wird wie bei `/home set` geprüft)
  - **Schild:** vier Texteingaben, vorbelegt mit dem aktuellen Text des angeschauten Schilds
    samt `&`-Codes → je geänderte Zeile `/sign <n> <text>`; Knöpfe für `gradient` (zwei
    Eingaben), `clear`, `copy`, `paste`. Schaut der Spieler auf kein Schild, Hinweis statt Dialog.
  - **Flagge:** Auswahl Design (Dropdown aller Designs), Größe (`klein`/`mittel`/`gross`) und
    Anzahl → `/flag item …`; Knöpfe `remove` und `list`.
  - **Statistiken:** `/playtime`, `/death`, `/seen`, `/info` für sich selbst.
  - **OP:** Spielmodus (4 Knöpfe) → `/gm <modus>`; Welten (Liste) → `/worlds tp <welt>`.
  - `/ci` bleibt im Chat.
- Eingaben aus Dialogen laufen über denselben Befehl wie im Chat, also durch dieselbe
  Prüfung (keine MiniMessage-Injection, Längen, Permissions).
- **Bedrock:** Geyser zeigt den Dialog als Formular. Zusätzlich kann `/menu` auf Bedrock über den
  Chat-Befehl oder die Geyser-Befehlsvorschläge erreicht werden.

### Phase 2 (optional): echte Quick Actions

Damit das Menü auf Java über die **Quick-Actions-Taste** und auf Bedrock über
`/geyser quickactions` aufgeht, muss es im Dialog-Tag `minecraft:quick_actions` stehen. Das geht
nur, wenn der Dialog in der Registry steht:

- **a) Bootstrap:** Registry-Einträge gehen nur in der Bootstrap-Phase. Dafür braucht das Plugin
  `paper-plugin.yml` statt `plugin.yml` – großer Umbau (eigener Classloader, `depend` auf
  CyberEnte-Extended muss mit `join-classpath` laufen, Permissions/Befehle anders). Eigenes ADR.
- **b) Datapack:** Ein Datapack mit `data/cyberente/dialog/menu.json` und
  `data/minecraft/tags/dialog/quick_actions.json`. Statisch: keine Permission-Filterung, Knöpfe nur
  als `run_command`. Der Quick-Actions-Eintrag könnte aber nur einen Knopf „Menü öffnen“ → `/menu`
  enthalten, der Rest bleibt dynamisch aus Phase 1.

Reihenfolge: Phase 1 bauen und live testen, danach Variante b.

## Folia

- `showDialog` ist Spieler-Arbeit → aus dem Befehl heraus (läuft im Thread des Spielers) direkt.
- In welchem Thread `ClickCallback` auf Folia läuft, ist nicht dokumentiert → immer per
  `runOn(player, …)` weitergeben, keine Welt-API direkt im Callback.
- Callbacks nach `onDisable` nicht mehr ausführen (`closed`-Flag bzw. Scheduler gestoppt).

## Entscheidungen (User, 2026-12-01)

1. **Name:** `/menu`, Alias `/m`, Permission `cyberente.menu` (`true`).
2. **Inhalt:** Auto, Homes, AFK, Mülleimer, Todesnachrichten an/aus, Hilfe, Statistiken,
   Schild, Flagge; für OPs zusätzlich Spielmodus und Welten. Jeder Knopf nur mit der Permission
   des Befehls.
3. **Phase 2:** Variante b (Datapack mit einem Knopf „Menü öffnen“); Variante a nur, wenn sich
   b als nicht machbar herausstellt.
4. **Kein Menü-Item**, der Befehl reicht.

## Noch zu prüfen

- Welche Geyser-Version Dialoge vollständig übersetzt (Callbacks, Texteingaben) – auf dem Server
  mit der installierten Version testen.
- Wie Geyser `customClick` behandelt (Paper-Callbacks laufen über `minecraft:custom`-Aktionen).
- Phase 2: Ob das Plugin das Datapack beim Start selbst nach `<welt>/datapacks/` schreiben kann
  (Datapacks werden beim Serverstart vor den Plugins geladen → wirkt evtl. erst nach dem
  nächsten Neustart) oder ob es als Datei im Release mitgeliefert wird.
