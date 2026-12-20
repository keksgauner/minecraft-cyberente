# Harte Regeln

Gilt für dieses Repo und beide Submodule (`other/*`).

- **Fragen statt raten:** Unklares und eigene Annahmen vor der Umsetzung mit dem User klären, gesammelt fragen.
  Eigene Vorschläge erst nach Bestätigung als Regel oder ADR eintragen.
- **Nichts Produktives ohne Freigabe:** keine Installation, kein Neustart, keine Änderung an Live-Configs, Welten
  oder Datenbank. Die Version (`gradle.properties`, im Pack `package.json`) nur auf Wunsch anheben, nur Patch:
  Ein Merge mit neuer Version erstellt automatisch Tag und Release.
- **Ehrlich berichten:** sagen, was gebaut, getestet und nur im Quellcode geändert ist; Tests nie überspringen.
- **Geheimnisse:** keine Zugangsdaten (`mysql.json`, Tokens), Spielerdaten oder DB-Dumps committen oder ausgeben.
  Die Datenbank nur additiv erweitern.
- **Git:** Arbeit auf einem Feature-Branch, PR nach `master`; nie auf `master` pushen, nie selbst mergen (Ausnahme:
  das Resource Pack arbeitet direkt auf `master`). Ist ein PR offen, gehören weitere Änderungen in ihn. Kein
  Force-Push. Vor Commits `git status` und `git log` prüfen. Submodule zuerst committen und pushen, dann die Referenz
  hier.
- **Commits:** `<type>(<scope>): <subject>`, ein Thema pro Commit, **ohne** GPG-Signatur
  (`git commit --no-gpg-sign`, obwohl lokal `commit.gpgsign=true` gesetzt ist).
