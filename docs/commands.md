# 💬 Befehle & Berechtigungen

Hauptbefehle sind englisch, Kurzformen und Aliase dürfen deutsch sein (z. B. `/vehicle` → `/auto`).

Auf dem Server gibt es **kein Permission-Plugin** – `default: op` bedeutet daher: alle OPs, `default: true`: alle Spieler.

## Befehle

| Befehl | Alias | Beschreibung | Permission | Standard |
|---|---|---|---|---|
| `/cyberente help [thema]` | `/ce` | Zeigt nur, worauf du Zugriff hast: die Befehle, die du benutzen darfst (anklickbar, Hover = Benutzung; Bedrock-Spieler bekommen die Hilfe als Formular), und Anleitungen zu Themen (`flags`, `signs`, `car` nur mit `cyberente.flag`, `cyberente.sign.color` bzw. `cyberente.vehicle`): `flags`, `signs`, `car`, `sit`, `chicken`, `dropchest`, `worlds`, `death`, `chat`, für OPs `update` (deutsche Namen wie `flaggen` gehen auch) – siehe [help.md](help.md) | `cyberente.help` | alle |
| `/cyberente update [check\|install <ziel\|all>]` | `/ce` | Nur mit `enabled: true` in `updater.json` (Standard aus, sonst nur ein Hinweis). Updates für CyberEnte und CyberEnte-Extended (GitHub), weitere Plugins aus `updater.json` (Modrinth/GitHub/direkter Link, GeyserMC-API für Geyser/Floodgate, private Quellen mit Geheimnissen aus `updater.secrets`) und das Resource Pack: ohne Argument bzw. `check` prüft jetzt und zeigt eine Übersicht (Ziel, installiert, verfügbar, Quelle, installierbar oder nur Hinweis; beim Pack zusätzlich den SHA-1-Abgleich des Java-Packs). `install <ziel>` (Auswahl: Plugin-Namen in Kleinbuchstaben, `resourcepack`) bzw. `install all` installiert kompatible Updates mit Prüfsumme – von selbst installiert der Updater Einträge mit `autoUpdate: true` (Standard an); Vorabversionen nur mit Arten in `preReleases` (Standard `[]` = keine); ohne veröffentlichte Prüfsumme nur mit `requireChecksum: false`; eine neue Hauptversion wird installiert, außer mit `majorUpdates: false` (dann nur gemeldet); geprüft wird beim Start (`checkOnStart`) und alle `checkIntervalMinutes` (Standard 480 = 8 h, `0` = keine regelmäßige Prüfung). Die Übersicht zeigt beides und den automatischen Neustart an. Plugins und Bedrock-Pack werden erst nach dem Neustart aktiv, das Java-Pack beim nächsten Join. Siehe [configuration.md](configuration.md#updaterjson) | `cyberente.update` | OP |
| `/cyberente update enable\|disable` | `/ce` | Den ganzen Updater an- oder ausschalten (Hauptschalter `enabled`). Wird in `updater.json` gespeichert und gilt **sofort** (Prüfungen und Timer starten bzw. enden, der Neustart-Hinweis bleibt erhalten); das gilt für alle Schalter-Befehle | `cyberente.update` + `cyberente.update.manage` | OP |
| `/cyberente update notify <eintrag\|all> on\|off` | `/ce` | Eintrag (Plugin-Name in Kleinbuchstaben oder `resourcepack`; `all` = alle Einträge und das Resource Pack) prüfen und melden oder gar nicht beachten (`notify`). Gespeichert, gilt sofort | `cyberente.update` + `cyberente.update.manage` | OP |
| `/cyberente update autoupdate <eintrag\|all> on\|off` | `/ce` | Eintrag (bzw. alle Einträge und das Resource Pack) automatisch installieren oder nur per Befehl (`autoUpdate`; beim Pack Java und Bedrock zusammen). Gespeichert, gilt sofort | `cyberente.update` + `cyberente.update.manage` | OP |
| `/cyberente update prereleases <eintrag\|all> <art,…\|none>` | `/ce` | Welche Vorabversionen zusätzlich angeboten und installiert werden (`preReleases`): `alpha`, `beta`, `rc`, `snapshot`, `any`, mehrere mit Komma (`beta,rc`); `none` = nur stabile Releases (Standard). GitHub nach Tag-Suffix, Modrinth `alpha`/`beta`. Gespeichert, gilt sofort | `cyberente.update` + `cyberente.update.manage` | OP |
| `/cyberente update majorupdates <eintrag\|all> on\|off` | `/ce` | Neue Hauptversion installieren oder nur melden (`majorUpdates`, Standard an). Gespeichert, gilt sofort | `cyberente.update` + `cyberente.update.manage` | OP |
| `/cyberente update autorestart empty\|countdown on\|off` | `/ce` | Automatischer Neustart nach automatischen Installationen, zwei getrennte Schalter: `empty` = Neustart, wenn niemand online ist (`autoRestart.emptyServer`); `countdown` = Neustart nach angekündigtem Countdown, wenn Spieler online sind (`autoRestart.countdown`, Länge `countdownSeconds` nur in der Datei). Beide an: leer → sofort, sonst Countdown. Gespeichert, gilt sofort | `cyberente.update` + `cyberente.update.manage` | OP |
| `/cyberente restart [sekunden\|cancel]` | `/ce` | Neustart mit Countdown (Standard 30 s, 1–3600) und Ansagen im Chat; `cancel` bricht ab. Ob neu gestartet oder nur gestoppt wird, steuert `restart.mode` in [storage.json](configuration.md#storagejson) (Standard `stop`: das Panel startet den Server neu). Am Ende des Countdowns wartet der Neustart, solange eine Installation oder Welt-Aktion (`/worlds generate|remove|delete`) läuft. `cancel` bricht auch einen automatischen Neustart ab (auch das Warten auf einen leeren Server) | `cyberente.restart` | OP |
| `/menu` | `/m` | Öffnet das Schnellmenü: ein Dialog (auf Bedrock ein Formular) mit Knöpfen für Auto, Homes, AFK, Mülleimer, Todesnachrichten, Statistiken, Schild, Flaggen und Hilfe, für OPs zusätzlich Spielmodus und Welten – jeder Knopf nur mit der Permission seines Befehls. Auch über die Quick Actions (Java: Taste, Bedrock: `/geyser quickactions`), siehe [configuration.md](configuration.md#datapack-cyberente-menu). `/menu item` gibt das Menü-Item (leuchtende Uhr, Rechtsklick oder Linksklick in die Luft öffnet das Menü – auf Bedrock kommt nur der Linksklick in die Luft an; eins pro Spieler) | `cyberente.menu` | alle |
| `/home <name\|set\|delete\|list>` | – | Homes verwalten und dorthin teleportieren | `cyberente.home` | alle |
| `/seen [spieler]` | `/zuletzt` | Wann ein Spieler zuletzt online war (online: seit wann, AFK) | `cyberente.seen` | alle (eigene Werte) |
| `/playtime [spieler\|top]` | `/spielzeit` | Spielzeit und erster Besuch; `top` = Bestenliste | `cyberente.playtime` | alle (eigene Werte) |
| `/death [spieler\|top]` | `/tode`, `/deaths` | Wie oft ein Spieler gestorben ist; `top` = Bestenliste | `cyberente.death` | alle (eigene Werte) |
| `/info [spieler]` | – | Ohne Name: Server (Version, Plattform, Spieler, TPS, Uhrzeit); mit Name: Spieler (erster Besuch, zuletzt online, Spielzeit, Tode, Homes, online: Welt, Ping, Java/Bedrock, AFK) | `cyberente.info` | alle (eigene Werte) |
| `/invsee <spieler> [ender]` | – | Inventar bzw. Endertruhe eines Online-Spielers ansehen; Paper live, Folia als Schnappschuss | `cyberente.invsee` | OP |
| `/deathmessages [on\|off]` | `/todesnachrichten` | Lustige Todesnachrichten für die eigenen Tode an- oder abschalten (ohne Argument umschalten) | `cyberente.deathmessages` | alle |
| `/afk` | – | AFK-Modus umschalten | `cyberente.afk` | alle |
| `/ping [spieler]` | – | Zeigt den eigenen Ping oder den eines Spielers; bei Bedrock-Spielern samt der Strecke vom Bedrock-Gerät zu Geyser (Geyser-API, nur wenn Geyser auf diesem Server läuft) | `cyberente.ping` | alle |
| `/trash` | – | Öffnet einen Mülleimer | `cyberente.trash` | alle |
| `/vehicle [farbe]` | `/av`, `/auto` | Spawnt ein Auto und setzt dich hinein (Farben: rot, blau, hellblau, gruen, gelb, orange, lila, pink, schwarz, weiss, grau, tuerkis) | `cyberente.vehicle` | alle |
| `/flag item <design> [größe] [anzahl]` | `/flagge`, `/flags` | Gibt dir Flaggen-Items. Größe: `klein`, `mittel` (Standard), `gross`, die Länge in Blöcken (1–8, z. B. `4` oder `2,5`, die Höhe folgt dem Seitenverhältnis) oder Länge × Höhe in Blöcken (z. B. `4x2`, Höhe 0,5–6, das Bild wird gestreckt). Weitere Unterbefehle: `remove` (angeschaute Flagge entfernen, Item droppt), `list` (Flaggen in der Welt), `designs` (verfügbare Flaggen) | `cyberente.flag` | alle |
| `/flag give <spieler> <design> [größe] [anzahl]` | `/flagge`, `/flags` | Gibt einem anderen Spieler Flaggen-Items | `cyberente.flag.give` | OP |
| `/sign <1-4> <text>` | `/schild` | Setzt eine Zeile des angeschauten Schilds (`&`-Codes, Style-Tags, ohne Breitenlimit). Weitere: `gradient <farbe1> <farbe2>` (Verlauf über alle Zeilen, Farbname oder `#rrggbb`), `clear` (Formatierung entfernen, Text bleibt), `copy` / `paste` (Text samt Formatierung auf ein anderes Schild übertragen). Bei `/sign <1-4> ` schlägt die Tab-Vervollständigung (Java) den aktuellen Text der Zeile samt Codes vor. Max. 5 Blöcke entfernt, nicht bei gewachsten Schildern | `cyberente.sign.color` | alle |
| `/gm <modus> [spieler]` | – | Spielmodus ändern: `survival`, `creative`, `adventure`, `spectator` (auch `0`–`3`, `s`, `c`, `a`, `sp`); ohne Spieler der eigene | `cyberente.gamemode` | OP |
| `/chatimage <url> [breite höhe]` | `/ci` | Zeigt ein Bild aus dem Internet im Chat (nur http(s), max. 60×40); 30 s Cooldown | `cyberente.chatimage` | OP |
| `/clearchat` | `/cc` | Leert den Chat für alle Spieler | `cyberente.clearchat` | OP |
| `/worlds …` | `/w` | Welten verwalten: `list`, `groups`, `tp <welt>`, `generate <welt> <environment> <generator>`, `remove <welt>`, `delete <welt>` (nur registrierte Welten), `forcedelete <welt>` (beliebige Welt, eigene Permission), `groups <add\|remove> <gruppe>`, `group <gruppe> <add\|remove> <welt>` | `cyberente.worlds` | OP |

## Weitere Berechtigungen

| Permission | Beschreibung | Standard |
|---|---|---|
| `cyberente.sign.color` | Farbig auf Schildern schreiben (`&`-Codes, MiniMessage-Style-Tags) | alle |
| `cyberente.stats.others` | `/seen`, `/playtime`, `/death`, `/info` für andere Spieler und die Bestenlisten (`top`) | OP |
| `cyberente.info.location` | `/info <spieler>` zeigt die Position | OP |
| `cyberente.invsee.modify` | `/invsee` darf fremde Inventare bearbeiten (nur Paper) | OP |
| `cyberente.chat.advanced` | Voller MiniMessage-Tag-Satz im Chat (click, hover, insertion …) | OP |
| `cyberente.chatimage.bypasscooldown` | Umgeht den 30-s-Cooldown von `/ci` | OP |
| `cyberente.update` | Neben `/cyberente update`: mit `notify: true` (Standard) Hinweis beim Join, wenn ein Update verfügbar ist, und nach einer Installation bis zum Neustart ein Neustart-Hinweis mit Klick auf `/cyberente restart`; mit `notify: false` nur in der Konsole | OP |
| `cyberente.update.manage` | `/cyberente update enable\|disable\|notify\|autoupdate\|prereleases\|majorupdates\|autorestart` – Schalter in `updater.json` per Befehl ändern | OP |
| `cyberente.worlds.forcedelete` | `/worlds forcedelete` – auch nicht registrierte Welten löschen; Hauptwelt samt Nether/End bleibt geschützt | OP |
