# Plan: Regeln für KI-Agenten

Status: **Plan, noch nicht umgesetzt.** Vorbild sind die Agenten-Regeln von EnderNation
(`minecraft-endernation`, `docs/agents/`). Übernommen wird nur, was ohne das EnderNation-Framework
Sinn ergibt. Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Entscheidungen des Users (2026-12-09)

- **Git:** Arbeit auf einem Feature-Branch, PR nach `master`, nie selbst mergen.
- **Commit-Format:** semantische Commits `<type>(<scope>): <subject>`, **ohne** `[AI]`-Kürzel.
- **GPG:** Commits **ohne** Signatur (`git commit --no-gpg-sign`), obwohl lokal `commit.gpgsign=true` gesetzt ist.
- **Pakete nach Fachbereich:** gilt für neuen und angefassten Code (Pfadfinderregel), kein Umbau des Bestands am Stück.
- **Submodule:** Die Regeln gelten auch für `other/minecraft-cyberente-extended` und `other/minecraft-cyberente-resource-pack`.

## Zielstruktur

| Datei | Inhalt |
|---|---|
| `AGENTS.md` (neu, Repo-Wurzel) | Kurzer Einstieg für alle Agenten: was vorher zu lesen ist, Antworten auf Deutsch |
| `CLAUDE.md` (neu, Repo-Wurzel) | Ein Verweis auf `AGENTS.md` |
| `docs/agents/rules.md` (neu) | Harte Regeln: Rückfragen, Freigaben/Live-Betrieb, ehrlich berichten, unterbrechungssicher arbeiten, Secrets/Daten, Git |
| `docs/agents/conventions.md` (neu) | Code-Konventionen: Clean Code, Anti-Patterns, Pakete, Texte, Configs, Build/Tests (aus `next-steps.md` verschoben) |
| `docs/next-steps.md` | Nur noch Stand, nächste Punkte, Pläne, Stolperfallen; Abschnitt „Arbeitsweise im Repo“ wandert nach `docs/agents/` |
| `AGENTS.md` in beiden Submodulen (neu) | Kurzer Verweis auf die Regeln in `minecraft-cyberente` (GitHub-Link, da einzeln klonbar) plus eigene Besonderheiten |
| `docs/README.md` | Tabelle „Für Entwickler-Agenten“ um `docs/agents/` ergänzen |

Folia-Regeln bleiben in `docs/folia.md` (nur verlinken, nicht doppeln). ADRs bleiben in `docs/decisions.md`.

## Übernehmen aus EnderNation

### Harte Regeln (`docs/agents/rules.md`)

- **Bei Unklarheiten fragen**, nicht raten. Eigene Vorschläge und Annahmen vor der Umsetzung beim User bestätigen lassen,
  erst danach als ADR in `decisions.md` eintragen. Fragen gesammelt stellen.
- **Nichts Produktives ohne konkrete Freigabe:** keine Installation auf dem Server, kein Neustart, keine Änderung an
  Live-Configs, Welten oder Datenbank. Tags und Releases (Plugin, Resource Pack, Extended) nur auf ausdrücklichen Wunsch.
  Achtung: Ein Merge auf `master` mit einer Version ohne Tag (`gradle.properties`, im Pack `package.json`)
  erstellt automatisch Tag `v<version>` und Release (`release.yaml`) – die Version also nur auf Wunsch anheben.
- **Ehrlich berichten:** Prüfstufen getrennt nennen – Quellstand → Build → Tests → live installiert → von Spielern
  abgenommen (Java **und** Bedrock). Keine Folia-/Canvas-Unterstützung behaupten, nur weil `folia-supported` gesetzt
  ist. Tests nie überspringen, um grün zu werden. Abschluss mit echten Commit-SHAs und Prüfstand.
- **Unterbrechungssicher arbeiten:** Arbeitsstand sofort in `docs/next-steps.md` vermerken (was läuft, wie fortsetzen);
  fertige Schritte committen und pushen; Submodule (`other/*`) zuerst committen/pushen, dann die Referenz hier.
- **Secrets und Daten:** nie Zugangsdaten (`mysql.json`), Tokens, `.env`, Spielerdaten oder DB-Dumps committen oder
  ausgeben. Datenbank nur additiv erweitern; Löschen/Umbenennen nur mit Migration, Snapshot und Transaktion.
- **Git:** kein Commit-Verlust – vor dem Löschen eines Branches prüfen, ob alle Commits in `master` oder einem Tag
  stecken, sonst Tag `archive/<branch>` pushen. Kein Force-Push, kein Rewrite, kein Push auf `master`, nie selbst
  mergen. Vor Schreibzugriffen `git status` und `git log` prüfen (es wird parallel gearbeitet).
  Commit-Format und GPG wie oben entschieden.

