# Konzept: Todesnachrichten

Status: **umgesetzt**. TODO-Eintrag: „Todes Nachricht – zeigt beim Tod
des Spielers eine zufällige Beleidigung an“.
Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

## Ziel

Beim Tod erscheint statt (oder zusätzlich zu) der Vanilla-Meldung ein frecher, zufälliger
Spruch, passend zur Todesursache. Freundliches Necken, keine echten Beleidigungen.

## Ablauf

`PlayerDeathEvent` im neuen `DeathMessageListener` (nicht noch mehr in den
`DeathListener` packen – der steht schon auf der God-Class-Liste, N2):

1. Ursache bestimmen: `player.getLastDamageCause()` → `DamageType`/`DamageCause`,
   Mörder über `player.getKiller()` bzw. den Angreifer im `EntityDamageByEntityEvent`.
2. Passende Kategorie wählen, sonst `generic`.
3. Zufälligen Spruch ziehen – nicht denselben wie beim letzten Tod dieses Spielers
   (letzter Index pro Spieler in einer `ConcurrentHashMap`).
4. Mit `Message.text(...)` und Platzhaltern bauen (Spielernamen als unparsed Text, keine
   MiniMessage-Injection) und `event.deathMessage(component)` setzen.

Folia: Das Event kommt im Thread des sterbenden Spielers; die Nachricht wird vom Server
verteilt – kein Scheduler nötig.

## Kategorien

| Kategorie | Auslöser |
|---|---|
| `fall` | Fallschaden, Elytra gegen Wand |
| `lava`, `fire` | Lava, Feuer, Magma |
| `drown` | Ertrinken |
| `explosion` | Creeper, TNT, Bett/Respawn-Anker |
| `mob` | von Mob getötet (`{killer}` = Mob-Name) |
| `player` | von Spieler getötet (`{killer}` = Spielername) |
| `void` | ins Void gefallen |
| `starve`, `suffocate`, `freeze` | Hunger, ersticken, Pulverschnee |
| `space` | Tod in Mond-/Mars-Welt (Welt-Gruppe `space`) – eigene Sprüche |
| `generic` | alles andere |

## Sprüche (`death-messages.json`)

Mitgelieferte Datei als Ressource, eigene im Plugin-Ordner (ergänzt bzw. ersetzt pro
Kategorie):

```json
{
  "mode": "append",
  "messages": {
    "fall": [
      "{player} hat die Schwerkraft unterschätzt.",
      "{player} wollte die Abkürzung nehmen."
    ],
    "lava": ["{player} wollte nur kurz die Temperatur prüfen."],
    "drown": ["{player} hat vergessen, dass Enten schwimmen können – {player} nicht."],
    "mob": ["{player} hat gegen {killer} den Kürzeren gezogen."],
    "player": ["{killer} hat {player} gezeigt, wo der Hammer hängt."],
    "space": ["{player} hat den Raumanzug für optional gehalten."],
    "generic": ["{player} ist gestorben. Mal wieder."]
  }
}
```

- Platzhalter: `{player}`, `{killer}`, `{world}`, `{deaths}` (siehe unten).
- MiniMessage-Farben in den Sprüchen erlaubt (Datei pflegt nur der Betreiber).
- `mode`: `append` (Standard, entschieden: Vanilla-Meldung plus Spruch in Grau darunter)
  oder `replace` (nur der Spruch). Bei `append` wird die Vanilla-Meldung zu einer
  zweizeiligen Komponente erweitert (`deathMessage(vanilla.appendNewline().append(spruch))`),
  damit beide Zeilen zusammen bleiben.
- Rund 5–10 Sprüche pro Kategorie zum Start.

## Optional: Tode mitzählen

„… (Tod Nr. 42)“: Die Zahl kommt aus der DB und ist erst nach dem Event da. Daher nicht in
die Todesnachricht, sondern als zweite Zeile nach `incrementDeaths` + `getPlayer`
senden. Vorschlag: weglassen, `/death` (siehe [player-commands.md](player-commands.md))
zeigt die Zahl.

## Abschalten

- Server: `deathMessagesEnabled` in `storage.json` (Standard `true`).
- Spieler: `/deathmessages off` – betrifft nur die eigenen Tode, gespeichert in der
  `PersistentDataContainer` des Spielers (kein DB-Feld nötig).

## Bestehende Meldung

`DeathListener.onDeathLocation` schickt dem Spieler privat seine Todeskoordinaten – bleibt
unverändert.

## Entscheidungen

- Spruch **zusätzlich** zur Vanilla-Meldung.
- Ton: **harmlos-witzig**, freundliches Necken.
- Spieler können die Sprüche für ihre eigenen Tode mit `/deathmessages off` abschalten
  (Permission `cyberente.deathmessages`, `default: true`).

## Umsetzung

- `deathmessages/DeathCategory` (reine Logik, Tests): Reihenfolge Spieler → Weltraum →
  Umgebung (Schadenstyp) → Mob → `generic`. Die Kategorie kommt aus dem Schadenstyp
  (`DamageSource#getDamageType`), nicht aus der veralteten `DamageCause`.
- `deathmessages/DeathMessages` lädt `death-messages.json` (Ressource + Plugin-Ordner), zieht
  nie zweimal hintereinander denselben Spruch.
- `listeners/DeathMessageListener`, `commands/DeathMessagesCommand` (`/deathmessages [on|off]`,
  Alias `/todesnachrichten`, ohne Argument umschalten).
- Weltraum = Welt mit Generator `MOON`/`MARS` oder Welt-Gruppe `space`.
- Platzhalter `{player}`, `{killer}`, `{world}`; `{deaths}` gibt es nicht (siehe oben).
- Mob-Namen von Namensschildern als reiner Text, ohne Namensschild der übersetzte Mob-Typ.

## Testen

- Jede Kategorie einmal auslösen, Tod durch Spieler und Mob mit Namensschild.
- Mob mit Namensschild wie `<red>Bob` (Injection über `{killer}`), Tod mit `keepInventory`.
- Paper und Folia.
