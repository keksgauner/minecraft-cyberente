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

- ☕ **Java 25** oder höher
- 📄 **Paper** (primäre Plattform, API-Version `26.2`)
- 🧵 **Folia / Canvas** – unterstützt (`folia-supported: true`), aber mit Einschränkungen (siehe [docs/folia.md](docs/folia.md)):
  - **Folia:** Welten erstellen/entladen/löschen (`/worlds generate|remove|delete`, Laden der Welten aus `storage.json`) ist deaktiviert, ebenso das AFK-Scoreboard-Team (kein AFK-Prefix; AFK-Status und Broadcast funktionieren). `/worlds tp` geht.
  - **Canvas** (Folia-Fork): Welten-Verwaltung funktioniert (Entladen über `unloadWorldAsync`), nur das AFK-Scoreboard-Team bleibt deaktiviert.
  - Auf echten Folia-/Canvas-Servern noch nicht getestet.
- 🔌 **[CyberEnte-Extended](https://github.com/keksgauner/minecraft-cyberente-extended)** – Pflicht (in der `paper-plugin.yml` `required: true`), liefert die Bibliotheken (u. a. Hibernate) zur Laufzeit
- 🏷️ **[NBTAPI](https://www.spigotmc.org/resources/nbt-api.7939/)** – in der `paper-plugin.yml` nur optional eingetragen, wird aber für die Inventar-Serialisierung (Death-Skull, Welt-Inventare) direkt benutzt. **Praktisch Pflicht** – ohne NBTAPI schlagen Death-Skull und Inventarwechsel zwischen Welt-Gruppen fehl.
- 🗄️ **MariaDB** (oder MySQL) – Verbindung über `jdbc:mariadb://`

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
git clone https://github.com/keksgauner/minecraft-cyberente.git
cd minecraft-cyberente
./gradlew build
```

⚠️ `./gradlew build` führt vorher `spotlessApply` aus und **formatiert die Quelldateien um** (Java, Gradle, Markdown, YAML, JSON).

🗃️ Das fertige Plugin befindet sich anschließend in `build/libs` und trägt den Namen:
`CyberEnte-paper.jar` (die zusätzliche `CyberEnte-<version>-original.jar` wird nicht benötigt).

---

## 🧹 Code-Check & Formatierung

- 🔍 Code prüfen:
  `./gradlew spotlessCheck`

- 🎨 Code formatieren:
  `./gradlew spotlessApply`

---

## 📚 Entwickler-Agenten-Dokumentation

Architektur, Folia-Regeln, Entscheidungen und Findings liegen in [`docs/`](docs/README.md):

- [next-steps.md](docs/next-steps.md) – **nächste Punkte** und Stand, Einstieg zum Weitermachen

- [architecture.md](docs/architecture.md) – Scheduler, Plattform-Erkennung, Dependency Injection, Datenbank, Lifecycle
- [folia.md](docs/folia.md) – Regeln für Paper **und** Folia/Canvas
- [decisions.md](docs/decisions.md) – Architektur-Entscheidungen (ADR)
- [findings.md](docs/findings.md) – bekannte Probleme und Risiken
