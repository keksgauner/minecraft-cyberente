# ❓ Hilfe für Spieler

Im Spiel zeigt **`/cyberente help`** (kurz `/ce`) nur das, worauf du Zugriff hast: alle Befehle, die du benutzen darfst – ein Klick
auf einen Befehl schreibt ihn in den Chat, der Hover zeigt die Benutzung. OPs sehen dort auch
`/cyberente update`, `/cyberente update server` und `/cyberente restart`. Darunter stehen die
Themen dieser Seite zum Anklicken – Themen wie Flaggen, Schilder oder Auto nur mit der passenden
Berechtigung. Die Themen heißen englisch wie die Befehle, die deutschen
Namen (z. B. `flaggen`) gehen auch. Bedrock-Spieler (Geyser) bekommen die Hilfe als Formular:
Knöpfe für die Befehlsliste und jedes Thema, ohne Klicks im Chat. Die Texte nennen deshalb
Aktionen statt Java-Tasten (Schleichen statt Shift, „Rechtsklick bzw. Benutzen“). Die Übersicht aller Befehle mit Berechtigungen steht in
[commands.md](commands.md).

## 🚩 Flaggen – `/cyberente help flags` (oder `flaggen`)

- Ein Flaggen-Item bekommst du mit `/flag item <design> [größe]`, alle Designs zeigt `/flag designs`.
- Baue einen Fahnenmast: oben ein Zaun, eine Mauer, ein Eisengitter, eine Kette, ein Endstab oder ein
  Blitzableiter. Auch die Oberseite einer Säule aus vollen Blöcken oder die Seite einer Wand geht –
  jeweils mindestens 3 Blöcke hoch.
- Rechtsklick bzw. Benutzen mit dem Item setzt die Flagge – am Mast auch weiter unten statt an der Spitze
  (die Flagge hängt ab der Oberkante des angeklickten Blocks). Am Mast und auf der Säule
  hängt sie rechts, beim **Schleichen** links; an der Wand ragt sie heraus.
- Mit der Hand abschlagen oder `/flag remove` entfernt die Flagge, das Item bekommst du zurück.
  Rechtsklick bzw. Benutzen auf die Flagge zeigt Infos.
- Größe: `klein`, `mittel`, `gross`, die Länge in Blöcken (z. B. `4`) oder Länge × Höhe (z. B. `4x2`).

## 🪧 Farbige Schilder – `/cyberente help signs` (oder `schilder`)

- Beim Beschriften gehen `&`-Codes (`&c`, `&l`, `&#ff8800`) und Style-Tags wie `<red>` oder
  `<gradient:red:blue>`.
- `/sign <1-4> <text>` setzt eine ganze Zeile des angeschauten Schilds, ohne Breitenlimit.
- `/sign gradient <farbe1> <farbe2>` legt einen Verlauf über alle Zeilen, `/sign clear` entfernt die
  Formatierung (der Text bleibt).
- `/sign copy` und `/sign paste` übertragen Text samt Formatierung auf ein anderes Schild.
- Das Schild darf höchstens 5 Blöcke entfernt und nicht gewachst sein.

## 🚗 Auto fahren – `/cyberente help car` (oder `auto`)

