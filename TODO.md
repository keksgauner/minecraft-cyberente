# ✅ TODO – CyberEnte Plugin

> Reihenfolge, Pläne und Stand: [docs/next-steps.md](docs/next-steps.md) · Fertige Funktionen:
> [docs/features.md](docs/features.md) · Bekannte Probleme: [docs/findings.md](docs/findings.md)

## 🐣 Features

- [ ] **Sitzen nur auf normalen Treppen** – `StairSittingListener`: nur Stufen mit `Bisected.Half.BOTTOM` (Sitzfläche oben),
  umgedrehte Treppen (`TOP`, „nach unten zeigend“) nicht; Test + Hilfe-Text `sit` anpassen (User, 2026-12-13)
- [ ] **Zufallsrezepte-Welt** – Plan in [next-steps.md](docs/next-steps.md#plan-zufallsrezepte-welt), Konzept: [random-recipes.md](docs/concepts/random-recipes.md)
- [ ] **Flaggen Phase 3** – Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item
- [ ] **Auto, Java** – Item-Model auf einem `ItemDisplay` statt 16 Block-Displays (Modell ist im Pack)
- [ ] **New Dimensions** – weitere Planeten-Welten wie Mond und Mars
- [ ] **InfoWorld** – Hub-Welt mit Infos, zurückgestellt – Konzept: [info-world.md](docs/concepts/info-world.md)

## 🧹 Technik

- [ ] **Connection-Pool** für Hibernate – Sache von CyberEnte-Extended
- [ ] **Updater-Signatur** – Jar (und Pack) in der Release-CI signieren und vor dem Ablegen prüfen; die Prüfsumme liegt im selben Release (ADR-025/026), offen
- [ ] **Pack-Release mit `SHA256SUMS.txt`** – Release-Workflow im Resource-Pack-Repo hängt die Datei ab dem nächsten Release an; erst dann installiert der Updater die Bedrock-Dateien (ADR-026)
- [ ] **Mindest-Version von Extended** – das Plugin kennt keine; bei Bedarf in `paper-plugin.yml`/beim Start prüfen, der Updater hält beide nur in derselben Hauptversion
