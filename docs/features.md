# 📦 Funktionen

| Funktion | Beschreibung | Befehl / Auslöser | Konfiguration |
|---|---|---|---|
| 🏠 Homes | Eigene Homes setzen, auflisten, löschen und dorthin teleportieren; gespeichert in der Datenbank | `/home` | – |
| 💀 Death-Skull | Beim Tod erscheint ein Spielerkopf, der Items und XP aufbewahrt; Rechtsklick öffnet ihn, geschützt vor Abbau und Explosionen | Tod eines Spielers | – |
| 🐔 Chicken anbauen | Rohes oder gebratenes Hähnchen auf Ackerboden pflanzen und ein Huhn beschwören: ein Küken steigt aus dem Boden, dreht sich immer schneller in einer Partikel-Spirale und wird nach 10 Sekunden mit einem Effekt zum Huhn; optional mit Zufalls-Belohnung (Hase, Blitz, Partikel oder kleine Loot-Struktur daneben) | Hähnchen auf Ackerboden setzen | `chickenRewardEnabled` |
| 💤 AFK | Nach 5 Minuten ohne Bewegung automatisch AFK, manuell umschaltbar | `/afk` | – |
| 🌗 Tag/Nacht-Anzeige | BossBar zeigt, wie lange es bis zum Tag bzw. zur Nacht dauert | automatisch | – |
| 💬 Chat-Formatierung | MiniMessage-Styles (Farben, Gradient, Rainbow …) für alle, voller Tag-Satz (click, hover, insertion …) nur mit Permission; `@Name`-Pings mit Sound, klickbare Links | Chat | `cyberente.chat.advanced` |
| 🌍 Eigene Welten | Generatoren `MOON`, `MARS`, `LUCKY_BLOCK`, `TEST`; Welt-Gruppen mit getrennten Inventaren; Mond/Mars mit eigener Gravitation (Effekte) und Creative-Modus | `/worlds` | `worlds`, `worldGroups` |
| 🚗 Fahrzeuge | Fahrbares Auto aus Block-Displays (kein Resource Pack nötig) in 12 Farben: **W** Gas, **S** Bremse/Rückwärts, **A/D** lenken, **Leertaste** hupen, **Shift** aussteigen. Fährt 1-Block-Stufen hoch, Tacho in der Actionbar, bremst an Wänden ab. Das Auto verschwindet beim Aussteigen. Bedrock-Spieler sehen statt des Modells vorerst eine mitfahrende Lore | `/vehicle [farbe]` | – |
| 🪑 Auf Treppen sitzen | Auf eine Treppe mit einem Schild daneben setzen | Rechtsklick auf Treppe | – |
| 🍞 Rezepte | Eigene Brot- und Trank-Rezepte | Werkbank / Braustand | – |
| 👋 Join-/Leave-Messages | Nachricht beim Betreten und Verlassen des Servers | automatisch | – |
| 📦 DropChest | Items in Kisten werfen | Item auf Kiste werfen | – |
| 🌱 Replanter | Automatisches Nachpflanzen | Ernten | – |
| 📊 Spieler-Statistik | Spielzeit, zuletzt gesehen und Tode werden in der Datenbank erfasst | automatisch | – |
| 🖼️ Bilder im Chat | Zeigt ein Bild aus dem Internet im Chat | `/ci` | – |
| 🗑️ Mülleimer | Öffnet einen Mülleimer | `/trash` | – |

Befehle und Berechtigungen: [commands.md](commands.md) · Konfiguration: [configuration.md](configuration.md)