- `/vehicle` (oder `/av`, `/auto`, `/car`, `/a`) setzt dich in dein Auto – mit deinem Modell, deiner Farbe und deiner Hupe.
- `/car model [model]` wählt das Modell (Klassisch, Sportwagen, Limousine, Kleinwagen, Bus), `/car color [color]` die Farbe (12 Farben), `/car horn [kind]` die Hupe – das bleibt gespeichert.
- **Vorwärts** (W) gibt Gas, **Rückwärts** (S) bremst bzw. fährt rückwärts.
- Java: **A**/**D** lenken. Bedrock: Das Auto lenkt dorthin, wohin du schaust.
- **Springen** hupt, **Schleichen** steigt aus – dann verschwindet das Auto.
- Mitfahren: Rechtsklick bzw. Benutzen auf ein Auto setzt dich auf einen freien Platz (Sportwagen, Kleinwagen und Raumauto 2, Klassisch und Limousine 4, Bus 6 Plätze), **Schleichen** steigt aus.
- Jedes Modell fährt anders schnell: Sportwagen am schnellsten, Bus am langsamsten.
- Ohne Wert zeigen `/car model`, `/car color` und `/car horn` die Auswahl zum Anklicken (Hupen: Klassisch, Melodie, Martinshorn, Lkw, Fahrradklingel, Bootshupe) – auch im `/menu` unter Auto.
- Das Raumauto (`/car model rover`) ist auf Mond und Mars am schnellsten.
- Das Auto fährt Stufen von einem Block hoch, der Tacho steht in der Actionbar.
- Das UFO craftest du: oben Glas, mittlere Reihe Eisenblock, Enderperle, Eisenblock, untere Reihe Diamant,
  Redstoneblock, Diamant. Rechtsklick bzw. Benutzen mit dem Item: Du sitzt drin, bis zu drei Spieler steigen per
  Rechtsklick zu. **Springen** steigt, **Sprinten** sinkt, **Schleichen** steigt aus und gibt das Item zurück.
- Mit **F** (Hände tauschen) oder wenn du über den Himmel hinausfliegst, fliegt das UFO von selbst von der Hauptwelt
  zum Mond und vom Mond zurück an deinen Startplatz.

## 🪑 Auf Treppen sitzen – `/cyberente help sit` (oder `sitzen`)

- Stell ein Schild direkt neben eine Treppe (an eine der vier Seiten). Umgedrehte Treppen gehen nicht.
- Rechtsklick bzw. Benutzen auf die Treppe setzt dich hin, mit **Schleichen** stehst du wieder auf.

## 🐔 Huhn beschwören – `/cyberente help chicken` (oder `huhn`)

- Rechtsklick bzw. Benutzen mit rohem oder gebratenem Hähnchen auf Ackerboden beschwört ein Huhn.
- Ein Küken steigt aus dem Boden, dreht sich in einer Partikel-Spirale und wird nach 10 Sekunden zum
  Huhn – jedes Mal mit einem anderen Effekt (Magie, Feuer, Natur, Frost, Party oder Seelen).
- Je nach Server-Einstellung gibt es eine Überraschung dazu.

## 📦 DropChest – `/cyberente help dropchest`

- Schau eine Truhe an (bis 10 Blöcke entfernt) und wirf ein Item weg – es landet direkt in der Truhe.
- Was nicht mehr hineinpasst, fällt auf den Boden.

## 🌍 Welten – `/cyberente help worlds` (oder `welten`)

- Welten können eine Gruppe mit eigenem Inventar bilden. Wechselst du in eine andere Gruppe,
  bekommst du das Inventar dieser Gruppe.
- Auf Mond und Mars gilt eine eigene Schwerkraft. Der Mond ist eine Survival-Welt mit Hügeln, Kratern, eigenen Biomen,
  Fundorten mit Truhen, Erzen, Höhlen, einer Raumstation und Mondkühen mit Helm; auf dem Mars bist du im Kreativmodus.
- Auf dem Mond stürzen ab und zu Meteoroiden ein. Ein Abwehr-Laser schießt sie im Umkreis von 64 Blöcken ab. Rezept:
  oben in der Mitte eine Amethystscherbe, mittlere Reihe Eisenbarren, Diamant, Eisenbarren, untere Reihe Eisenbarren,
  Redstoneblock, Eisenbarren. Stell ihn auf 3×3 Metallblöcke mit freiem Himmel; Rechtsklick bzw. Benutzen zeigt, ob er
  bereit ist.
- In einer Zufallsrezepte-Welt ergibt jedes Rezept etwas anderes (nur Werkbank und Crafter, einzeln craften). `/recipes`
  zeigt, was du dort schon entdeckt hast. Endertruhen und Portale sind dort gesperrt.
- OPs verwalten Welten mit `/worlds`.

## 💀 Tod – `/cyberente help death` (oder `tod`)

- Wenn du stirbst, erscheint ein Spielerkopf mit deinen Items und deiner XP.
- Rechtsklick bzw. Benutzen öffnet ihn; er ist vor Abbau und Explosionen geschützt.
- Unter der Todesmeldung steht ein frecher Spruch, `/deathmessages` schaltet ihn für deine Tode ab.
- `/death` zeigt, wie oft du gestorben bist.

## 💬 Chat – `/cyberente help chat`

- Farben und Styles im Chat: `<red>`, `<bold>`, `<gradient:red:blue>`, `<rainbow>` …
- `@Name` pingt einen Spieler mit Sound. Auf Java sind Links anklickbar.

## 🧭 Teleportieren – `/cyberente help teleport` (oder `teleportieren`, `tpa`)

- `/spawn` bringt dich nach kurzem Countdown zum Spawn (nicht bewegen).
- `/tpa <spieler>` fragt, ob du dich zu ihm teleportieren darfst, `/tpahere <spieler>`, ob er zu dir kommt. Ohne
  Namen wählst du den Spieler aus einer Liste.
- Wer gefragt wird, klickt **[Annehmen]** oder **[Ablehnen]** (Bedrock: Formular) bzw. schreibt `/tpaccept` oder
  `/tpdeny`. Die Anfrage gilt eine Minute.
- Nach dem Annehmen läuft ein kurzer Countdown: stehen bleiben – wer geht oder Schaden nimmt, bricht den Teleport ab.

## 🛡️ OP-Werkzeuge (nur OPs) – `/cyberente help staff` (oder `op`)

- `/tp <spieler>`, `/tp <spieler> <ziel>`, `/tp [spieler] <x> <y> <z> [welt]` – auch in andere Welten; mit `@p`, `~`
  oder `^` gilt der Vanilla-Befehl.
- `/setspawn` setzt den Spawn der Welt, in der du stehst.
- `/heal`, `/feed` und `/god` (kein Schaden, kein Hunger) gehen für dich oder einen Spieler.
- `/vanish` macht dich für alle unsichtbar, die nicht selbst unsichtbar sind, auch in der Tab-Liste und ohne
  Join-Meldung. Unsichtbare sehen sich leuchtend, Truhen öffnen leise, Druckplatten und Mobs reagieren nicht.
- `/god` und `/vanish` bleiben nach Rejoin und Neustart an, bis du sie ausschaltest.

## 🔄 Updates und Neustart (nur OPs) – `/cyberente help update` (oder `updates`)

- Der Updater ist standardmäßig aus. Einschalten mit `/cyberente update enable` (gilt sofort und wird in
  `updater.json` gespeichert) oder `enabled` in `updater.json` auf `true` setzen und neu starten.
- Beim Start und danach alle 8 Stunden (`checkOnStart` und `checkIntervalMinutes` in `updater.json`, 0 = nicht regelmäßig)
  prüft das Plugin, ob es neue Versionen gibt: CyberEnte, CyberEnte-Extended und CyberEnte-Space (GitHub), weitere Plugins aus `updater.json` (Modrinth/GitHub/direkter Link) und das Resource Pack. OPs bekommen
  beim Join einen Hinweis – nur die Einträge mit Update, je eine Zeile.
- `/cyberente update` zeigt nur die Einträge mit Update aus der letzten Prüfung, je eine Zeile mit **[installieren]**
  zum Anklicken (Hover: Quelle und Zustand; Bedrock: der Befehl zum Abtippen). Ist alles aktuell, kommt nur eine Zeile
  mit der Anzahl (Hover: wann geprüft wird). `/cyberente update list [seite]` zeigt alle Einträge mit Version, Quelle
  und Zustand, seitenweise zum Blättern. `/cyberente update help` listet alle Update-Befehle, die du benutzen darfst.
- `/cyberente update check` prüft jetzt, installiert danach wie die automatische Prüfung alles mit
  `autoUpdate: true` und zeigt wie `/cyberente update`, was noch offen ist; automatisch Installiertes steht in einer
  Zeile (Details im Hover).
- `/cyberente update info <eintrag>` zeigt für einen Eintrag alle Schalter, die Quelle, installierte und verfügbare
  Version der letzten Prüfung und die Backups. Mit Schalter-Recht schaltest du die Schalter per Klick um
  (Bedrock: Knöpfe im Formular).
- Installiert wird mit `/cyberente update install <ziel|all>` und nur mit Prüfsumme. Automatisch
  Einträge mit `autoUpdate: true` (Standard an; `/cyberente update autoupdate <eintrag|all> on|off`).
  Vorabversionen nur mit den gewählten Arten in `preReleases` (Standard keine;
  `/cyberente update prereleases <eintrag|all> beta,rc` bzw. `none`; Arten `alpha`, `beta`, `rc`, `snapshot`, `any`). Auch eine neue Hauptversion wird installiert, außer
  mit `majorUpdates: false` (`/cyberente update majorupdates <eintrag|all> on|off`), dann nur gemeldet.
  `/cyberente update notify <eintrag|all> off` = Eintrag gar nicht mehr beachten.
- Plugins landen in `plugins/update/` und werden beim nächsten Neustart aktiv; die alte Jar liegt dann in
  `plugins/CyberEnte/backup/`. Backups älter als `backupRetentionDays` (Standard 7, 0 = nie) löscht der Updater,
  das jüngste je Datei bleibt.
- Fehlt ein Plugin mit `installMissing: true` (Standard bei Geyser, Floodgate, ViaVersion und ViaBackwards;
  `/cyberente update installmissing <plugin|all> on|off`), installiert der Updater es nach denselben Regeln direkt in
  `plugins/`; die Liste zeigt es als „nicht installiert“.
- Resource Pack: Java-Spieler bekommen das neue Pack beim nächsten Join, die Bedrock-Dateien liegen bei
  Geyser und brauchen einen Neustart.
- Server-Software (Paper/Folia, Recht `cyberente.update.server`), nur per Befehl: `/cyberente update server` zeigt den
  neuesten Build der laufenden Minecraft-Version und neuere Versionen. `/cyberente update server install` installiert
  den neuesten Build der laufenden Version, `/cyberente update server install <version>` wechselt nach einem Hinweis
  (Welten, Plugins, Backup) und `confirm` auf eine neue Minecraft-Version. Die Server-Jar wird unter ihrem Namen
  ersetzt (die alte liegt in `plugins/CyberEnte/backup/`) und wirkt erst nach dem Neustart. Nur stabile Builds, außer
  `server.preReleases` erlaubt beta/alpha (`/cyberente update prereleases server beta`).
- Bis zum Neustart erinnert dich ein Hinweis beim Join. `/cyberente restart [sekunden|cancel]` beendet
  den Server mit Countdown (Standard 30 Sekunden); das Panel startet ihn danach neu.
- Automatischer Neustart nach automatischen Installationen (Standard aus): `/cyberente update autorestart empty on|off`
  = Neustart, wenn eine Minute niemand online war; `/cyberente update autorestart countdown on|off` = Neustart mit
  angekündigtem Countdown (3 Minuten), wenn Spieler online sind. Beide an: leer nach der Minute, sonst Countdown. Nie während einer Installation oder Welt-Aktion; `/cyberente restart cancel` bricht ab.
