# CyberEnte – Dokumentation

> **Weitermachen:** [next-steps.md](next-steps.md) – die nächsten Punkte, Pläne dazu und Stolperfallen.

## Für Server-Betreiber

| Dokument | Inhalt |
|---|---|
| [features.md](features.md) | Übersicht aller Funktionen |
| [configuration.md](configuration.md) | Konfigurationsdateien und eigene Welten |
| [commands.md](commands.md) | Befehle und Berechtigungen |
| [help.md](help.md) | Hilfe für Spieler (wie `/cyberente help`) |

## Für Entwickler-Agenten

| Dokument | Inhalt |
|---|---|
| [next-steps.md](next-steps.md) | **Nächste Punkte**, Stand, Pläne, Stolperfallen – Einstieg zum Weitermachen |
| [agents/rules.md](agents/rules.md) | Harte Regeln: Freigaben, Secrets, Git |
| [agents/conventions.md](agents/conventions.md) | Patterns statt Anti-Patterns, Aufräumen, kleine Configs, Code, Build |
| [architecture.md](architecture.md) | Architektur: Scheduler, Plattform-Erkennung, Dependency Injection, Datenbank, Lifecycle |
| [folia.md](folia.md) | Regeln für Paper **und** Folia, Scheduler-Zuordnung aller Plugin-Tasks |
| [findings.md](findings.md) | Bekannte Probleme und bewusst akzeptierte Risiken |
| [decisions.md](decisions.md) | Getroffene Architektur-Entscheidungen (ADR-Stil) |

## Konzepte

| Dokument | Inhalt | Status |
|---|---|---|
| [concepts/flags.md](concepts/flags.md) | Wehende Länderflaggen am Fahnenmast | umgesetzt (Phase 3 offen) |
| [concepts/colored-signs.md](concepts/colored-signs.md) | Farbig auf Schildern schreiben, `/sign` | umgesetzt |
| [concepts/player-commands.md](concepts/player-commands.md) | `/seen`, `/playtime`, `/death`, `/info`, `/invsee` | umgesetzt |
| [concepts/death-messages.md](concepts/death-messages.md) | Zufällige Todesnachrichten | umgesetzt |
| [concepts/quick-menu.md](concepts/quick-menu.md) | Schnellmenü `/menu` (Dialog) für Java und Bedrock, Quick Actions | umgesetzt |
| [concepts/random-recipes.md](concepts/random-recipes.md) | Welt mit vertauschten Rezepten | umgesetzt (Phase 1 + 3) |
| [concepts/space.md](concepts/space.md) | Eigenes Plugin für Planeten, Raumschiffe und Missionen | in Arbeit |
| [concepts/info-world.md](concepts/info-world.md) | Hub-Welt mit Wegpunkten und Infotafeln | zurückgestellt |

Pfadangaben sind, wenn nicht anders angegeben, relativ zu
`src/main/java/de/datenente/cyberente/`.
