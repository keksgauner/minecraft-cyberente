# ⚙️ Konfiguration

Alle Dateien liegen in `plugins/CyberEnte/` und werden beim ersten Start mit Standardwerten per JSON angelegt.

## `mysql.json`

Datenbank-Verbindung:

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

## `config.json`

Einstellbare Werte – Grenzen, Zeiten, Abklingzeiten, Reichweiten und Schalter (ADR-035). Die Standardwerte sind die
Werte, die bis 3.7.0 fest im Code standen; ohne Änderung verhält sich das Plugin also wie vorher. Fehlende Schlüssel
schreibt das Plugin beim Start mit ihrem Standard in die Datei, gesetzte Werte bleiben unverändert. **Werte werden beim
Start gelesen, Änderungen brauchen einen Neustart.** Werte außerhalb ihres Bereichs werden auf die Grenze gesetzt
(einmal eine Warnung im Log), in der Datei bleibt der eingetragene Wert stehen.

```json
{
  "configVersion": 1,
  "features": { "chickenReward": true, "cheatBlock": false, "deathMessages": true },
  "restart": { "mode": "stop", "countdownSeconds": 30 },
  "flags": {
    "maxPerChunk": 8, "maxDisplays": 128, "updatePeriod": 4,
    "maxDesignSize": 64, "maxLength": 8.0, "maxHeight": 6.0
  },
  "homes": { "maxHomes": 3 },
  "afk": { "timeoutSeconds": 300 },
  "chatImage": { "cooldownSeconds": 30, "maxWidth": 60, "maxHeight": 40 },
  "sign": { "range": 5 },
  "dropChest": { "range": 10 },
  "stats": { "topLimit": 10 },
  "teleport": { "tpaTimeoutSeconds": 60, "tpaCooldownSeconds": 10, "tpaWarmupSeconds": 3, "spawnWarmupSeconds": 3 },
  "vanish": { "itemPickup": false, "silentContainers": true, "glow": true }
}
```

| Schlüssel | Standard | Bereich | Bedeutung |
|---|---|---|---|
| `configVersion` | `1` | – | Aufbau der Datei, nicht von Hand ändern |
| `features.chickenReward` | `true` | – | Zufalls-Belohnung nach dem Wachsen eines gepflanzten Huhns |
| `features.cheatBlock` | `false` | – | Cheat-Sperre: verhindert für alle Spieler Spielmodus-Wechsel außer zu Survival, Gamerule-Änderungen und Teleports per Befehl. Kollidiert mit dem Kreativmodus auf dem Mars und mit `/gm`, daher nur bei Bedarf einschalten |
| `features.deathMessages` | `true` | – | Todesnachrichten unter der Vanilla-Meldung |
| `restart.mode` | `stop` | `stop`, `auto`, `restart` | Wie `/cyberente restart` den Server beendet: `stop` = immer Stopp (das Panel startet den Server danach neu); `auto` = Neustart über das Restart-Skript, wenn in `spigot.yml` `settings.restart-script` gesetzt ist und die Datei existiert, sonst Stopp; `restart` = immer `Bukkit.restart()` (ohne Skript stoppt der Server). Unbekannte Werte → `stop` |
| `restart.countdownSeconds` | `30` | 1–3600 | Countdown von `/cyberente restart` ohne Zahl |
| `flags.maxPerChunk` | `8` | 1–256 | Höchstens so viele Flaggen pro Chunk; ein Limit pro Spieler gibt es nicht |
| `flags.maxDisplays` | `128` | 1–1024 | Entwürfe, die mehr Block-Displays brauchen, werden beim Laden übersprungen |
| `flags.updatePeriod` | `4` | 1–20 | Alle wie viele Ticks die Flaggen-Welle neu berechnet wird; der Client interpoliert dazwischen |
| `flags.maxDesignSize` | `64` | 8–256 | Größte Breite und Höhe eines Entwurfs in `flags.json` (Pixel) |
| `flags.maxLength` | `8.0` | 1–32 | Größte Länge eines Flaggen-Items in Blöcken (`/flag item <design> <länge>` bzw. `<länge>x<höhe>`) |
| `flags.maxHeight` | `6.0` | 0,5–32 | Größte Höhe einer gestreckten Flagge in Blöcken (`<länge>x<höhe>`) |
| `homes.maxHomes` | `3` | 1–100 | Homes pro Spieler |
| `afk.timeoutSeconds` | `300` | 30–86400 | Sekunden ohne Bewegung, bis ein Spieler AFK ist |
| `chatImage.cooldownSeconds` | `30` | 0–3600 | Wartezeit zwischen zwei Bildern eines Spielers (`/ci`); `cyberente.chatimage.bypasscooldown` umgeht sie |
| `chatImage.maxWidth`, `chatImage.maxHeight` | `60`, `40` | 1–120, 1–80 | Größtes Bild im Chat (Zeichen × Zeilen) |
| `sign.range` | `5` | 1–16 | Wie weit das Schild für `/sign` entfernt sein darf (Blöcke) |
| `dropChest.range` | `10` | 1–32 | Wie weit eine Kiste entfernt sein darf, um Items hineinzuwerfen (Blöcke) |
| `stats.topLimit` | `10` | 1–50 | Einträge der Bestenlisten (`/playtime top`, `/death top`) |
| `teleport.tpaTimeoutSeconds` | `60` | 10–600 | So lange gilt eine `/tpa`- bzw. `/tpahere`-Anfrage |
| `teleport.tpaCooldownSeconds` | `10` | 0–600 | Wartezeit zwischen zwei Anfragen eines Spielers |
| `teleport.tpaWarmupSeconds` | `3` | 0–30 | Countdown nach dem Annehmen; Gehen auf einen anderen Block oder Schaden bricht ab. `0` = sofort |
| `teleport.spawnWarmupSeconds` | `3` | 0–30 | Countdown vor `/spawn`, Abbruch wie bei `/tpa`. `0` = sofort; mit `cyberente.spawn.nowarmup` (OPs) immer sofort |
| `vanish.itemPickup` | `false` | – | Unsichtbare (`/vanish`) heben Items auf |
| `vanish.silentContainers` | `true` | – | Unsichtbare öffnen Truhen, Fässer und Shulkerkisten ohne Deckel und Geräusch (Kopie, die jeden Tick mit der Kiste abgeglichen wird; ändern Spieler und Welt denselben Platz, werden gleiche Items verrechnet, sonst wird die Änderung des Spielers rückgängig gemacht – nichts wird verdoppelt oder geht verloren); Kisten mit noch nicht erzeugtem Loot öffnen normal; in die Kopie einer Shulkerkiste passen keine Shulkerkisten |
| `vanish.glow` | `true` | – | Unsichtbare sehen andere Unsichtbare leuchtend |

**Umzug aus `storage.json`:** Bis 3.7.0 standen die Schalter, die Flaggen-Grenzen und `restart.mode` in
`storage.json` (`chickenRewardEnabled`, `cheatBlockEnabled`, `deathMessagesEnabled`, `flagMaxPerChunk`,
`flagMaxDisplays`, `flagUpdatePeriod`, `restart.mode`). Fehlt in `config.json` die `configVersion` (neue Datei), übernimmt
das Plugin diese Werte beim Start einmal (Meldung im Log); `storage.json` verliert die Schlüssel beim nächsten Speichern (die Datei heißt seit 3.9.1 `worlds.json`).

