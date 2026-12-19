# Konzept: Schnellmenü für Java und Bedrock (Quick Actions)

Status: **umgesetzt** (Phase 1 bis 3); `/menu` öffnet live auf Bedrock, der Rest ist noch nicht
live getestet. Technik: ADR-023. Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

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

- **`commands/MenuCommand`** öffnet über `menu/QuickMenu` per `player.showDialog(dialog)` einen Dialog vom Typ
  *multi action* (Knopfliste, Spalten einstellbar). Der Dialog wird **pro Aufruf** mit
  `Dialog.create(…)` gebaut – kein Registry-Eintrag, daher kein Bootstrap nötig.
- **Knöpfe** stehen als Enum `QuickMenu.Entry` im Code (Text-Schlüssel + Permission), die Texte
  in `messages.json` (ADR-022). `QuickMenuTest` prüft, dass jede Permission in `paper-plugin.yml` steht.
- **Aktion:** Knöpfe lösen einen Server-Callback aus (`DialogAction.customClick` mit
  `ClickCallback`), nicht `run_command` – so fragt der Client nicht nach („Befehl ausführen?“), und
  das Plugin prüft die Permission beim Klick erneut. Der Callback führt den Befehl per
  `scheduler.runOn(player, () -> player.performCommand(befehl))` aus.
- **Untermenüs** für Befehle mit Argumenten:
  - **Auto:** oben die aktuelle Wahl (Modell, Farbe, Hupe), Knöpfe „Losfahren“ (`/vehicle`), „Modell wählen“,
    „Farbe wählen“, „Hupe wählen“. Modell- und Farbwahl (aktuelle Wahl markiert) → `/vehicle model <model>` bzw.
    `/vehicle color <color>`, danach wieder das Auto-Menü; Hupenwahl bleibt zum Anhören in der Hupenliste
  - **Homes:** ein Knopf pro Home (teleportiert; Liste aus dem Cache, keine DB im Dialog-Aufbau),
    „Neues Home hier setzen“ und „Home löschen“. Setzen: Namensfeld mit einem einzigen Knopf
    (Dialog-Typ *notice*; Schließen ohne Namen = zurück, Name wird wie bei `/home set` geprüft).
    Löschen: ein Knopf pro Home, dann Rückfrage (Typ *confirmation*) – nur Klicks, auch auf Bedrock.
    Grund: Geyser zeigt einen Dialog mit Eingaben **und** mehreren Knöpfen als Formular mit einem
    Auswahlfeld „Aktion“ statt Knöpfen; ohne Eingaben werden es echte Knöpfe.
  - **Schild:** Hinweis mit den möglichen Formaten (`&`-Codes inkl. `&#rrggbb`, MiniMessage), vier
    Texteingaben, vorbelegt mit dem aktuellen Text des angeschauten Schilds samt `&`-Codes →
    „Speichern“ setzt alle Zeilen auf einmal (`SignCommand#setLines`); Knöpfe für `gradient` (zwei
    Farbauswahlen), `clear`, `copy`, `paste`. `gradient`, `clear` und `copy` übernehmen vorher den
    eingegebenen Text (`SignCommand#prepareLines`) – auf Bedrock sind die Knöpfe eine Auswahl im
    selben Formular, der Text ginge sonst verloren. Schaut der Spieler auf kein Schild, Hinweis
    statt Dialog.
  - **Flagge:** Auswahl Design (Dropdown aller Designs), Größe (`klein`/`mittel`/`gross`) und
    Anzahl → `/flag item …`; Knöpfe `remove` und `list`.
  - **Statistiken:** `/playtime`, `/death`, `/seen`, `/info` für sich selbst.
  - **OP:** Spielmodus (4 Knöpfe) → `/gm <modus>`; Welten (Liste) → `/worlds tp <welt>`.
  - `/ci` bleibt im Chat.
- Eingaben aus Dialogen laufen über denselben Befehl wie im Chat, also durch dieselbe
  Prüfung (keine MiniMessage-Injection, Längen, Permissions).
- **Bedrock:** Geyser zeigt den Dialog als Formular. Zusätzlich kann `/menu` auf Bedrock über den
  Chat-Befehl oder die Geyser-Befehlsvorschläge erreicht werden.

