# 🦆 CyberEnte

[![Build](https://img.shields.io/github/actions/workflow/status/keksgauner/minecraft-cyberente/ci.yaml?branch=master&label=Build&style=for-the-badge)](https://github.com/keksgauner/minecraft-cyberente/actions)
[![Release](https://img.shields.io/github/v/release/keksgauner/minecraft-cyberente?label=Release&style=for-the-badge)](https://github.com/keksgauner/minecraft-cyberente/releases)
[![Java](https://img.shields.io/badge/Java-25+-orange?style=for-the-badge&logo=openjdk)](https://jdk.java.net/25/)
[![License](https://img.shields.io/github/license/keksgauner/minecraft-cyberente?style=for-the-badge)](https://github.com/keksgauner/minecraft-cyberente/blob/master/LICENSE)

> 🛠️ Ein maßgeschneidertes **Minecraft Paper-Plugin** für den privaten CyberEnte-Server.

---

## 📦 Funktionen

- 🏠 **Homes** – Eigene Homes setzen, auflisten, löschen und dorthin teleportieren (`/home`, gespeichert in der Datenbank)
- 💀 **Death-Skull** – Beim Tod erscheint ein Spielerkopf, der Items und XP aufbewahrt (Rechtsklick öffnet ihn, geschützt vor Abbau und Explosionen)
- 🐔 **Chicken anbauen** – Rohes oder gebratenes Hähnchen auf Ackerboden pflanzen und ein Huhn wachsen lassen; optional mit Zufalls-Belohnung (Hase, Blitz, Partikel oder kleine Loot-Struktur), schaltbar über `chickenRewardEnabled`
- 💤 **AFK** – Nach 5 Minuten ohne Bewegung automatisch AFK, manuell per `/afk`
- 🌗 **Tag/Nacht-Anzeige** – BossBar zeigt, wie lange es bis zum Tag bzw. zur Nacht dauert
- 💬 **Chat-Formatierung** – MiniMessage-Styles (Farben, Gradient, Rainbow …) für alle, voller Tag-Satz (click, hover, insertion …) nur mit `cyberente.chat.advanced`; `@Name`-Pings mit Sound, klickbare Links
- 🌍 **Eigene Welten** – Generatoren `MOON`, `MARS`, `LUCKY_BLOCK`, `TEST`; Welt-Gruppen mit getrennten Inventaren; Mond/Mars mit eigener Gravitation (Effekte) und Creative-Modus
- 🚗 **Fahrzeuge** – `/vehicle` spawnt ein Auto
- 🪑 **Auf Treppen sitzen** – Rechtsklick auf eine Treppe mit einem Schild daneben
- 🍞 **Rezepte** – Eigene Brot- und Trank-Rezepte
- 🧰 Außerdem: Join-/Leave-Messages, Items in Kisten werfen (DropChest), automatisches Nachpflanzen (Replanter), Spielzeit-, Seen- und Tode-Erfassung in der Datenbank, Bilder im Chat (`/ci`), Mülleimer (`/trash`)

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
- 🔌 **[CyberEnte-Extended](https://github.com/keksgauner/minecraft-cyberente-extended)** – Pflicht (`depend`), liefert die Bibliotheken (u. a. Hibernate) zur Laufzeit
- 🏷️ **[NBTAPI](https://www.spigotmc.org/resources/nbt-api.7939/)** – in der `plugin.yml` nur als `softdepend` eingetragen, wird aber für die Inventar-Serialisierung (Death-Skull, Welt-Inventare) direkt benutzt. **Praktisch Pflicht** – ohne NBTAPI schlagen Death-Skull und Inventarwechsel zwischen Welt-Gruppen fehl.
- 🗄️ **MariaDB** (oder MySQL) – Verbindung über `jdbc:mariadb://`

---

## 📥 Installation

1. Lade die neueste Version von der [**Releases-Seite**](https://github.com/keksgauner/minecraft-cyberente/releases) herunter.
2. Kopiere die `CyberEnte-paper.jar` in den `plugins`-Ordner deines Servers.
3. Installiere das [Extended-Plugin](https://github.com/keksgauner/minecraft-cyberente-extended) und NBTAPI.
4. Starte den Server, trage die Datenbank-Zugangsdaten in `plugins/CyberEnte/mysql.json` ein und starte neu.

---

## ⚙️ Konfiguration

Alle Dateien liegen in `plugins/CyberEnte/` und werden beim ersten Start mit Standardwerten angelegt (JSON, GSON).

**`mysql.json`** – Datenbank-Verbindung:

```json
{
  "host": "localhost",
  "port": 3306,
  "username": "root",
  "password": "secret",
  "database": "cyberente",
  "showSql": false
}
```

**`storage.json`** – Welten, Welt-Gruppen und Feature-Schalter:

```json
{
  "worlds": {
    "moon": { "generator": "MOON", "environment": "NORMAL" }
  },
  "worldGroups": {
    "space": ["moon", "mars"]
  },
  "chickenRewardEnabled": true
}
```

- `worlds` – per `/worlds generate` angelegte Welten, werden beim Start geladen (nicht auf Folia).
- `worldGroups` – Welten einer Gruppe teilen sich ein Inventar; Welten ohne Gruppe gehören zu `default`.
- `chickenRewardEnabled` – Zufalls-Belohnung nach dem Wachsen eines gepflanzten Huhns (Standard `true`). Fehlt der Schlüssel in einer älteren Datei, wird er beim Start ergänzt.

Zusätzlich legt das Plugin Daten-Dateien an (Death-Skulls unter `deathskulls/`, Inventare der Welt-Gruppen unter `inventory/`). Diese müssen nicht bearbeitet werden.

---

Wenn eine eigene (Custom) Welt verwendet wird, muss die `bukkit.yml` entsprechend angepasst werden.
Füge am Ende der Datei folgenden Abschnitt hinzu:

```yaml
worlds:
  <name>:
    generator: CyberEnte:MOON
```

Ersetze `<name>` durch den Namen der Welt und `MOON` durch den gewünschten Generator (`MOON`, `MARS`, `LUCKY_BLOCK`, `TEST`). Unbekannte IDs werden mit einer Warnung ignoriert (Standard-Generator).

---

## 💬 Befehle & Berechtigungen

Auf dem Server gibt es **kein Permission-Plugin** – `default: op` bedeutet daher: alle OPs, `default: true`: alle Spieler.

| Befehl | Alias | Beschreibung | Permission | Standard |
|---|---|---|---|---|
| `/home <name\|set\|delete\|list>` | – | Homes verwalten und dorthin teleportieren | `cyberente.home` | alle |
| `/afk` | – | AFK-Modus umschalten | `cyberente.afk` | alle |
| `/ping [spieler]` | – | Zeigt den eigenen Ping oder den eines Spielers | `cyberente.ping` | alle |
| `/trash` | – | Öffnet einen Mülleimer | `cyberente.trash` | alle |
| `/vehicle` | `/av` | Spawnt ein Auto | `cyberente.vehicle` | alle |
| `/chatimage <url> [breite höhe]` | `/ci` | Zeigt ein Bild aus dem Internet im Chat (nur http(s), max. 60×40); 30 s Cooldown | `cyberente.chatimage` | OP |
| `/clearchat` | `/cc` | Leert den Chat für alle Spieler | `cyberente.clearchat` | OP |
| `/worlds …` | `/w` | Welten verwalten: `list`, `groups`, `tp <welt>`, `generate <welt> <environment> <generator>`, `remove <welt>`, `delete <welt>`, `groups <add\|remove> <gruppe>`, `group <gruppe> <add\|remove> <welt>` | `cyberente.worlds` | OP |

| Permission | Beschreibung | Standard |
|---|---|---|
| `cyberente.chat.advanced` | Voller MiniMessage-Tag-Satz im Chat (click, hover, insertion …) | OP |
| `cyberente.chatimage.bypasscooldown` | Umgeht den 30-s-Cooldown von `/ci` | OP |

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

🚀 Testserver starten (Paper `26.2`, lädt das Plugin automatisch):

```bash
./gradlew runServer
```

CyberEnte-Extended und NBTAPI müssen dafür im `plugins`-Ordner des Testservers (`run/plugins`) liegen.

---

## 🧹 Code-Check & Formatierung

- 🔍 Code prüfen:
  `./gradlew spotlessCheck`

- 🎨 Code formatieren:
  `./gradlew spotlessApply`

---

## 📚 Entwickler-Dokumentation

Architektur, Folia-Regeln, Entscheidungen und Findings liegen in [`docs/`](docs/README.md):

- [architecture.md](docs/architecture.md) – Scheduler, Plattform-Erkennung, Dependency Injection, Datenbank, Lifecycle
- [folia.md](docs/folia.md) – Regeln für Paper **und** Folia/Canvas
- [decisions.md](docs/decisions.md) – Architektur-Entscheidungen (ADR)
- [findings.md](docs/findings.md) – Gefundene Fehler und Anti-Patterns mit Status
