# ✅ TODO – CyberEnte Plugin

> Reihenfolge, Pläne und Stand: [docs/next-steps.md](docs/next-steps.md) · Fertige Funktionen:
> [docs/features.md](docs/features.md) · Bekannte Probleme: [docs/findings.md](docs/findings.md)

## 🧪 Testen (Version 3.0.0)

- [ ] Restliche Punkte der Checkliste „Noch zu testen“ in der Beschreibung von PR #10
- [ ] Befehle über Brigadier: Tab-Vervollständigung auf Java, Auswahllisten auf Bedrock (Geyser)
- [ ] Bedrock mit Resource Pack v3.0.2: Fahrer im Auto sichtbar, Flaggen hell genug (Farbstoff-Farben, leichtes Eigenleuchten – nachts nicht zu grell?), Flaggen-Modell wehend (Mast, Säule, Wand, `4x2`)
- [ ] Farbige Schilder erneut bearbeiten (Fake-Update + `openSign`), auch auf Bedrock
- [ ] Paper, Folia, Canvas und gegen MariaDB
- [ ] Auto-Updater live: `/cyberente update` (Konsole und OP), Download in `plugins/update/` und Tausch durch Paper beim Neustart (auch für das Paper-Plugin und Extended), Backup in `plugins/CyberEnte/backup/`, Join-Hinweis; erstes Release mit `SHA256SUMS.txt` nötig (Branch `feat/auto-updater`)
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
- [ ] **Updater-Signatur** – Jar in der Release-CI signieren und vor dem Ablegen prüfen; die Prüfsumme liegt im selben Release (ADR-025)
- [ ] **Mindest-Version von Extended** – das Plugin kennt keine; bei Bedarf in `paper-plugin.yml`/beim Start prüfen, der Updater hält beide nur in derselben Hauptversion