### Phase 2: Quick Actions

Damit das Menü auf Java über die **Quick-Actions-Taste** und auf Bedrock über
`/geyser quickactions` aufgeht, muss ein Dialog im Dialog-Tag `minecraft:quick_actions` stehen,
also in der Registry.

Umgesetzt mit einem **Datapack** (`menu/QuickActionsDatapack`), das das Plugin beim Start nach
`<hauptwelt>/datapacks/cyberente-menu/` schreibt: ein `notice`-Dialog mit einem Knopf „Menü
öffnen“, der die Custom-Click-ID `cyberente:menu` sendet; `listeners/QuickMenuListener` öffnet dann
das Menü. Wirkt nach dem nächsten Neustart. Verworfen: Bootstrapper, der den Dialog direkt in die
Registry schreibt (ADR-023).

### Phase 3: Menü-Item

`/menu item` gibt dem Spieler eine leuchtende Uhr „Menü“ (`menu/MenuItem`, erkannt an einem
Schlüssel im PersistentDataContainer, maximal 1 pro Stack). Wer schon eines im Inventar hat,
bekommt keins mehr; bei vollem Inventar fällt es vor die Füße. Rechtsklick in die Luft oder auf
einen Block und Linksklick in die Luft öffnen das Menü (`listeners/QuickMenuListener`); der Block
(Tür, Truhe …) wird dabei nicht benutzt. Der Linksklick ist für Bedrock: Der Client meldet bei
einer Uhr keinen Rechtsklick in die Luft, nur den Armschwung. Eine Uhr ist kein Crafting-Zutat
und wird von keinem Dorfbewohner gekauft – das kostenlose Item gibt also nichts her. Vanilla-Item: sieht auf Java und Bedrock ohne Pack gleich aus.

## Folia

- `showDialog` ist Spieler-Arbeit → aus dem Befehl heraus (läuft im Thread des Spielers) direkt.
- In welchem Thread `ClickCallback` auf Folia läuft, ist nicht dokumentiert → immer per
  `runOn(player, …)` weitergeben, keine Welt-API direkt im Callback.
- Nach `onDisable` lehnt der gestoppte Scheduler die `runOn`-Aufrufe der Callbacks ab.

## Entscheidungen (User, 2026-12-01)

1. **Name:** `/menu`, Alias `/m`, Permission `cyberente.menu` (`true`).
2. **Inhalt:** Auto, Homes, AFK, Mülleimer, Todesnachrichten an/aus, Hilfe, Statistiken,
   Schild, Flagge; für OPs zusätzlich Spielmodus und Welten. Jeder Knopf nur mit der Permission
   des Befehls.
3. **Phase 2:** Variante b (Datapack mit einem Knopf „Menü öffnen“); Variante a nur, wenn sich
   b als nicht machbar herausstellt.
4. **Menü-Item** (geändert am 2026-12-01, vorher „kein Menü-Item“): `/menu item` gibt eine leuchtende
   Uhr (Vanilla, kein Pack nötig), Rechtsklick öffnet das Menü. Nur per Befehl, kein fester Slot,
   nicht beim Join; ein Item pro Spieler.

## Noch zu prüfen (live)

- Geyser: Formulare für Knöpfe, Texteingaben, Auswahllisten und Schieberegler; Callbacks kommen an.
- Quick Actions: Datapack nach dem Neustart aktiv (`/datapack list`), Java-Taste und
  `/geyser quickactions` öffnen den Dialog, „Menü öffnen“ öffnet `/menu`.
- Folia: Knöpfe und Untermenüs ohne Fehler im Log.
- Menü-Item: `/menu item` gibt die Uhr, ein zweites Mal nur den Hinweis; Rechtsklick in die Luft
  und auf einen Block sowie Linksklick in die Luft öffnen das Menü, Truhen/Türen gehen dabei nicht
  auf. Bedrock: Rechtsklick in die Luft kommt nicht an (live gesehen), Linksklick in die Luft prüfen.
- Hilfe-Knopf auf Bedrock: Formular mit Themen und Befehlsliste statt Chat-Ausgabe.
