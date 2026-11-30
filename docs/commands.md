# 💬 Befehle & Berechtigungen

Auf dem Server gibt es **kein Permission-Plugin** – `default: op` bedeutet daher: alle OPs, `default: true`: alle Spieler.

## Befehle

| Befehl | Alias | Beschreibung | Permission | Standard |
|---|---|---|---|---|
| `/home <name\|set\|delete\|list>` | – | Homes verwalten und dorthin teleportieren | `cyberente.home` | alle |
| `/afk` | – | AFK-Modus umschalten | `cyberente.afk` | alle |
| `/ping [spieler]` | – | Zeigt den eigenen Ping oder den eines Spielers | `cyberente.ping` | alle |
| `/trash` | – | Öffnet einen Mülleimer | `cyberente.trash` | alle |
| `/vehicle [farbe]` | `/av` | Spawnt ein Auto und setzt dich hinein (Farben: rot, blau, hellblau, gruen, gelb, orange, lila, pink, schwarz, weiss, grau, tuerkis) | `cyberente.vehicle` | alle |
| `/flag item <design> [größe] [anzahl]` | `/flagge` | Gibt dir Flaggen-Items. Größe: `klein`, `mittel` (Standard), `gross` oder die Länge in Blöcken (1–8, z. B. `4` oder `2,5`), die Höhe folgt dem Seitenverhältnis. Weitere Unterbefehle: `remove` (angeschaute Flagge entfernen, Item droppt), `list` (Flaggen in der Welt), `designs` (verfügbare Flaggen) | `cyberente.flag` | alle |
| `/flag give <spieler> <design> [größe] [anzahl]` | `/flagge` | Gibt einem anderen Spieler Flaggen-Items | `cyberente.flag.give` | OP |
| `/sign <1-4> <text>` | `/schild` | Setzt eine Zeile des angeschauten Schilds (`&`-Codes, Style-Tags, ohne Breitenlimit). Weitere: `gradient <farbe1> <farbe2>` (Verlauf über alle Zeilen, Farbname oder `#rrggbb`), `clear` (Formatierung entfernen, Text bleibt), `copy` / `paste` (Text samt Formatierung auf ein anderes Schild übertragen). Max. 5 Blöcke entfernt, nicht bei gewachsten Schildern | `cyberente.sign.color` | alle |
| `/chatimage <url> [breite höhe]` | `/ci` | Zeigt ein Bild aus dem Internet im Chat (nur http(s), max. 60×40); 30 s Cooldown | `cyberente.chatimage` | OP |
| `/clearchat` | `/cc` | Leert den Chat für alle Spieler | `cyberente.clearchat` | OP |
| `/worlds …` | `/w` | Welten verwalten: `list`, `groups`, `tp <welt>`, `generate <welt> <environment> <generator>`, `remove <welt>`, `delete <welt>` (nur registrierte Welten), `forcedelete <welt>` (beliebige Welt, eigene Permission), `groups <add\|remove> <gruppe>`, `group <gruppe> <add\|remove> <welt>` | `cyberente.worlds` | OP |

## Weitere Berechtigungen

| Permission | Beschreibung | Standard |
|---|---|---|
| `cyberente.sign.color` | Farbig auf Schildern schreiben (`&`-Codes, MiniMessage-Style-Tags) | alle |
| `cyberente.chat.advanced` | Voller MiniMessage-Tag-Satz im Chat (click, hover, insertion …) | OP |
| `cyberente.chatimage.bypasscooldown` | Umgeht den 30-s-Cooldown von `/ci` | OP |
| `cyberente.worlds.forcedelete` | `/worlds forcedelete` – auch nicht registrierte Welten löschen; Hauptwelt samt Nether/End bleibt geschützt | OP |
