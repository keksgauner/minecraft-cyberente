# 🦆 CyberEnte

[![Build](https://img.shields.io/github/actions/workflow/status/keksgauner/minecraft-cyberente/ci.yaml?branch=master&label=Build&style=for-the-badge)](https://github.com/keksgauner/minecraft-cyberente/actions)
[![Release](https://img.shields.io/github/v/release/keksgauner/minecraft-cyberente?label=Release&style=for-the-badge)](https://github.com/keksgauner/minecraft-cyberente/releases)
[![Java](https://img.shields.io/badge/Java-25+-orange?style=for-the-badge&logo=openjdk)](https://jdk.java.net/25/)
[![License](https://img.shields.io/github/license/keksgauner/minecraft-cyberente?style=for-the-badge)](https://github.com/keksgauner/minecraft-cyberente/blob/master/LICENSE)

> 🛠️ Ein maßgeschneidertes **Minecraft Paper-Plugin** für den privaten CyberEnte-Server.

---

## 📦 Funktionen

Komfort- und Spaß-Funktionen für den CyberEnte-Server – von Homes über eigene Welten bis zu Fahrzeugen und Flaggen.
Die Übersicht findest du in der Datei: [📄 Funktionen](docs/features.md)

Den Entwicklungsstand findest du in der Datei: [📄 TODO](TODO.md)

---

## 👥 Autoren

- 🐤 [@CyberEnte](https://www.github.com/cyberente)
- 🍪 [@KeksGauner](https://www.github.com/keksgauner)

---

## ✅ Voraussetzungen

Das brauchst du, damit das Plugin läuft:

- ☕ **Java 25** oder neuer
- 📄 **Ein Paper-Server** für Minecraft 26.2
- 🔌 **[CyberEnte-Extended](https://github.com/keksgauner/minecraft-cyberente-extended)** – ein zweites Plugin, ohne das CyberEnte nicht startet
- 🏷️ **[NBTAPI](https://www.spigotmc.org/resources/nbt-api.7939/)** – ebenfalls installieren, sonst gehen die Totenköpfe und das Wechseln der Inventare zwischen Welten nicht
- 🗄️ **Eine MariaDB- oder MySQL-Datenbank** – dort werden zum Beispiel Homes und Spielzeiten gespeichert

Folia und Canvas gehen auch, aber nicht alles: Welten erstellen oder löschen geht dort zum Teil nicht, und neben AFK-Spielern steht kein AFK-Zeichen. Genaueres steht in [docs/folia.md](docs/folia.md).

---

## 📥 Installation

1. Lade die neueste Version von der [**Releases-Seite**](https://github.com/keksgauner/minecraft-cyberente/releases) herunter.
2. Kopiere die `CyberEnte-paper.jar` in den `plugins`-Ordner deines Servers.
3. Installiere das [Extended-Plugin](https://github.com/keksgauner/minecraft-cyberente-extended) und NBTAPI.
4. Starte den Server, trage die Datenbank-Zugangsdaten in `plugins/CyberEnte/mysql.json` ein und starte neu.

---

## ⚙️ Konfiguration

Die Einstellungen liegen als JSON in `plugins/CyberEnte/` und werden beim ersten Start angelegt.
Details findest du in der Datei: [📄 Konfiguration](docs/configuration.md)

---

## 💬 Befehle & Berechtigungen

Alle Befehle, Aliase und Permissions findest du in der Datei: [📄 Befehle & Berechtigungen](docs/commands.md)

Im Spiel zeigt `/cyberente help` (kurz `/ce`) die Befehle und Anleitungen; dieselben Anleitungen stehen in [📄 Hilfe für Spieler](docs/help.md).

---

## 🧪 Kompilieren aus dem Quellcode

**Voraussetzungen:**

- ✅ JDK 25 oder höher
- 🌐 Internetverbindung

**Schritte:**

```bash
git clone --recurse-submodules https://github.com/keksgauner/minecraft-cyberente.git
cd minecraft-cyberente
./gradlew build
```

📦 Die Submodule `other/minecraft-cyberente-extended`, `other/minecraft-cyberente-resource-pack` und
`other/minecraft-cyberente-space` werden mit
`--recurse-submodules` geladen. Wurde ohne geklont oder ist ein Ordner leer: `git submodule update --init`.

⚠️ `./gradlew build` führt vorher `spotlessApply` aus und **formatiert die Quelldateien um** (Java, Gradle, Markdown, YAML, JSON).

🗃️ Das fertige Plugin befindet sich anschließend in `build/libs` und trägt den Namen:
`CyberEnte-paper.jar` (die zusätzliche `CyberEnte-<version>-original.jar` wird nicht benötigt).

---

## 🧹 Code-Check & Formatierung

- 🔍 Code prüfen:
  `./gradlew spotlessCheck`

- 🎨 Code formatieren:
  `./gradlew spotlessApply`

- 🧪 Tests (JUnit 6 + Mockito, ohne laufenden Server; `Material`/Registry sind im Test nicht nutzbar, Bukkit-Typen werden gemockt):
  `./gradlew test` – Berichte unter `build/reports/tests/test`

- 🎮 Testserver mit dem gebauten Plugin (Minecraft 26.2, `localhost:25565`):
  `./gradlew runServer` (Paper, Ordner `run/`) bzw. `./gradlew runFolia` (Folia, Ordner `run-folia/`).
  Lädt automatisch CyberEnte-Extended und NBTAPI herunter und **akzeptiert dabei die
  [Minecraft-EULA](https://aka.ms/MinecraftEULA)**. Ohne MariaDB laufen die Datenbank-Funktionen nicht
  (Warnungen im Log). Mit `stop` in der Konsole beenden; die Ordner sind in `.gitignore`.

---

## 📚 Entwickler-Agenten-Dokumentation

Architektur, Folia-Regeln, Entscheidungen und Findings liegen in [`docs/`](docs/README.md):

- [next-steps.md](docs/next-steps.md) – **nächste Punkte** und Stand, Einstieg zum Weitermachen

- [architecture.md](docs/architecture.md) – Scheduler, Plattform-Erkennung, Dependency Injection, Datenbank, Lifecycle
- [folia.md](docs/folia.md) – Regeln für Paper **und** Folia/Canvas
- [decisions.md](docs/decisions.md) – Architektur-Entscheidungen (ADR)
- [findings.md](docs/findings.md) – bekannte Probleme und Risiken
