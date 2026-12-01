# 📦 Funktionen

| Funktion | Beschreibung | Befehl / Auslöser | Konfiguration |
|---|---|---|---|
| ❓ Hilfe | Liste aller Befehle, die der Spieler benutzen darf, und kurze Anleitungen zu Flaggen, Schildern, Auto, Sitzen, Huhn, DropChest, Welten, Tod und Chat; dieselben Texte in [help.md](help.md). Bedrock-Spieler bekommen die Hilfe als Formular (Dialog) | `/cyberente help [thema]` bzw. `/ce` | – |
| 🧭 Schnellmenü | Dialog mit Knöpfen für die wichtigsten Befehle, für Java und Bedrock gleich (Geyser zeigt ihn als Formular); Untermenüs für Autofarbe, Homes, Schild (alle Zeilen auf einmal, Farbverlauf), Flaggen (Design, Größe, Anzahl), Statistiken, Spielmodus und Welten. Jeder sieht nur, was er benutzen darf. Zusätzlich in den Quick Actions über ein Datapack, das das Plugin in die Hauptwelt schreibt, und per Rechtsklick oder Linksklick in die Luft mit dem Menü-Item (leuchtende Uhr aus `/menu item`) | `/menu` bzw. `/m`, `/menu item`, Quick Actions | Datapack `cyberente-menu` |
| 😵 Todesnachrichten | Beim Tod erscheint unter der normalen Meldung ein frecher Spruch passend zur Ursache (Sturz, Lava, Mob, Spieler, Weltraum …); eigene Sprüche in `death-messages.json`, pro Spieler abschaltbar | Tod, `/deathmessages` | `deathMessagesEnabled`, `death-messages.json` |
| 🏠 Homes | Eigene Homes setzen, auflisten, löschen und dorthin teleportieren; gespeichert in der Datenbank | `/home` | – |
| 💀 Death-Skull | Beim Tod erscheint ein Spielerkopf, der Items und XP aufbewahrt; Rechtsklick öffnet ihn, geschützt vor Abbau und Explosionen | Tod eines Spielers | – |
| 🐔 Chicken anbauen | Rohes oder gebratenes Hähnchen auf Ackerboden pflanzen und ein Huhn beschwören: ein Küken steigt aus dem Boden, dreht sich immer schneller in einer Partikel-Spirale und wird nach 10 Sekunden mit einem Effekt zum Huhn (pro Ackerboden nur eine Beschwörung gleichzeitig, sonst kein Hähnchen verbraucht); optional mit Zufalls-Belohnung (Hase, Blitz, Partikel oder kleine Loot-Struktur daneben) | Hähnchen auf Ackerboden setzen | `chickenRewardEnabled` |
| 💤 AFK | Nach 5 Minuten ohne Bewegung automatisch AFK, manuell umschaltbar | `/afk` | – |
| 🌗 Tag/Nacht-Anzeige | BossBar mit Ingame-Uhrzeit und Countdown bis zur Nacht bzw. zum Tag (`☀ 14:30 Uhr · Nacht in 4:12`), Leiste läuft bis zum Wechsel leer | automatisch | – |
| 💬 Chat-Formatierung | MiniMessage-Styles (Farben, Gradient, Rainbow …) für alle, voller Tag-Satz (click, hover, insertion …) nur mit Permission; `@Name`-Pings mit Sound, klickbare Links | Chat | `cyberente.chat.advanced` |
| 🌍 Eigene Welten | Generatoren `MOON`, `MARS`, `LUCKY_BLOCK`, `TEST`; Welt-Gruppen mit getrennten Inventaren; Mond/Mars mit eigener Gravitation (Effekte) und Creative-Modus | `/worlds` | `worlds`, `worldGroups` |
| 🚗 Fahrzeuge | Fahrbares Auto aus Block-Displays (kein Resource Pack nötig) in 12 Farben: **W** Gas, **S** Bremse/Rückwärts, **A/D** lenken (Bedrock: das Auto lenkt in Blickrichtung), **Leertaste** hupen, **Shift** aussteigen. Fährt 1-Block-Stufen hoch, Tacho in der Actionbar, bremst an Wänden ab. Das Auto verschwindet beim Aussteigen. Bedrock-Spieler sehen das Auto als 3D-Modell aus dem [Resource Pack](https://github.com/keksgauner/minecraft-cyberente-resource-pack) (ab v3.0.0, Fahrer durch die Scheiben sichtbar) | `/vehicle [farbe]` bzw. `/av`, `/auto` | – |
| 🚩 Flaggen | Länderflaggen (alle 27 EU-Staaten, Schweiz, Regenbogen, eigene in `flags.json`) wehen an einem selbst gebauten Fahnenmast, oben auf einer Säule oder seitlich an einer Wand (je mind. 3 Blöcke hoch) im Wind – stärker bei Regen und Gewitter. Flaggen-Item per Rechtsklick setzen (am Mast und auf der Säule hängt die Flagge rechts, mit Shift links; an der Wand ragt sie heraus), mit der Hand abschlagen, Rechtsklick zeigt Infos. Größe auch als Länge × Höhe (`4x2`). Bedrock-Spieler sehen ein wehendes Modell aus dem Resource Pack | `/flag`, Rechtsklick mit Flaggen-Item | `flags.json`, `flagMaxPerChunk`, `flagMaxDisplays`, `flagUpdatePeriod` |
| 🪧 Farbige Schilder | Beim Beschriften `&`-Codes (`&c`, `&l`, `&#ff8800` …) und MiniMessage-Style-Tags (`<red>`, `<gradient:…>`), auch gemischt; Farben bleiben beim erneuten Bearbeiten erhalten. `/sign` für ganze Zeilen, Verläufe über alle Zeilen, Formatierung entfernen und Schilder kopieren | Schild beschriften, `/sign` | `cyberente.sign.color` |
| 🪑 Auf Treppen sitzen | Auf eine Treppe mit einem Schild daneben setzen | Rechtsklick auf Treppe | – |
| 🍞 Rezepte | Eigene Brot- und Trank-Rezepte | Werkbank / Braustand | – |
| 👋 Join-/Leave-Messages | Nachricht beim Betreten und Verlassen des Servers | automatisch | – |
| 🚫 Cheat-Sperre | Blockiert Spielmodus-Wechsel (außer Survival), Gamerule-Änderungen und Teleports per Befehl für alle; Standard aus, kollidiert mit Mond/Mars-Kreativmodus und `/gm` | automatisch, wenn eingeschaltet | `cheatBlockEnabled` |
| 📦 DropChest | Items in Kisten werfen | Item auf Kiste werfen | – |
| 🌱 Replanter | Automatisches Nachpflanzen | Ernten | – |
| 📊 Spieler-Statistik | Spielzeit, zuletzt gesehen und Tode werden in der Datenbank erfasst und angezeigt; Bestenlisten und Werte anderer für OPs; Inventare ansehen für OPs | `/seen`, `/playtime`, `/death`, `/info`, `/invsee` | – |
| 🖼️ Bilder im Chat | Zeigt ein Bild aus dem Internet im Chat | `/ci` | – |
| 🎮 Spielmodus | Spielmodus für sich oder andere ändern (nur OPs) | `/gm <modus> [spieler]` | – |
| 🗑️ Mülleimer | Öffnet einen Mülleimer | `/trash` | – |

Befehle und Berechtigungen: [commands.md](commands.md) · Konfiguration: [configuration.md](configuration.md)
