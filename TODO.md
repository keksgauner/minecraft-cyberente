# ✅ TODO – CyberEnte Plugin

> Reihenfolge, Pläne und Stand: [docs/next-steps.md](docs/next-steps.md) · Fertige Funktionen:
> [docs/features.md](docs/features.md) · Bekannte Probleme: [docs/findings.md](docs/findings.md)

## 🧪 Testen (Version 3.0.0)

- [ ] Restliche Punkte der Checkliste „Noch zu testen“ in der Beschreibung von PR #10
- [ ] Befehle über Brigadier: Tab-Vervollständigung auf Java, Auswahllisten auf Bedrock (Geyser)
- [ ] Bedrock mit Resource Pack v3.0.2: Fahrer im Auto sichtbar, Flaggen hell genug (Farbstoff-Farben, leichtes Eigenleuchten – nachts nicht zu grell?), Flaggen-Modell wehend (Mast, Säule, Wand, `4x2`)
- [ ] Farbige Schilder erneut bearbeiten (Fake-Update + `openSign`), auch auf Bedrock
- [ ] Paper, Folia, Canvas und gegen MariaDB
- [ ] Schnellmenü `/menu` auf Java und Bedrock, Quick Actions nach Neustart, Menü-Item – [quick-menu.md](docs/concepts/quick-menu.md#noch-zu-prüfen-live)

## 🐣 Features

- [ ] **Zufallsrezepte-Welt** – Plan in [next-steps.md](docs/next-steps.md#plan-zufallsrezepte-welt), Konzept: [random-recipes.md](docs/concepts/random-recipes.md)
- [ ] **Flaggen Phase 3** – Wind-Richtung pro Welt, evtl. Rezept für das Flaggen-Item
- [ ] **Auto, Java** – Item-Model auf einem `ItemDisplay` statt 16 Block-Displays (Modell ist im Pack)
- [ ] **New Dimensions** – weitere Planeten-Welten wie Mond und Mars
- [ ] **InfoWorld** – Hub-Welt mit Infos, zurückgestellt – Konzept: [info-world.md](docs/concepts/info-world.md)

## 🧹 Technik

- [ ] **Connection-Pool** für Hibernate – Sache von CyberEnte-Extended
