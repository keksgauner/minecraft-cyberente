# Bekannte Probleme & Risiken

Nur offene oder bewusst akzeptierte Punkte. Behobene Fehler stehen in der Git-Historie: neue Funde
hier eintragen, behobene wieder entfernen. Pfade relativ zu `src/main/java/de/datenente/cyberente/`.

| Punkt | Details | Status |
|---|---|---|
| Cheat-Sperre | `CheatBlockListener` nur mit `features.cheatBlock` in `config.json` (Standard aus): bricht jeden Spielmodus-Wechsel außer Survival ab und kollidiert mit Creative auf dem Mars und `/gm`. | bewusst |
| Home-Tab-Cache | Ist die DB beim Join nicht erreichbar, bleibt der Cache der Home-Namen bis zum nächsten Join oder `set`/`delete` leer. | offen |
| `/ci` DNS-Rebinding | Host wird vor dem Verbinden geprüft, `HttpClient` löst erneut auf – theoretisch umgehbar. Nur OPs (`utils/ChatImage#validateUri`). | akzeptiert |
| Alte Home-Namen | Homes mit Zeichen außerhalb `[\p{L}\p{N}_-]` sind per `/home` nicht erreichbar (ADR-014). | akzeptiert |
| Hilfs-Entities nicht persistent | Sitze, Auto und Flaggen-Displays werden beim Chunk-Unload nicht gespeichert (ADR-013); Flaggen werden beim Chunk-Load neu gespawnt. | akzeptiert |
| Click/Hover im Chat für OPs | Mit `cyberente.chat.advanced` sind Click-Events wie `run_command` möglich (ADR-011). | gewollt |
| Death-Skull schließen | Items werden direkt im Close-Handler gedroppt, danach wird die Datei gelöscht. Passt, solange der Spieler beim Skull steht; nach einem Absturz können Items doppelt existieren (lieber doppelt als verloren). | akzeptiert |
| Leise Kisten bei `/vanish` | Ohne Pakete spielt der Server Deckel und Geräusch, sobald die echte Kiste geöffnet wird; Unsichtbare bekommen deshalb eine Kopie, die jeden Tick abgeglichen wird (`staff/SilentContainers`). Konflikte im selben Tick werden verrechnet oder am Spieler rückgängig gemacht (`staff/ContainerMerge`). Restrisiko: Hat der Spieler ein zurückzunehmendes Item im selben Tick schon weggeworfen, fehlt es zum Abziehen (Warnung im Log, dann ist es doppelt). | akzeptiert |
| `/vanish` und Statistiken | `/seen`, `/info` und Chat verraten einen unsichtbaren Spieler weiterhin; versteckt sind nur Welt, Tab-Liste und Join/Quit. | offen |
| Brigadier-Fehlermeldungen | Unbekannte feste Werte (z. B. `/vehicle lila2`) lehnt Brigadier mit der Vanilla-Meldung ab, bevor die eigene Nutzungs-Meldung kommt (ADR-021). | akzeptiert |
| Große Klassen | Über dem Richtwert von ~400 Zeilen: `configuration/UpdaterConfig`, `vehicles/Car`, `menu/QuickMenu`, `updater/Updater`, `updater/UpdaterModule`, `commands/UpdateSubcommand`, `utils/CustomItem`, `flags/FlagRegistry`. Beim nächsten größeren Umbau schneiden. | offen |
| Lange Parameterlisten | `vehicles/Car#spawn` und der Konstruktor nehmen 14 bzw. 15 Werte; Vorschlag: gemeinsame Dienste in einem Record bündeln. | offen |
| Flag-Parameter | `boolean here` und `accept` in `commands/teleport/TpaService`, `clickable`/`chat` in `updater/EntryInfoView#lines`; Vorschlag: Enums. | offen |
