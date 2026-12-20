# Konventionen

Gilt für neuen und geänderten Code in diesem Repo und den Submodulen. Den Bestand beim Anfassen angleichen
(Pfadfinderregel), nicht ungefragt großflächig umbauen.

## Patterns statt Anti-Patterns

**Bevorzugt:** eine Aufgabe pro Klasse (Befehl → Service → Datenbank), Constructor Injection, reine Regeln als
kleine testbare Klassen, Strategy/Enum/Registry statt langer `switch`-Ketten, Records und `Optional`, frühe Returns,
Konstanten statt Magic Numbers, sprechende Namen. Pakete nach Fachbereich (`vehicles/`, `flags/`, `menu/`,
`sitting/`): keine neuen Klassen in `commands/`, `listeners/`, `utils/`, beim Anfassen umziehen.

| Anti-Pattern | Stattdessen |
|---|---|
| God Class | Klassen schneiden; Richtwert Klasse < ~400, Methode < ~40 Zeilen |
| Singleton, Service Locator, `static` veränderlicher Zustand | Konstruktor-Übergabe (ADR-003), lokal oder immutable |
| verschluckte Exceptions, pauschales `catch (Exception)` | gezielt fangen, loggen oder begründen |
| Magic Strings, Spielertexte im Code | Konstanten, Texte in `messages.json` |
| Flag-Parameter, nackte Strings für Typen | Enums, eigene Typen |
| Seiteneffekte an falscher Stelle (IO im Konstruktor, Logik im Listener) | Service |
| Fremd-Plugins über Reflection oder interne Klassen | ihre offizielle API, `compileOnly`, optional im Deskriptor |
| toter Code, Over-Engineering | löschen, KISS/YAGNI |

Gefundene Anti-Patterns kurz nennen (Muster, Fundstelle, Vorschlag); nur Sicherheitsfehler nebenbei beheben, den
Rest in `docs/findings.md` notieren.

## Aufräumen

- **Unnötiges entfernen:** Kleinkram (ungenutzte Imports, Konstanten, Message-Schlüssel, Config-Felder,
  auskommentierter Code) direkt löschen. Toter Code, Tools und Notizen, die vielleicht noch gebraucht werden, kommen
  ins [Archiv](../../archive/README.md). Vorher die Nutzung prüfen, auch in den Submodulen und im Pack.
- **Configs klein halten:** nur Werte, die ein Betreiber wirklich ändert; neue Schalter mit sicherem Standard.
  Alles andere als Konstante im Code. Keine Kommentare in den JSON-Vorlagen, die Erklärung steht in
  `docs/configuration.md`. Logs nennen Datei und Schlüssel, nie Werte.
- **Doku und Regeln klein halten:** Die Doku beschreibt den aktuellen Zustand, Geschichte steht in Git. Erledigtes
  entfernen. Jede Regel steht nur einmal: Die Submodule verweisen hierher statt zu kopieren.

## Code

- **Sprache:** Antworten, Doku und Spielertexte Deutsch; Code, Kommentare, Logs und Javadoc Englisch. Kurzes Javadoc
  in einfacher Sprache für alles Öffentliche.
- **Felder `private`;** package-private nur mit Grund.
- **Gliederung:** größere Klassen mit `// region Name` … `// endregion`, keine `// ----`-Trennkommentare.
- **Befehle** über Paper-Brigadier (ADR-021): neue Befehle in `registerCommands()`, bei festen Werten `TreeCommand`.
  `args[x]` zuerst einer benannten Variable zuweisen. Hauptbefehle englisch, Aliase dürfen deutsch sein.
- **Texte** in `src/main/resources/storage/messages.json` (MiniMessage), im Code
  `this.messages.send(spieler, "bereich.name", werte…)` (ADR-022). Spielereingaben nur als Platzhalter `{0}`.
- **Hilfe:** neue Themen in `storage/help.json` **und** `docs/help.md`.
- **JSON** über `utils/configuration/JsonFiles`, keine eigenen Lader.
- **Sonderzeichen** in Literalen und JSON-Ressourcen als Unicode-Escape (`█`), Umlaute dürfen bleiben.
- **Adventure** statt Legacy (`§`, `setDisplayName`, `setLore`); Items über `setItemModel(...)`.
- **Folia:** Regeln in [folia.md](../folia.md): Welt und Entities nur im Thread ihrer Region, DB nur asynchron.

## Build und Tests

- `./gradlew build` führt `spotlessApply` und die JUnit-Tests aus, danach den Diff prüfen. Reine Logik bekommt Tests
  unter `src/test/java`.
- Testserver: `./gradlew runServer` (Paper) bzw. `runFolia`, nur auf Wunsch starten.
- Läuft Gradle lokal nicht, ist die CI der Maßstab; PRs über die `gh`-CLI.

## Doku mitpflegen

`commands.md`, `features.md`, `configuration.md`, Konzept-Status, `TODO.md`, `findings.md` (nur Offenes); bei
Architektur-Änderungen `architecture.md` und ein ADR in `decisions.md`.
