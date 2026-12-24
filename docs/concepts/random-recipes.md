# Konzept: Zufallsrezepte-Welt

Status: **umgesetzt** (Phase 1 + 3, ADR-045), Shift-Klick (Phase 2) offen. Im Spiel noch nicht getestet.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Ziel

In einer eigenen Welt liefert jedes Rezept ein anderes Ergebnis: Werkbank-Planken ergeben
vielleicht eine Angel, die Angel einen Kuchen. Spieler müssen herausfinden, was wozu wird.

## Grundidee: feste Vertauschung pro Welt

- Alle Ergebnisse aller Rezepte bilden einen **Pool** (beim Start über
  `Bukkit.recipeIterator()` gesammelt, inkl. der eigenen Rezepte wie `BreadRecipe`).
- Daraus wird eine **Permutation** gebildet: jedes Ergebnis-Item wird genau einem anderen
  Item aus dem Pool zugeordnet. Seed = Welt-Seed (oder ein eigener Seed in der Config).
- Weil nur Items aus dem Pool vorkommen, entstehen **keine OP-Items** (Befehlsblöcke,
  Spawn-Eier, Grundgestein …) – alles war vorher schon craftbar.
- Fest statt bei jedem Craften neu zufällig: Spieler können sich Rezepte merken, und man
  kann nicht so lange neu craften, bis Diamanten herauskommen.
- Die Anzahl bleibt die des Original-Rezepts, begrenzt auf die maximale Stapelgröße des
  neuen Items.

## Umsetzung

### Zuordnung

`recipes/RandomRecipeMapping`: `Map<Material, Material>`; eigene Items wie das halbe Brot zählen über ihr
Material. Wird pro Zufallswelt beim ersten Craften berechnet –
reine Logik, gut per Unit-Test prüfbar (Bijektion, deterministisch bei gleichem Seed).

### Werkbank und Crafter

- `PrepareItemCraftEvent`: Ist die Welt eine Zufallswelt und gibt es ein Ergebnis, wird
  `inventory.setResult(mapped)` gesetzt → der Spieler sieht das neue Ergebnis.
- `CraftItemEvent`: Entdeckung merken. **Shift-Klick** (Massen-Craften)
  berechnet Vanilla das Rezept neu und würde das Original liefern → in Zufallswelten
  Shift-Klick abbrechen und mit Hinweis ablehnen (Phase 1); später selbst nachbauen.
- `CrafterCraftEvent` (Crafter-Block): Ergebnis ebenso ersetzen.
- **Sonderrezepte** (`ComplexRecipe`) bleiben normal: Ihr Ergebnis übernimmt Daten der Zutaten (Shulkerkiste mit
  Inhalt färben, Werkzeug reparieren, Karten kopieren, Feuerwerk, Trankpfeile), die sonst verloren gingen.
- Folia: Inventar-Events kommen im Thread des Spielers bzw. der Region des Blocks –
  kein Scheduler nötig.

### Weitere Rezeptarten (zurückgestellt)

| Station | Event |
|---|---|
| Ofen, Räucherofen, Schmelzofen | `FurnaceSmeltEvent#setResult` |
| Steinsäge | `PlayerStonecutterRecipeSelectEvent` / Ergebnis-Slot |
| Schmiedetisch | `PrepareSmithingEvent#setResult` |

Vorerst **nicht** eingeplant (Entscheidung) – nur als Notiz, falls es später gewünscht ist.
Lagerfeuer, Brauen, Amboss bleiben normal.

### Welt-Kennzeichnung

`worlds.json`, in der vorhandenen Welt-Definition:

```json
"worlds": {
  "chaos": { "generator": null, "environment": "NORMAL", "randomRecipes": true, "recipeSeed": 1234 }
}
```

`StorageObject.Worlds` bekommt `randomRecipes` (Standard `false`) und optional
`recipeSeed`. Auf Folia muss die Welt über die `bukkit.yml` existieren.

### Welt-Gruppe – wichtig

Die Zufallswelt **muss eine eigene Welt-Gruppe** haben (`worldGroups`), sonst kann man
billige Items in wertvolle verwandeln und mitnehmen. `WorldChangeListener` trennt die
Inventare bereits pro Gruppe. Beim Laden prüfen und warnen, wenn eine Zufallswelt in der
Gruppe `default` liegt oder die Gruppe mit einer normalen Welt teilt.

Endertruhe und Portale umgehen die Trennung und sind in Zufallswelten gesperrt: Die Endertruhe ist überall dieselbe,
Portale führen in den normalen Nether bzw. ins End (auch für Items, Loren und Mobs).

### Rezeptbuch

Das Rezeptbuch des Clients zeigt die Original-Ergebnisse – das lässt sich pro Welt nicht
ändern. Das ist Teil des Spiels (man muss es ausprobieren). Optional:

- **Entdeckt-Liste:** Jede neue Zuordnung, die ein Spieler craftet, wird gemerkt
  (PDC des Spielers); `/recipes` zeigt die eigenen Entdeckungen.
- Ausbau: Entdeckungen für alle teilen.

## Befehle und Rechte

| Befehl | Wirkung | Permission |
|---|---|---|
| `/recipes` | eigene Entdeckungen in der Zufallswelt | `cyberente.recipes` (`true`) |
| `/recipes reshuffle <welt> [seed]` | einschalten, neue Zuordnung | `cyberente.recipes.admin` (`op`) |
| `/recipes disable <welt>` | normale Rezepte | `cyberente.recipes.admin` (`op`) |

## Phasen

1. Neue Welt `chaos` mit eigener Welt-Gruppe, Werkbank + Crafter, feste Zuordnung,
   Shift-Klick blockiert, Welt-Gruppen-Prüfung.
2. Shift-Klick sauber nachgebaut.
3. Entdeckt-Liste und `/recipes`.

## Entscheidungen

- Eine **neue, eigene Welt** (Arbeitsname `chaos`) mit eigener Welt-Gruppe.
- Ofen, Steinsäge und Schmiedetisch sind **zurückgestellt**.
- Die Zuordnung bleibt **fest**; OPs können per `/recipes reshuffle` neu mischen.

## Testen

- Normale Welt unverändert; Zufallswelt: Werkbank, 2×2-Inventar, Crafter.
- Shift-Klick, Ziehen mit Maus, volle Inventare.
- Wechsel zwischen Welten: Items bleiben in der eigenen Gruppe.
- Paper und Folia.