## `vehicle.json`

Das Auto: Höchstgeschwindigkeiten und Hupen (seit 3.9.1, vorher Abschnitt `vehicle` in `config.json`). Wie bei
`config.json` werden fehlende Schlüssel beim Start ergänzt, Werte außerhalb ihres Bereichs begrenzt (Warnung im Log),
Änderungen brauchen einen Neustart. Die zwölf Autofarben sind fest im Plugin (sie müssen zu den Modellen im Resource
Pack passen).

```json
{
  "configVersion": 4,
  "maxSpeedKmh": 43.2, "maxReverseSpeedKmh": 10.8, "maxWaterSpeedKmh": 5.76,
  "modelMaxSpeedKmh": { "classic": 43.2, "sports": 72.0, "sedan": 54.0, "compact": 36.0, "van": 32.4, "rover": 43.2 },
  "modelSpaceSpeedKmh": { "rover": 100.0 },
  "horns": {
    "classic": { "sound": "minecraft:block.note_block.didgeridoo", "volume": 1.5,
      "notes": [{ "note": 16, "ticks": 5 }, { "note": 16, "ticks": 5 }], "packSound": "cyberente:vehicle/horn.classic" },
    "melody": { "sound": "minecraft:block.note_block.pling", "volume": 1.5,
      "notes": [{ "note": 6, "ticks": 3 }, { "note": 6, "ticks": 3 }, { "note": 6, "ticks": 3 },
                { "note": 11, "ticks": 6 }, { "note": 15, "ticks": 9 }, …zweimal, der letzte Ton 12 Ticks] },
    "siren": { "sound": "minecraft:block.note_block.bit", "volume": 2.5,
      "notes": [{ "note": 15, "ticks": 2 }, { "note": 15, "ticks": 2 }, { "note": 20, "ticks": 2 }] },
    "truck": { "sound": "minecraft:block.note_block.didgeridoo", "volume": 2.5,
      "notes": [{ "note": 4, "ticks": 0 }, { "note": 8, "ticks": 10 }, { "note": 4, "ticks": 0 }, { "note": 8, "ticks": 10 }] },
    "bell": { "sound": "minecraft:block.note_block.bell", "volume": 1.0,
      "notes": [{ "note": 18, "ticks": 3 }, { "note": 18, "ticks": 6 }] },
    "boat": { "sound": "minecraft:block.note_block.didgeridoo", "volume": 3.0,
      "notes": [{ "note": 0, "ticks": 0 }, { "note": 7, "ticks": 8 }, { "note": 0, "ticks": 0 }, { "note": 7, "ticks": 8 }] }
  }
}
```

