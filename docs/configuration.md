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

## `storage.json`

Welten, Welt-Gruppen und Feature-Schalter:

```json
{
  "worlds": {
    "moon": { "generator": "MOON", "environment": "NORMAL" }
  },
  "worldGroups": {
    "space": ["moon", "mars"]
  },
  "chickenRewardEnabled": true
}
```

- `worlds` – per `/worlds generate` angelegte Welten, werden beim Start geladen (nicht auf Folia).
- `worldGroups` – Welten einer Gruppe teilen sich ein Inventar; Welten ohne Gruppe gehören zu `default`.
- `chickenRewardEnabled` – Zufalls-Belohnung nach dem Wachsen eines gepflanzten Huhns (Standard `true`).

Zusätzlich legt das Plugin Daten-Dateien an (Death-Skulls unter `deathskulls/`, Inventare der Welt-Gruppen unter `inventory/`). Diese müssen nicht bearbeitet werden.

## Eigene Welten in der `bukkit.yml`

Wenn eine eigene (Custom) Welt verwendet wird, muss die `bukkit.yml` entsprechend angepasst werden.
Füge am Ende der Datei folgenden Abschnitt hinzu:

```yaml
worlds:
  <name>:
    generator: CyberEnte:MOON
```

Ersetze `<name>` durch den Namen der Welt und `MOON` durch den gewünschten Generator (`MOON`, `MARS`, `LUCKY_BLOCK`, `TEST`). Unbekannte IDs werden mit einer Warnung ignoriert (Standard-Generator).