### Konventionen (`docs/agents/conventions.md`)

- **Pfadfinderregel:** Bestand beim Anfassen angleichen, nicht ungefragt großflächig umbauen. Fehler, die keine
  Sicherheitsprobleme sind, nicht nebenbei beheben, sondern in `findings.md` notieren und fragen.
- **Pakete nach Fachbereich:** neue Features bekommen ein Paket mit allem, was dazugehört (Befehl, Listener, Service,
  Daten), wie heute schon `vehicles/`, `flags/`, `menu/`, `deathmessages/`. Keine neuen Klassen in die Sammelpakete
  `commands/`, `listeners/`, `utils/`; dort liegende Klassen beim Anfassen umziehen. Querschnitt (`scheduler/`,
  `platform/`, `configuration/`, `messages/`, `hibernate/`) bleibt.
  - Folge: Der Plan „Zufallsrezepte-Welt“ in `next-steps.md` legt `listeners/RandomRecipeListener` und
    `commands/RecipesCommand` an – beides nach `recipes/` verlegen.
- **Clean Code / Anti-Patterns** (Tabelle aus EnderNation, ohne Framework-Spalten): God Class (Richtwert Klasse < ~400,
  Methode < ~40 Zeilen; heute knapp: `utils/CustomItem`, `menu/QuickMenu`, `flags/FlagRegistry`, `vehicles/Car`),
  Singleton/Service Locator (bleibt verboten, ADR-003), verschluckte Exceptions (heute 6× `catch (Exception` –
  gezielt fangen, loggen oder begründen), Magic Strings, Flag-Parameter, geteilter veränderlicher Zustand,
  Seiteneffekte an falscher Stelle, toter Code.
- **Felder `private`;** package-private nur mit Grund und kurzem Kommentar.
- **Kurzes Javadoc** (Englisch, einfache Sprache) für jede `public` Klasse und Methode, beim Anfassen.
- **Unnötiges löschen** (toter Code, ungenutzte Ressourcen, Message-Schlüssel, Config-Felder), vorher Nutzung prüfen –
  auch in `other/minecraft-cyberente-extended` und im Resource Pack.
- **Sprache:** Antworten an den User, Doku und Spielertexte Deutsch; Code, Kommentare, Logs Englisch.
- **Configs:** Logs nennen Datei und Schlüssel, nie Werte. Neue Schalter mit sicherem Default und in
  `configuration.md` dokumentiert.
- **Adventure statt Legacy** (`§`, `setDisplayName`, `setLore`); Items über `setItemModel(...)`.
- **Doku für Agenten ohne Emojis;** Doku für Menschen (README, `features.md` …) bleibt wie sie ist.
- Aus `next-steps.md` übernommen (bestehende Repo-Regeln): Build/Tests, IntelliJ-Regionen, Brigadier-Befehle und
  `TreeCommand`, `args[x]` benennen, Befehlsnamen, Texte in `messages.json`, `JsonFiles`, Unicode-Escapes,
  Hilfe in `help.json` + `help.md`, Doku mitpflegen.

## Nicht übernehmen

- EnderNation-Framework: Commons, `BaseCommand`, `Messages`-Enum + Bundles, Kanäle `endernation:*`/Protobuf,
  `repo.endernation.net`, `gradle-secrets.properties`, Loader als `BukkitPluginLoader`.
- Branch-Modell `ai-refactor` / Sammel-PRs, `CONTRIBUTING.md`-Kopie, README-Vorlage der EnderNation-Module.
- `[AI]`-Kürzel (entschieden: nein).
- Spielertexte DE **und** EN (CyberEnte ist nur Deutsch).
- Doku-Dateinamen in `UPPER-KEBAB` (CyberEnte nutzt Kleinschreibung).
- Dateiendung `.yaml`: schon erfüllt, keine eigene Regel nötig.

## Bestehendes ändern oder löschen

- `next-steps.md`, „Arbeitsweise im Repo“:
  - „**Commits:** GPG-signiert … nicht unsigniert committen“ → **löschen**, ersetzt durch `--no-gpg-sign`.
  - „**PRs:** Die `gh`-CLI ist nicht installiert …“ → **löschen**, `gh` ist installiert.
  - „**Branches:** aktuelle Arbeit auf `next-steps-1`“ → **löschen** (Branch gemergt), ersetzt durch Feature-Branch-Regel.
  - Rest nach `docs/agents/conventions.md` verschieben.
- `next-steps.md`, Tabelle „Stand“: Verweis auf `next-steps-1` aktualisieren (PR #11 ist gemergt).
