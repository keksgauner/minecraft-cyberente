# ✅ TODO – CyberEnte Plugin

> Reihenfolge, Pläne und Stand: [docs/next-steps.md](docs/next-steps.md) · Fertige Funktionen:
> [docs/features.md](docs/features.md) · Bekannte Probleme: [docs/findings.md](docs/findings.md)

## 🧪 Testen (Version 3.0.0)

- [ ] Restliche Punkte der Checkliste „Noch zu testen“ in der Beschreibung von PR #10
- [ ] Befehle über Brigadier: Tab-Vervollständigung auf Java, Auswahllisten auf Bedrock (Geyser)
- [ ] Bedrock mit Resource Pack v3.0.2: Fahrer im Auto sichtbar, Flaggen hell genug (Farbstoff-Farben, leichtes Eigenleuchten – nachts nicht zu grell?), Flaggen-Modell wehend (Mast, Säule, Wand, `4x2`)
- [ ] Farbige Schilder erneut bearbeiten (Fake-Update + `openSign`), auch auf Bedrock
- [ ] Paper, Folia, Canvas und gegen MariaDB
- [ ] Updater live (3.2.0): Standard `enabled: false` → nichts geprüft, kein Pack gesendet, `/cyberente update` meldet „aus“; nach Einschalten: Prüfung beim Start (Konsolen-Hinweis), danach alle `checkIntervalMinutes` (nur geänderte Versionen gemeldet, `0` = keine regelmäßige Prüfung; zum Testen z. B. `5`), `checkOnStart: false` = nicht beim Start, mit `0` zusammen nur per Befehl; `notify: false` = nur Konsole (kein Join-/Neustart-Hinweis für OPs); Neustart kurz nach einer Prüfung prüft nicht sofort (`lastCheck` in `updater-state.json`, Log „next check in … min“); Gruppe `cyberente` (Eintrag löschen = nicht aktualisiert); `autoUpdate` am Eintrag (seit ADR-030 Standard aus; `autoUpdate: true` installiert Plugins und Pack ohne Befehl, `resourcePack.java.autoUpdate: false` installiert nur Bedrock automatisch, Plugin mit `autoUpdate: true` → Neustart-Hinweis, `enabled: false` = Eintrag ignoriert; `fileName` benennt die Jar um: neue Jar direkt in `plugins/`, alte entfernt, nach Neustart nur eine Jar), Meldung an Online-OPs; Übersicht zeigt Auto-Ziele und Intervall; alte `updater.json` mit `"java": "join"` wird als `*.broken-…` gesichert; Join-Hinweis für OPs (`notify` in `updater.json`), `/cyberente update` (Konsole und OP, Übersicht mit Quelle und Zustand), `/cyberente update install <ziel|all>` → Jar in `plugins/update/` und Tausch durch Paper beim Neustart (CyberEnte, Extended, ein Modrinth-Plugin wie ViaVersion), Backup in `plugins/CyberEnte/backup/`; Brigadier-Auswahl der Ziele auf Java und Bedrock; `updater` verschwindet aus `storage.json`, `updater.json` wird angelegt
- [ ] Modrinth live: Loader-/MC-Version-Filter (`26.2`) liefert für ViaVersion, ViaBackwards, ViaRewind, InteractionVisualizer, NBTAPI, Plan, BlueMap die richtige Datei (BlueMap: `-paper`), Versionsvergleich mit den echten Plugin-Versionen (Plan `5.9 build …`, InteractionVisualizer `2026.x.y.0`), Geyser nur als Hinweis, Floodgate nur Link
- [ ] Geheimnisse live (ADR-028/030): vorhandene `secrets.json` wird beim Start in `updater.secrets` umbenannt (Log, Rechte bleiben `rw-------`); `updater.secrets` entsteht mit drei leeren Vorlagen und `rw-------`; mit `useSecret` + `secretKey` ein privates GitHub-Repo prüfen und installieren (Download über die API, Token nicht an den Speicher-Host); unbekannter `secretKey` → Warnung, Eintrag übersprungen; `useSecret: false` → anonym; Quelle `url` mit `checksumUrl` (Version aus `plugin.yml`, zweite Prüfung ohne Download bei gleichem ETag), ohne Prüfsumme nur Hinweis, mit `requireChecksum: false` installierbar
- [ ] Updater-Schalter und Auto-Neustart live (ADR-030): alte `updater.json` aus 3.2.0 wird auf `configVersion: 7` migriert (`countdownSeconds: 300` → `180`, `emptyDelaySeconds: 60` ergänzt) (`preReleases: true` → `["alpha","beta","rc","snapshot"]`, `false` → `[]`) (`enabled` der Einträge → `notify`; aus 2: `when: empty` → nur `emptyServer`, `when: countdown` → `emptyServer` + `countdown`; Log-Zeile), gesetzte Werte bleiben, fehlende Schalter stehen danach mit Standard (`true`) an jedem Eintrag; `updater-state.json` wird zu `updater-lock.json` umbenannt (beide vorhanden: Warnung, neue gilt); `/cyberente update enable|disable` wirkt ohne Neustart (Prüfung startet bzw. endet, Pack beim nächsten Join), `notify viaversion off`, `majorupdates all off` (neue Hauptversion nur gemeldet) bzw. an (neue Hauptversion installiert), `autoupdate all on`, `prereleases cyberente on` (Snapshot-Release wird angeboten), Antwort „schon so eingestellt“; ohne `cyberente.update.manage` verweigert; `autorestart empty on` → Neustart erst, wenn niemand online ist (10-s-Countdown), `autorestart countdown on` → Ansage mit `countdownSeconds` bei Spielern online, beide an → leer sofort, sonst Countdown; während `/worlds delete` wartet der Neustart („Der Neustart wartet …“); `/cyberente restart cancel` bricht Countdown und Warten ab; auf Paper und Folia
- [ ] Auto-Neustart-Puffer live (ADR-030): mit `emptyServer` startet der leere Server erst nach `emptyDelaySeconds` (60 s) neu (Log „restarting in 60 s unless a player joins“); wer in der Minute joint, bekommt mit `countdown` den 180-s-Countdown, sonst wird gewartet; während `/worlds generate` oder einer Installation wartet der Neustart
- [ ] Vorabversionen und Prüfsumme live (ADR-030): `/cyberente update prereleases cyberente beta,rc` → nur `-beta…`/`-rc…`-Tags werden angeboten, `-SNAPSHOT` nicht; `none` → nur stabil; Modrinth mit `alpha` zeigt Alpha-Versionen; Tab-Vorschläge der Arten auf Java, Auswahl auf Bedrock; ein GitHub-Eintrag ohne `SHA256SUMS.txt` mit `requireChecksum: false` wird installiert (SHA-256 im Log), mit `true` nur Hinweis
- [ ] GeyserMC live: Geyser und Floodgate über `geysermc` – laufender Build = kein Update, neuer Build wird erkannt (`2.12.2 (Build …)`), Installation mit SHA-256 der Spigot-Datei
- [ ] Resource Pack: eigener `resourcePack.java.prompt` erscheint im Client; gleiche Version mit neu hochgeladenem Java-Zip (andere SHA-1) wird als Update erkannt und neu geschickt
- [ ] Resource Pack live: `/cyberente update install resourcepack` → Java-Pack-Prompt beim Join (Text aus `messages.json`, `required` an/aus, Bedrock-Spieler bekommen keinen Java-Prompt), nach Neustart ohne API-Aufruf weiter gesendet (`updater-lock.json`), neue Version → Client lädt neu; Bedrock-Dateien erst ab einem Pack-Release mit `SHA256SUMS.txt` (vorher nur Hinweis), danach `packs/` + `custom_mappings/` mit Backup und Version aus `manifest.json`; Warnung bei `resource-pack` in `server.properties`
- [ ] Neustart: Hinweis mit Klick (schlägt `/cyberente restart` vor) bei jedem OP-Join nach einer Installation; `/cyberente restart` (30 s, eigene Sekunden, `cancel`), Ansagen; `restart.mode` `auto` mit/ohne `settings.restart-script` in `spigot.yml`, `restart`, `stop`; auf Paper und Folia (`Bukkit.restart()` auf Folia unklar)
- [ ] Schnellmenü `/menu` auf Java und Bedrock, Quick Actions nach Neustart, Menü-Item – [quick-menu.md](docs/concepts/quick-menu.md#noch-zu-prüfen-live)

## 🐣 Features

- [ ] **`/spawn` und `/setspawn`** – zum Spawn teleportieren bzw. den Spawnpunkt setzen (`/setspawn` nur OP); Folia: `teleportAsync`,
  Spawn über `ServerPlatform`/Welt-Spawn speichern; Permissions in `plugin.yml` + `docs/commands.md` (User, 2026-12-13)
- [ ] **Sitzen nur auf normalen Treppen** – `StairSittingListener`: nur Stufen mit `Bisected.Half.BOTTOM` (Sitzfläche oben),
  umgedrehte Treppen (`TOP`, „nach unten zeigend“) nicht; Test + Hilfe-Text `sit` anpassen (User, 2026-12-13)
- [ ] **Zufallsrezepte-Welt** – Plan in [next-steps.md](docs/next-steps.md#plan-zufallsrezepte-welt), Konzept: [random-recipes.md](docs/concepts/random-recipes.md)
- [ ] **Flagge tiefer hängen** – Flagge nicht nur ganz oben am Mast, sondern auch tiefer (z. B. Höhe wählbar / Halbmast);
  Anker-Höhe in `FlagData` + Bedrock-Modell (`BedrockFlagModel`) mitziehen, Konzept [flags.md](docs/concepts/flags.md) ergänzen (User, 2026-12-13)
- [ ] **Flaggen Phase 3** – Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item
- [ ] **Auto, Java** – Item-Model auf einem `ItemDisplay` statt 16 Block-Displays (Modell ist im Pack)
- [ ] **New Dimensions** – weitere Planeten-Welten wie Mond und Mars
- [ ] **InfoWorld** – Hub-Welt mit Infos, zurückgestellt – Konzept: [info-world.md](docs/concepts/info-world.md)

## 🧹 Technik

- [ ] **Connection-Pool** für Hibernate – Sache von CyberEnte-Extended
- [ ] **Updater-Signatur** – Jar (und Pack) in der Release-CI signieren und vor dem Ablegen prüfen; die Prüfsumme liegt im selben Release (ADR-025/026), offen
- [ ] **Pack-Release mit `SHA256SUMS.txt`** – Release-Workflow im Resource-Pack-Repo hängt die Datei ab dem nächsten Release an; erst dann installiert der Updater die Bedrock-Dateien (ADR-026)
- [ ] **Mindest-Version von Extended** – das Plugin kennt keine; bei Bedarf in `paper-plugin.yml`/beim Start prüfen, der Updater hält beide nur in derselben Hauptversion