| Schlüssel | Standard | Bereich | Bedeutung |
|---|---|---|---|
| `configVersion` | `4` | – | Aufbau der Datei, nicht von Hand ändern (2 seit 3.9.2: die Standard-Sounds `cyberente:horn.<art>` aus 3.9.1 werden beim Start in `cyberente:vehicle/horn.<art>` umbenannt; 3 seit 3.9.3: die alte kurze Standard-Melodie wird durch die längere ersetzt; 4 seit 3.9.5: das klassische Auto übernimmt `maxSpeedKmh` in `modelMaxSpeedKmh`; eigene Werte bleiben jeweils) |
| `maxSpeedKmh` | `43.2` | 1–100 | Höchstgeschwindigkeit vorwärts an Land für Modelle, die in `modelMaxSpeedKmh` fehlen (km/h, 1 Block = 1 m) |
| `modelMaxSpeedKmh` | siehe oben | je 1–100 | Höchstgeschwindigkeit vorwärts an Land je Automodell (`classic`, `sports`, `sedan`, `compact`, `van`, `rover`). Jedes Modell erreicht sie in etwa 2 s (schnellere beschleunigen stärker); im Wasser gilt höchstens `maxWaterSpeedKmh`, rückwärts höchstens `maxReverseSpeedKmh`. Fehlende Modelle werden ergänzt |
| `modelSpaceSpeedKmh` | `rover` 100 | je 1–100 | Höchstgeschwindigkeit in Weltraumwelten (Mond, Mars, Gruppe `space`) je Automodell; Modelle, die hier fehlen, fahren dort wie überall |
| `maxReverseSpeedKmh` | `10.8` | 1–100 | Höchstgeschwindigkeit rückwärts |
| `maxWaterSpeedKmh` | `5.76` | 1–100 | Höchstgeschwindigkeit im Wasser |
| `horns.classic`, `.melody`, `.siren`, `.truck`, `.bell`, `.boat` | siehe oben | – | Die sechs Hupen (Klassisch, Melodie, Martinshorn, Lkw, Fahrradklingel, Bootshupe; das Beispiel oben kürzt Martinshorn und Bootshupe – Standard sind beim Martinshorn je 6 × Ton 15 und 6 × Ton 20 mit 2 Ticks, zweimal hintereinander, bei der Bootshupe 5 × der Akkord 0 + 7 alle 8 Ticks (2 s); Leertaste im Auto, Auswahl mit `/car hupe`): `sound` = Sound-Name (z. B. `minecraft:block.note_block.bell`; Notenblock-Instrumente: harp, bass, bell, flute, chime, guitar, xylophone, iron_xylophone, cow_bell, didgeridoo, bit, banjo, pling), `volume` 0.1–4 (über 1 weiter hörbar), `notes` 1–32 Töne mit `note` 0–24 wie am Notenblock (12 = Grundton, 24 = eine Oktave höher) und `ticks` 0–20 bis zum nächsten Ton (20 = 1 s; 0 = gleichzeitig mit dem nächsten). Höchstens 5 s je Hupe, der Rest wird abgeschnitten. Während die Tonfolge läuft (und 5 Ticks danach) hupt die Leertaste nicht erneut. Ungültiger Sound oder keine Töne → Standard-Hupe (Warnung im Log). `packSound` = eigener Sound aus dem [Resource Pack](https://github.com/keksgauner/minecraft-cyberente-resource-pack) (Standard `cyberente:vehicle/horn.<art>`, ab Pack 3.0.4), den Spieler mit Pack einmal statt der Tonfolge hören – Bedrock-Spieler immer, Java-Spieler, wenn der Server ihnen das Pack geschickt hat (Updater oder `server.properties`) und es geladen ist; alle anderen hören die Tonfolge. `""` = immer die Tonfolge. Fehlt der Schlüssel, wird der Standard ergänzt |

**Umzug aus `config.json`:** Fehlt `vehicle.json` (bzw. dort die `configVersion`), übernimmt das Plugin beim Start
einmal den Abschnitt `vehicle` aus `config.json` (Meldung im Log); `config.json` verliert ihn beim selben Start.

## `worlds.json`

Bis 3.9.0 hieß die Datei `storage.json`; sie wird beim ersten Start mit 3.9.1 umbenannt (Meldung im Log). Welten und
Welt-Gruppen (Daten, die das Plugin per Befehl selbst schreibt):

```json
{
  "worlds": {
    "moon": { "generator": "MOON", "environment": "NORMAL" }
  },
  "worldGroups": {
    "moon": ["moon"],
    "space": ["mars"]
  }
}
```

- `worlds` – per `/worlds generate` angelegte Welten, werden beim Start geladen (nicht auf Folia).
  Ist der `generator` unbekannt, zum Beispiel weil sein Plugin fehlt, wird die Welt nicht geladen (Fehler im Log).
  - `randomRecipes` (Standard `false`) – Zufallsrezepte in dieser Welt, geschaltet mit `/recipes reshuffle` bzw.
    `disable`. Die Welt braucht eine eigene Gruppe in `worldGroups`, sonst lassen sich Items mitnehmen (Warnung im Log).
  - `recipeSeed` – Seed der Vertauschung; fehlt er, gilt der Seed der Welt.
- `worldGroups` – Welten einer Gruppe teilen sich ein Inventar; Welten ohne Gruppe gehören zu `default`.
  Mond (Survival) und Mars (Creative) gehören in **getrennte** Gruppen, sonst lassen sich Creative-Items auf den Mond
  mitnehmen.

Einstellungen stehen seit 3.8.0 in [`config.json`](#configjson); alte Schlüssel (auch der frühere Block `updater`) werden
ignoriert und beim nächsten Speichern entfernt.

## `updater.json`

Updater für CyberEnte, CyberEnte-Extended, CyberEnte-Space, weitere Plugins und das Resource Pack (siehe
`/cyberente update` in [commands.md](commands.md), ADR-025/026/027/030); dazu die Server-Software Paper/Folia, die
nur per Befehl aktualisiert wird ([Abschnitt unten](#server-software-paperfolia), ADR-034). **Standardmäßig aus** (`enabled: false`): dann
prüft und installiert er nichts und schickt auch kein Resource Pack. Eingeschaltet prüft er mit `checkOnStart` **beim Plugin-Start
und dann alle `checkIntervalMinutes`** im Hintergrund. Installiert wird per `/cyberente update install <ziel|all>`; von selbst
nur, was **`autoUpdate: true`** hat (an jedem Eintrag Standard **an**, wirkt aber erst mit eingeschaltetem Updater),
Vorabversionen nur mit den Arten in **`preReleases`** (Standard `[]` = nur stabile Releases), und neu gestartet wird von selbst nur mit
**`autoRestart.emptyServer`** bzw. **`autoRestart.countdown`** (beide Standard aus). Werte werden beim Start gelesen,
kaputte Einträge mit Warnung übersprungen. **Jeder Eintrag zeigt alle Schalter** (`notify`, `autoUpdate`,
`preReleases`, `majorUpdates`, `requireChecksum`, in `plugins` zusätzlich `installMissing`): fehlende Schlüssel
schreibt das Plugin beim Start mit ihrem Standard in die Datei, gesetzte Werte bleiben unverändert.

Der Hauptschalter `enabled`, die Schalter der Einträge `notify`, `autoUpdate`, `preReleases`, `majorUpdates`,
`installMissing` (nur `plugins`) und `autoRestart.emptyServer`/`countdown` lassen sich auch im Spiel ändern
(`/cyberente update enable|disable`, `notify|autoupdate|majorupdates <eintrag|all> on|off`,
`installmissing <plugin|all> on|off`, `prereleases <eintrag|all> <art,…|none>`, `autorestart empty|countdown on|off`,
Permission `cyberente.update.manage`): Der Befehl liest die
Datei neu (Änderungen von Hand bleiben erhalten), ändert den Schalter, speichert und wendet alles **sofort** an –
der Updater wird mit der neuen Datei neu aufgebaut (eine laufende Prüfung oder Installation läuft vorher zu Ende),
Prüfung beim Einschalten und Timer wie beim Start, das Resource Pack ab dem nächsten Join, der Neustart-Hinweis
bleibt erhalten.

```json
{
  "configVersion": 12,
  "enabled": false,
  "notify": true,
  "checkOnStart": true,
  "checkIntervalMinutes": 480,
  "backupRetentionDays": 7,
  "cyberente": [
    { "plugin": "CyberEnte", "source": "github", "repo": "keksgauner/minecraft-cyberente",
      "asset": "CyberEnte-paper.jar",
      "notify": true, "autoUpdate": true, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "CyberEnte-Extended", "source": "github", "repo": "keksgauner/minecraft-cyberente-extended",
      "asset": "CyberEnte-Extended-paper.jar",
      "notify": true, "autoUpdate": true, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "CyberEnte-Space", "source": "github", "repo": "keksgauner/minecraft-cyberente-space",
      "asset": "CyberEnte-Space-paper.jar",
      "notify": true, "autoUpdate": true, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true }
  ],
  "plugins": [
    { "plugin": "Geyser-Spigot", "source": "geysermc", "project": "geyser",
      "notify": true, "autoUpdate": true, "installMissing": true, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "floodgate", "source": "geysermc", "project": "floodgate",
      "notify": true, "autoUpdate": true, "installMissing": true, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "ViaVersion", "source": "modrinth", "project": "viaversion",
      "notify": true, "autoUpdate": true, "installMissing": true, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "ViaBackwards", "source": "modrinth", "project": "viabackwards",
      "notify": true, "autoUpdate": true, "installMissing": true, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "ViaRewind", "source": "modrinth", "project": "viarewind",
      "notify": true, "autoUpdate": true, "installMissing": false, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "InteractionVisualizer", "source": "modrinth", "project": "interactionvisualizer",
      "notify": true, "autoUpdate": true, "installMissing": false, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "NBTAPI", "source": "modrinth", "project": "nbtapi",
      "notify": true, "autoUpdate": true, "installMissing": false, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "Plan", "source": "modrinth", "project": "plan",
      "notify": true, "autoUpdate": true, "installMissing": false, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true },
    { "plugin": "BlueMap", "source": "modrinth", "project": "bluemap",
      "notify": true, "autoUpdate": true, "installMissing": false, "preReleases": [],
      "majorUpdates": true, "requireChecksum": true }
  ],
  "resourcePack": {
    "notify": true,
    "repo": "keksgauner/minecraft-cyberente-resource-pack",
    "preReleases": [],
    "majorUpdates": true,
    "java": { "enabled": true, "autoUpdate": true, "required": false, "prompt": ["…"] },
    "bedrock": { "enabled": true, "autoUpdate": true, "geyserFolder": "plugins/Geyser-Spigot" }
  },
  "server": {
    "preReleases": []
  },
  "autoRestart": {
    "emptyServer": false,
    "emptyDelaySeconds": 60,
    "countdown": false,
    "countdownSeconds": 180
  }
}
```

So sieht die Datei nach dem ersten Start aus (Standardwerte). Einschalten mit `"enabled": true` bzw.
`/cyberente update enable`; danach installiert der Updater stabile Releases von selbst, auch neue Hauptversionen –
wer das nicht will, schaltet `autoUpdate` oder `majorUpdates` am Eintrag (oder mit `all` an allen) aus.
Vorabversionen gibt es erst mit Arten in `preReleases`, z. B. `["beta", "rc"]`.

- `configVersion` – Aufbau der Datei, vom Plugin gesetzt, nicht von Hand ändern. Eine ältere Datei wird beim Start
  auf `12` gebracht. Dabei werden **nur fehlende Schlüssel ergänzt** (mit dem Standard oben) und umbenannte
  Schlüssel übertragen, **gesetzte Werte bleiben unverändert**: aus Version `2` (`autoRestart` mit `enabled` +
  `when`) wird `when: empty` zu `emptyServer: true`, `when: countdown` zu `emptyServer` **und** `countdown: true`,
  ausgeschaltet bleibt aus; aus Version `3` wird `enabled` an den Einträgen und am Resource Pack zu `notify`.
  Das alte `preReleases: true` wird zu `["alpha", "beta", "rc", "snapshot"]`, `false` zu `[]`.
  Achtung: Ein Eintrag ohne `autoUpdate` (bis Version 4 hieß das „aus“) bekommt jetzt `true`.
  Ausnahme von „gesetzte Werte bleiben“: Beim Umstieg von `8` (3.4.0) auf `9` bekommen ViaRewind,
  InteractionVisualizer, NBTAPI, Plan und BlueMap `installMissing: false` (3.4.0 hatte sie ungefragt auf `true`
  gesetzt); wer sie fehlend installieren lassen will, schaltet sie mit `/cyberente update installmissing` wieder an.
  Das Log nennt die Umstellung. Von `9` auf `10` kommt nur `backupRetentionDays` mit `7` dazu, von `10` auf `11` nur der Abschnitt `server`
  mit `preReleases: []` (nur stabile Server-Builds), von `11` auf `12` der Eintrag CyberEnte-Space in `cyberente`.
  Einträge in `cyberente` werden nur aktualisiert, wenn das Plugin da ist, und nie fehlend installiert.

- `enabled` – der ganze Updater (Standard `false`): Prüfungen, Installationen und das Resource Pack (auch das
  Senden des Java-Packs beim Join). Aus = `/cyberente update check` und `install` melden nur, dass er aus ist (mit dem Hinweis auf `/cyberente update enable`).
- `notify` – wer die Hinweise bekommt. `true` (Standard): OPs (`cyberente.update`) beim Join (neue Versionen,
  Neustart-Hinweis) und online nach automatischen Installationen, dazu die Konsole. `false`: nur die Konsole.
  Die Antwort auf `/cyberente update check`/`install` kommt immer beim Absender an.
  `/cyberente update check` installiert nach der Prüfung wie die automatische Prüfung alles mit `autoUpdate`.
- `checkOnStart` – beim Plugin-Start prüfen (Standard `true`); `false` = nicht beim Start.
- `checkIntervalMinutes` – Minuten zwischen zwei automatischen Prüfungen (Standard `480` = 8 Stunden);
  `0` = keine regelmäßige Prüfung. Ohne `checkOnStart` kommt die erste regelmäßige Prüfung nach einem vollen
  Intervall. `checkOnStart: false` und `0` = nur per `/cyberente update check`; dann installiert auch `autoUpdate`
  nichts. Liegt die letzte Prüfung (`lastCheck` in
  `updater-lock.json`) beim Start weniger als das Intervall zurück, wird nicht sofort geprüft, sondern erst,
  wenn das Intervall seit der letzten Prüfung um ist – häufige Neustarts kosten so keine Anfragen. Bis dahin
  gibt es keine Join-Hinweise; `/cyberente update check` prüft jederzeit sofort. Spätere Prüfungen melden nur Versionen, die sich seit der letzten Prüfung geändert haben.
- `backupRetentionDays` – Tage, die Kopien in `plugins/CyberEnte/backup/` bleiben (Standard `7`; `0` = nie löschen,
  negativ = Standard mit Warnung). Beim Plugin-Start (auch mit ausgeschaltetem Updater) und nach jeder Prüfung
  löscht der Updater ältere Kopien (Zeit der letzten Änderung der Datei), nie während einer Installation; **die
  jüngste Kopie jeder Datei bleibt immer**, auch wenn sie älter ist. Zu einer Datei gehören die Kopien mit gleichem
  Namen bis zur Version und gleicher Endung (`CyberEnte-paper-3.3.0.jar`, `CyberEnte-paper-3.4.0.jar`). Jede
  gelöschte Kopie steht im Log. Wie viele Kopien es zu einem Eintrag gibt, zeigt `/cyberente update info <eintrag>`.
- `notify` (an jedem Eintrag, Standard `true`) – den Eintrag prüfen und melden; `false` = gar nicht beachten (nicht
  geprüft, nicht gemeldet, nicht installiert). Nicht zu verwechseln mit dem `notify` oben (wer die Hinweise bekommt).
  Bis `configVersion` 3 hieß der Schalter `enabled`.
- `autoUpdate` (an jedem Eintrag, Standard `true`) – nach einer Prüfung (automatisch oder `/cyberente update check`) **ohne Install-Befehl** installieren;
  `false` = nur per `/cyberente update install`. Es gelten
  dieselben Regeln wie beim Befehl (Prüfsumme, gleiche Hauptversion). Plugins werden erst nach dem Neustart aktiv
  (Neustart-Hinweis, mit `autoRestart` automatisch). Der Hover der Kopfzeile von `/cyberente update` (bzw. der Zeile
  „alles aktuell“) zeigt, was automatisch installiert wird und ob automatisch neu gestartet wird.
- `preReleases` (an jedem Eintrag, Standard `[]` = nur stabile Releases) – Liste der Vorabversions-Arten, die
  zusätzlich angeboten und installiert werden: `alpha`, `beta`, `rc`, `snapshot`, dazu `any` (jede Vorabversion).
  Bei `github` zählt das Suffix im Tag (`v3.3.0-alpha.1`, `-beta…`, `-rc…`, `-SNAPSHOT`, Groß-/Kleinschreibung
  egal); ein anderes Suffix (`-dev.5`) oder ein Release, das nur als Pre-Release markiert ist, nur mit `any`;
  Entwürfe nie. Bei `modrinth` fügen `alpha`/`beta` diese Versionstypen zu `versionTypes` hinzu (`any` beide),
  `rc` und `snapshot` gibt es dort nicht. Bei `geysermc`, `url` und `none` ohne Wirkung. Eine unbekannte Art
  überspringt den Eintrag (Warnung im Log). Eine Vorabversion ist älter als die Version ohne Suffix
  (`3.3.0-beta.1` < `3.3.0`), danach geht es also mit dem stabilen Release weiter. Gleiche Regeln wie sonst
  (Prüfsumme, Hauptversion nach `majorUpdates`).
- `requireChecksum` (an jedem Eintrag, Standard `true`) – nur mit veröffentlichter Prüfsumme installieren
  (SHA-256/SHA-512; GitHub `SHA256SUMS.txt`, Modrinth-API, GeyserMC-API, bei `url` `checksum`/`checksumUrl`).
  `false` (Opt-in, alle Quellen) = fehlt sie, wird die Datei trotzdem geladen, vom Plugin gehasht (SHA-256 im Log)
  und installiert. Eine vorhandene Prüfsumme wird weiter geprüft. Schützt dann nur über HTTPS, nicht vor einer
  manipulierten Datei an der Quelle.
- `majorUpdates` (an jedem Eintrag, Standard `true`) – auch eine **neue Hauptversion** installieren (per Befehl und,
  mit `autoUpdate`, automatisch), z. B. ViaVersion 5 → 6. `false` = eine neue Hauptversion nur melden, installiert
  wird nur die gleiche Hauptversion. Ältere Hauptversionen nie. Beim Resource Pack heißt das: auch ein Pack mit
  höherer Hauptversion als CyberEnte.
- `autoRestart` – automatischer Neustart nach **automatischen** Installationen, die einen Neustart brauchen (Plugins,
  Bedrock-Pack). Nach jeder automatischen Prüfung, nach der ein Neustart aussteht, wird er versucht – auch für
  Installationen per Befehl, die noch auf den Neustart warten.
  Zwei getrennte Schalter, beide Standard `false` (beide aus = nur der Neustart-Hinweis für OPs):
  - `emptyServer` – Neustart, wenn **niemand online** ist, und zwar erst, wenn der Server `emptyDelaySeconds`
    lang leer war (geprüft jede Sekunde). Kommt in der Zeit jemand online, gilt der Countdown-Weg (mit `countdown`)
    bzw. es wird weiter gewartet; niemand wird rausgeworfen.
  - `emptyDelaySeconds` – so lange muss der Server leer sein (Standard `60`, 0–3600; `0` = sofort); nur in der
    Datei.
  - `countdown` – Neustart nach einem angekündigten Countdown von `countdownSeconds`, wenn Spieler online sind
    (Ansagen im Chat: „Der Server startet in … neu, um Updates zu aktivieren: …“). Ist nur dieser Schalter an,
    gibt es den Countdown auch bei leerem Server.
  - Beide an: leerer Server → nach `emptyDelaySeconds`, sonst Countdown.
  - `countdownSeconds` – Länge des Countdowns (Standard `180` = 3 Minuten, 1–3600); nur in der Datei. Aus einer
    älteren Datei (bis `configVersion` 6) wird der alte Vorlagen-Wert `300` zu `180`, jeder andere Wert bleibt.
  - Nie während kritischer Vorgänge: Am Ende des Countdowns wartet der Neustart, solange eine Installation des
    Updaters oder eine Welt-Aktion (`/worlds generate`, `remove`, `delete`) läuft (Ansage „Der Neustart wartet …“).
  - Wie der Server endet, bestimmt `restart.mode` in [`config.json`](#configjson) (wie bei `/cyberente restart`).
  - `/cyberente restart cancel` bricht einen automatischen Countdown oder das Warten auf einen leeren Server ab;
    der nächste Versuch kommt nach der nächsten automatischen Prüfung.
- `cyberente` – CyberEnte und CyberEnte-Extended, Felder wie bei `plugins` (Standard: GitHub-Releases). Versionen werden streng verglichen (SemVer). Ein gelöschter Eintrag oder `notify: false` wird nicht
  aktualisiert; fehlt Extended auf dem Server, steht eine Warnung im Log.
- `plugins` – weitere Plugins; nicht installierte werden übersprungen, außer mit `installMissing: true`. Versionen
  werden locker verglichen (führende Zahlen + Build-Nummer). Felder:
  - `plugin` – exakter Plugin-Name (wie in `/plugins`).
  - `installMissing` – `true`: Fehlt das Plugin auf dem Server, lädt der Updater es aus seiner Quelle und legt die
    Jar direkt in `plugins/` (aktiv nach dem nächsten Neustart). Es gelten dieselben Regeln wie bei einem Update:
    Prüfsumme (`requireChecksum`), Vorabversionen nur nach `preReleases`, ohne Befehl nur mit `autoUpdate`, sonst
    per `/cyberente update install <ziel|all>`; danach Neustart-Hinweis bzw. `autoRestart`. Installiert wird die
    neueste angebotene Version (es gibt keine installierte Hauptversion, `majorUpdates` spielt daher keine Rolle).
    Dateiname: `fileName`, sonst der Name der Release-Datei. Liegt schon eine andere Jar mit diesem Plugin-Namen in
    `plugins/` (etwa eine, die nicht geladen wurde), wird nichts installiert (Hinweis bei der Installation). Mit
    `source: none` ist nur ein Hinweis möglich („nicht installiert – bitte von Hand installieren“). In der Liste
    (`/cyberente update list`) steht ein fehlendes Plugin mit `-` und „nicht installiert – wird installiert“ (mit `autoUpdate`) bzw.
    „nicht installiert – installierbar“. Standard: `true` nur am Kern der mitgelieferten Einträge (Geyser-Spigot,
    floodgate, ViaVersion, ViaBackwards), `false` an ViaRewind, InteractionVisualizer, NBTAPI, Plan, BlueMap und
    an eigenen Einträgen (fehlt der Schlüssel, gilt `false`). Beim Umstieg auf `configVersion` 8 bekommen Einträge
    mit dem Namen eines Kern-Eintrags `true`, alle anderen `false`; beim Umstieg von 8 auf 9 werden die fünf
    optionalen mitgelieferten Einträge auf `false` gesetzt (siehe `configVersion`). Umschalten im Spiel:
    `/cyberente update installmissing <plugin|all> on|off` (`all` = alle Einträge von `plugins`). Gibt es nur in
    `plugins`, nicht in `cyberente` und nicht beim Resource Pack.
  - `source` – `modrinth`, `github`, `geysermc` (Geyser/Floodgate), `url` (direkter Link auf die Jar)
    oder `none` (keine Quelle mit Prüfsumme, nur Link in `page`).
  - `project` bei `geysermc` – `geyser` oder `floodgate`. Gefragt wird die GeyserMC-Download-API
    (`download.geysermc.org/v2/projects/<project>/versions/latest/builds/latest`), geladen die
    Spigot/Paper-Datei mit ihrer SHA-256. Weil Geyser in der Jar nur `2.12.2-SNAPSHOT` ohne Build-Nummer
    angibt, gilt ein Build als neu, wenn seine SHA-256 von der laufenden Jar abweicht (Version mit Build,
    z. B. `2.12.2 (Build 1335)`). Die Links `…/downloads/spigot` sind die richtigen für Paper,
    `…/downloads/standalone` ist der eigenständige Geyser-Server.
  - `project` – Modrinth-Slug (`modrinth`). Geprüft werden Versionen für einen der `loaders`
    (Standard `["paper"]`, sonst z. B. `spigot`, `bukkit`) und die Minecraft-Version des laufenden Servers (automatisch, kein Eintrag nötig), nur
    `versionTypes` (Standard `["release"]`). Prüfsumme: SHA-512 aus der Modrinth-API.
  - `repo` + `asset` – GitHub `owner/name` und Dateimuster der Jar im Release, z. B. `Example-*.jar`
    (`github`). Installierbar nur mit `SHA256SUMS.txt` im Release, sonst nur Hinweis. Private Repos gehen
    mit einem GitHub-Token (siehe [`updater.secrets`](#updatersecrets)).
  - `url` – direkter https-Link auf die Jar (`url`). Bei jeder Prüfung lädt der Updater die Jar und liest
    die Version aus `paper-plugin.yml`/`plugin.yml`; schickt der Server `ETag`/`Last-Modified`, wird sie
    nur nach einer Änderung neu geladen. Keine Zugangsdaten in den Link schreiben (`user:pass@` wird
    abgelehnt, auch keine Tokens im `?…`-Teil – der Link kann im Log stehen), dafür gibt es `useSecret`.
    - `checksum` – SHA-256 oder SHA-512 der Jar (hex), oder
    - `checksumUrl` – https-Link auf eine Datei mit dem Hash (nur der Hash oder `sha256sum`-Zeilen mit
      Dateinamen). Passt der Download nicht, schlägt die Prüfung fehl.
    - `requireChecksum` (siehe oben) – ohne `checksum`/`checksumUrl` nur Hinweis; mit `false` muss die
      installierte Datei die bei der Prüfung geladene sein (deren SHA-256).
  - `useSecret` + `secretKey` – mit einem Geheimnis aus [`updater.secrets`](#updatersecrets) anmelden (für
    `github`, `modrinth`, `url`): `"useSecret": true, "secretKey": "github-privat"`. Ohne `useSecret`
    (Standard `false`) wird anonym gefragt; `secretKey` darf stehen bleiben, um ihn später wieder
    einzuschalten. Fehlt das Geheimnis, ist es leer oder gehört es zu einem anderen Dienst/Host, wird der
    Eintrag übersprungen (Warnung im Log).
- `resourcePack` – das CyberEnte Resource Pack (Releases im Repo `repo`, gleiche Hauptversion wie
  CyberEnte, mit `majorUpdates` auch höher); `notify: false` schaltet Java und Bedrock ab (auch kein Senden beim
  Join).
  - `preReleases` – Arten der Pack-Vorabversionen wie bei den Einträgen (Standard `[]`); gilt für Java und
    Bedrock (beide kommen aus demselben Release). Eine unbekannte Art: Warnung, nur stabile Releases. Das Pack
    braucht immer seine Prüfsummen (SHA-1 für den Java-Client, `SHA256SUMS.txt` für Bedrock).
  - `java` – das Java-Pack:
    - `enabled` – installieren und Java-Spielern beim Join schicken; `false` z. B., wenn das Pack über
      `server.properties` kommt (Standard `true`).
    - `autoUpdate` – neues Java-Pack ohne Befehl aktivieren (Standard `true`); Spieler bekommen es beim
      nächsten Join.
    - `required` – Java-Spieler müssen das Pack annehmen, sonst trennt der Client die Verbindung
      (Standard `false`).
    - `prompt` – die Abfrage im Client vor dem Download, MiniMessage, ein Eintrag pro Zeile. Standard:
      „CyberEnte – Resource Pack / Texturen für Autos, Flaggen, Brot und Cola. / Bitte annehmen, sonst
      sehen einige Dinge falsch aus.“ Leer = Standard. Änderung braucht einen Neustart.
  - `bedrock` – Bedrock-Pack und Mappings für Geyser:
    - `enabled` – installieren (Standard `true`).
    - `autoUpdate` – neue Bedrock-Dateien ohne Befehl installieren (Standard `true`); aktiv nach dem Neustart.
    - `geyserFolder` – Geysers Ordner (Standard `plugins/Geyser-Spigot`). Fehlt er, wird Bedrock übersprungen.
- `server` – die Server-Software (Paper oder Folia), **nur per Befehl** (`/cyberente update server …`, siehe
  [unten](#server-software-paperfolia)):
  - `preReleases` – Kanäle der PaperMC-Download-API, die zusätzlich zu `STABLE`/`RECOMMENDED` angeboten werden:
    `beta`, `alpha`, `any` (beide); Standard `[]` = nur stabile Builds. `rc` und `snapshot` gibt es dort nicht (ohne
    Wirkung); eine unbekannte Art: Warnung, nur stabile Builds. Pre-Release-Versionen von Minecraft (`26.4-rc-1`)
    erscheinen nur mit `alpha`. Im Spiel: `/cyberente update prereleases server beta,alpha|none` (gilt ab dem
    nächsten Befehl; `prereleases all` ändert `server` nicht).

Ablauf Plugins: GitHub-API `api.github.com/repos/<repo>/releases` bzw. Modrinth-API
`api.modrinth.com/v2/project/<slug>/version` (HTTPS, ohne Token, User-Agent `CyberEnte-Updater (+https://github.com/keksgauner/minecraft-cyberente)`).
Entwürfe werden übersprungen, Pre-Releases und Tags mit Suffix (`v3.2.0-SNAPSHOT`) ebenso, außer ihre Art steht
in `preReleases`. Eine neue Hauptversion wird installiert (Standard `majorUpdates: true`), mit
`majorUpdates: false` nur gemeldet; ist die installierte Version nicht lesbar, gibt es
nur einen Hinweis. Die Jar wird in `plugins/update/` (Ordner aus `bukkit.yml`, `settings.update-folder`)
unter dem Namen der laufenden Jar abgelegt, erst nachdem ihre Prüfsumme passt (mit `requireChecksum: false` auch
ohne); Paper tauscht sie beim
nächsten Start aus. Die alte Jar wird vorher nach `plugins/CyberEnte/backup/<name>-<version>.jar`
kopiert – zurück geht es, indem man diese Datei wieder in `plugins/` legt (aufgeräumt nach `backupRetentionDays`,
die jüngste Kopie bleibt). Der Server startet nur mit
`autoRestart.emptyServer`/`countdown` von selbst neu; OPs bekommen bis zum Neustart bei jedem Join einen Hinweis.

Ablauf Resource Pack (`/cyberente update install resourcepack`):

- **Java:** Das Zip wird einmal geladen und gegen die SHA-1 aus der Release-Beschreibung (und SHA-256
  aus `SHA256SUMS.txt`, falls vorhanden) geprüft. Passt sie, merkt sich das Plugin Link, SHA-1 und
  Version in `updater-lock.json` und schickt das Pack ab dem nächsten Join (ohne Neustart). Passt sie
  nicht, bleibt das alte Pack aktiv. Durch die neue SHA-1 lädt der Client das Pack neu.
  Als **neu** gilt ein Release mit höherer Version **oder** mit gleicher Version und anderer SHA-1 für das
  Java-Zip (Datei im Release neu hochgeladen). Die Liste (`/cyberente update list`) zeigt aktive und veröffentlichte SHA-1.
- **Bedrock:** `CyberEnte-ResourcePack-Bedrock.mcpack` kommt nach `<geyserFolder>/packs/`,
  `geyser_mappings.json` nach `<bedrock.geyserFolder>/custom_mappings/` (alte Dateien vorher nach `backup/`).
  Nur mit `SHA256SUMS.txt` im Release, sonst nur ein Hinweis. Geyser lädt sie nach dem Neustart; die
  installierte Version liest das Plugin aus `manifest.json` im `.mcpack`.
- `server.properties` bleibt unverändert. Ist dort `resource-pack` gesetzt und `java.enabled` an, warnt
  das Log beim Start (Spieler bekämen zwei Packs) – dann `resource-pack` leeren oder `java.enabled` auf `false`.

### Server-Software (Paper/Folia)

`/cyberente update server` (Permission `cyberente.update.server`, dazu `cyberente.update`; nur mit eingeschaltetem
Updater) aktualisiert die Server-Jar **nur per Befehl** – nie beim Start, nicht nach `check` oder im Intervall, kein
automatischer Neustart (ADR-034).

- **Erkennung:** Plattform, Minecraft-Version und Build über die Server-API (`ServerBuildInfo`): Paper
  (`papermc:paper`) oder Folia (`papermc:folia`); andere (Purpur, Canvas …) werden nicht unterstützt.
- **Quelle:** PaperMC-Download-API Fill v3 (`fill.papermc.io/v3/projects/<paper|folia>`, Builds je Version unter
  `…/versions/<version>/builds`) mit Kanal und SHA-256 je Build; geladen wird `downloads."server:default"`. Ohne
  SHA-256 wird ein Build nicht angeboten (anders als bei Plugins gibt es kein `requireChecksum: false`).
- **Prüfen** (`/cyberente update server` bzw. `… server check`): neuester Build der laufenden Minecraft-Version im
  erlaubten Kanal (anklickbar, wenn er neuer ist) und bis zu fünf neuere Minecraft-Versionen mit ihrem neuesten Build
  (anklickbar; ohne Build im Kanal: „nur experimentelle Builds“). Installiert wird dabei nichts.
- **Patch** (`/cyberente update server install`): neuester Build der laufenden Version.
- **Neue Minecraft-Version** (`/cyberente update server install <version>`): erst ein deutlicher Hinweis (Welten
  werden umgewandelt, Backup, Plugins prüfen) mit Klick auf `… install <version> confirm`; erst dann wird
  installiert. Ältere Versionen (auch Release-Kandidaten vor der laufenden) werden abgelehnt.
- **Installation:** Die laufende Jar ist die, mit der der Server gestartet wurde (Paperclip-Launcher, z. B.
  `java -jar server.jar`): gefunden über die Klasse `io.papermc.paperclip.Main` bzw. den Klassenpfad, nur wenn ihr
  Manifest Paperclip nennt. Der Build wird neben ihr als `<name>.new` geladen und gegen die SHA-256 geprüft, die alte
  Jar nach `plugins/CyberEnte/backup/<paper|folia>-<version>-<build>.jar` kopiert (aufgeräumt nach
  `backupRetentionDays`, die jüngste bleibt) und die neue **unter demselben Namen** atomar umbenannt – das
  Startskript bleibt gleich. Die laufende JVM arbeitet mit der alten Datei weiter; die neue wirkt nach dem nächsten
  Neustart (OPs bekommen bis dahin beim Join einen Hinweis; `/cyberente restart` startet neu). Paperclip entpackt
  beim Start die neue Version nach `versions/` und `libraries/`.
- **Zurück:** Server stoppen, die Kopie aus `backup/` unter dem Namen der Server-Jar zurücklegen. Nach einem Wechsel
  der Minecraft-Version geht das nur mit dem Welt-Backup.
- **Nicht gefunden / gesperrt:** Läuft der Server nicht über Paperclip (eigener Launcher, Start aus `versions/`),
  gibt es nur einen Hinweis mit Download-Link. Lässt sich die laufende Jar nicht ersetzen (Windows sperrt sie), bleibt
  die geprüfte Datei als `<name>.new` liegen: Server stoppen, alte Jar durch sie ersetzen, starten.
- **`/cyberente update info server`:** Plattform, Jar, Kanal (mit `cyberente.update.manage` anklickbar), Stand der
  letzten Prüfung (keine neue Abfrage), wartende Installation, Backups.

## `updater.secrets`

Geheimnisse (Tokens) für den Updater, getrennt von `updater.json` – die kann man so ohne Geheimnisse
weitergeben. Inhalt im JSON-Format. Bis ADR-030 hieß die Datei `secrets.json`: Eine vorhandene `secrets.json` wird
beim Plugin-Start (auch bei ausgeschaltetem Updater) unverändert in `updater.secrets` umbenannt (Log-Zeile
„Renamed secrets.json to updater.secrets“), danach wie bisher auf `rw-------` gesetzt. Gibt es schon beide, gilt
`updater.secrets` und das Log bittet, `secrets.json` zu löschen. Nur gelesen, wenn der Updater an ist; beim ersten Start mit je einer leeren **Vorlage** pro
Dienst angelegt und beim Laden auf „nur Besitzer“ (`rw-------`) gesetzt. Ein Geheimnis mit leerem `token`
wird ignoriert (die Vorlagen tun also nichts); im Log stehen nur die Schlüssel, nie die Werte. Änderungen
brauchen einen Neustart.

So sieht die neue Datei aus:

```json
{
  "secrets": {
    "vorlage-github": { "service": "github", "token": "" },
    "vorlage-modrinth": { "service": "modrinth", "token": "" },
    "vorlage-url": { "service": "url", "token": "", "host": "", "header": "Authorization", "scheme": "Bearer" }
  }
}
```

Ein Geheimnis hinzufügen: Vorlage kopieren, eigenen Schlüssel geben, `token` (bei `url` auch `host`)
eintragen und im Eintrag in `updater.json` mit `useSecret` + `secretKey` verwenden. Beispiel:

```json
{
  "secrets": {
    "github-privat": { "service": "github", "token": "github_pat_…" },
    "meineseite": { "service": "url", "token": "…", "host": "downloads.example.org" }
  }
}
```

```json
{ "plugin": "MeinPlugin", "source": "github", "repo": "keksgauner/mein-plugin", "asset": "MeinPlugin-*.jar",
  "useSecret": true, "secretKey": "github-privat" }
```

- Schlüssel: Buchstaben, Ziffern, `_`, `-` (max. 32).
- `service` – `github` (Header `Authorization: Bearer …` nur an `api.github.com`; private Repos werden dann
  über die API geladen, mehr Anfragen pro Stunde), `modrinth` (nur an `api.modrinth.com`) oder `url`.
- Für `url`: `host` (Pflicht, ohne `https://`) – nur dorthin geht der Token; `header` (Standard
  `Authorization`) und `scheme` (Standard `Bearer`, `""` = nur der Token, z. B. für `"header": "X-Api-Key"`).
- Ein Token geht nie an einen anderen Host, auch nicht bei einer Weiterleitung (GitHub leitet Downloads auf
  einen Speicher-Host um – der bekommt keinen Token).
- GitHub: am besten ein Fine-grained Token nur für die nötigen Repos mit „Contents: read-only“.
- Das Resource Pack und `geysermc` nutzen keine Geheimnisse (öffentlich).

## `updater-lock.json`

Bis 3.2.0 `updater-state.json`; eine alte Datei wird beim Start umbenannt (Log-Zeile). Gibt es beide, gilt
`updater-lock.json` und das Log warnt – die alte kann dann gelöscht werden. Vom Plugin geschrieben, nicht von Hand
ändern: das aktive Java-Pack (`resourcePack.url`, `sha1`,
`version`), damit es nach einem Neustart ohne Anfrage an GitHub gesendet wird, und `lastCheck` (Zeit der
letzten Update-Prüfung, ISO-8601 in UTC). Es ist kein Versions-Cache: installierte Versionen kommen von den
Plugins selbst, die neuesten nur per Anfrage. Löschen = kein Pack, bis es wieder per
`/cyberente update install resourcepack` aktiviert wird, und die nächste Prüfung gleich beim Start.

## `flags.json`

Eigene Flaggen-Entwürfe. Mitgeliefert sind die 27 EU-Staaten (`be`, `bg`, `cy`, `cz`, `de`, `dk`, `ee`, `es`, `fi`, `fr`, `gr`, `hr`, `hu`, `ie`, `it`, `lt`, `lu`, `lv`, `mt`, `nl`, `at`, `pl`, `pt`, `ro`, `se`, `si`, `sk`), dazu `ch` und `regenbogen` (Liste im Spiel: `/flag designs`); Einträge in `plugins/CyberEnte/flags.json` ergänzen sie bzw. ersetzen einen mitgelieferten Entwurf mit derselben ID. Zwei Formen:

```json
{
  "fr": {
    "name": "Frankreich",
    "stripes": { "direction": "vertical", "colors": ["blue_concrete", "white_concrete", "red_concrete"] },
    "width": 15, "height": 10,
    "banner": { "base": "white", "patterns": [["stripe_left", "blue"], ["stripe_right", "red"]] }
  },
  "ch": {
    "name": "Schweiz",
    "palette": { "R": "red_concrete", "W": "white_concrete" },
    "rows": ["RRRRRRRRRR", "RRRRWWRRRR", "…"],
    "banner": { "base": "red", "patterns": [["straight_cross", "white"], ["border", "red"]] }
  }
}
```

- `stripes` (Richtung `horizontal` oder `vertical`) für Streifenflaggen, `palette` + `rows` (eine Zeile pro Pixelreihe, oben zuerst) für alles andere.
- Farben sind Block-Materialien (Beton, Wolle, Terrakotta …).
- `banner` ist Pflicht: so sieht das Flaggen-Item aus, und Bedrock-Spieler sehen dieses Banner statt der Flagge. Muster als `[muster, farbe]`, unterste Ebene zuerst.
- Fehlerhafte Entwürfe werden mit einer Warnung im Log übersprungen. Wird ein Entwurf entfernt, bleiben gesetzte Flaggen in der Datenbank, werden aber nicht mehr angezeigt.

Zusätzlich legt das Plugin Daten-Dateien an (Death-Skulls unter `deathskulls/`, Inventare unter `inventory/`). Diese müssen nicht bearbeitet werden.

### Inventare der Welt-Gruppen

Sie liegen in der Tabelle `group_inventories`, je Spieler und Gruppe eine Zeile. Im Ordner `inventory/`:

| Datei | Bedeutung |
|---|---|
| `journal/<uuid>.<version>.<gruppe>.json` | noch nicht in der Datenbank; wird beim nächsten Join nachgeholt. **Nie löschen** |
| `conflicts/…` | Kopien, die durch neuere Items ersetzt wurden; nur zum Nachsehen |
| `<gruppe>_<uuid>.json.imported` | alte Datei, schon übernommen |
| `database-used` | die Datenbank wurde benutzt: antwortet sie nicht, wartet der Wechsel. Ohne diese Datei gelten nur die lokalen Dateien, ein Server ohne Datenbank wechselt also weiter |

- **Datenbank weg:** Schon geladene Spieler wechseln normal. Sonst behält der Spieler seine Items, sie sind gesperrt, und
  der Wechsel folgt, sobald die Daten da sind (neuer Versuch alle 30 s).
- **Beschädigte Daten** werden nie überschrieben: Datei oder Zeile reparieren, dann muss der Spieler neu beitreten.
- **Gruppe `?unknown`:** Items eines Spielers, dessen letzte Welt beim ersten Join nach dem Update fehlte (Warnung im
  Log). Solange er offline ist, kann man `groupName` auf die richtige Gruppe ändern, wenn es dort noch keine Zeile gibt.
- **Sicherungen:** Datenbank, Spielerdateien der Hauptwelt und `inventory/` immer zusammen sichern und zurückspielen.

## `death-messages.json`

Eigene Todesnachrichten. Eine Kategorie hier ersetzt die mitgelieferte, `mode` gilt für alle:

```json
{
  "mode": "append",
  "messages": {
    "fall": ["{player} hat die Schwerkraft unterschätzt."],
    "mob": ["{player} hat gegen {killer} den Kürzeren gezogen."]
  }
}
```

- `mode`: `append` (Spruch in Grau unter der Vanilla-Meldung, Standard) oder `replace` (nur der Spruch).
- Kategorien: `fall`, `lava`, `fire`, `drown`, `explosion`, `mob`, `player`, `void`, `starve`, `suffocate`, `freeze`, `space` (Mond/Mars), `generic`.
- Platzhalter: `{player}`, `{killer}` (Mob oder Spieler), `{world}`. MiniMessage-Farben sind erlaubt.
- Änderungen brauchen einen Neustart.

## `messages.json`

Alle Texte, die Spieler sehen: Chat-Meldungen (auch Hinweise in Rot), Actionbar (Tacho), BossBar
(Tag/Nacht), Join/Leave, Chat-Format, Item-Namen und Lore, Inventar-Titel, Beschreibungen und
Nutzung der Befehle. Nur Log-Ausgaben stehen im Code.

```json
{
  "home.saved": "<green>Home <yellow>{0}</yellow> gespeichert.</green>",
  "home.usage": ["<red>Nutzung:</red> <green>/home \\<name></green>", "…"]
}
```

- Beim Start wird die mitgelieferte Datei gelesen und mit `plugins/CyberEnte/messages.json`
  überschrieben. Fehlende Schlüssel schreibt das Plugin dort hinein (neue Texte nach einem Update
  erscheinen so zum Anpassen); unbekannte Schlüssel werden ignoriert (Log-Warnung). Ist die Datei
  kaputt, bleibt sie unverändert und es gelten die mitgelieferten Texte.
- Werte sind MiniMessage, eine Liste ergibt mehrere Zeilen. `{0}`, `{1}` … sind Platzhalter und werden
  nie als MiniMessage gelesen. Spitze Klammern als Text mit `\\<` schreiben.
- `command.<name>.usage` ist reiner Text (Hover in `/cyberente help`).
- Änderungen brauchen einen Neustart.

Die Hilfe-Themen (`/cyberente help <thema>`) stehen in `help.json` in der Jar (`src/main/resources/storage/`) – keine Config,
Änderungen gehören ins Repo (dazu `docs/help.md`).

## Datapack `cyberente-menu`

Das Plugin schreibt beim Start ein kleines Datapack nach `<hauptwelt>/datapacks/cyberente-menu/` (Hauptwelt = Level-Ordner des Servers, `Server#getLevelDirectory`).
Es trägt einen Dialog in die Quick Actions ein (`minecraft:quick_actions`): Java-Spieler öffnen ihn
mit der Quick-Actions-Taste (Optionen → Steuerung → Tastenbelegung), Bedrock-Spieler mit
`/geyser quickactions`. Sein Knopf „Menü öffnen“ öffnet `/menu`.

- Texte kommen aus `messages.json` (`menu.quick.*`). Weichen die Dateien ab (neu, Texte geändert),
  schreibt das Plugin sie neu und meldet es im Log. Datapacks lädt der Server beim Start: Ein neues
  oder geändertes Pack wirkt erst **nach dem nächsten Neustart**.
- Abschalten: `/datapack disable "file/cyberente-menu"`. Das Plugin schreibt die Dateien weiter,
  das Pack bleibt aber deaktiviert.

## Eigene Welten in der `bukkit.yml`

Wenn eine eigene (Custom) Welt verwendet wird, muss die `bukkit.yml` entsprechend angepasst werden.
Füge am Ende der Datei folgenden Abschnitt hinzu:

```yaml
worlds:
  <name>:
    generator: CyberEnte:MOON
```

Ersetze `<name>` durch den Namen der Welt und `MOON` durch den gewünschten Generator (`MOON`, `MARS`, `LUCKY_BLOCK`, `TEST`). Unbekannte IDs werden mit einer Warnung ignoriert (Standard-Generator).
