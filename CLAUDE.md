# Hinweise für Claude

„Passwort Modifizierer“ (PassMo): berechnet aus Passwort + Modifizierer reproduzierbar ein Passwort, speichert keine Passwörter.
Aufbau: `core/` (gemeinsamer Rechenkern), `android/` (App samt PassMo-Tastatur, Paket `de.modapp.passmo`), `desktop/` (Windows-App, `build-windows.ps1`), `tools/compat/`.

## Wichtigste Regel
Die Rechenwege `PasswordModifier` („Version 1.0“) und `PasswordModifierV3` („Version 3.0“) niemals ändern – auch nicht bei scheinbaren Fehlern. Jede Änderung ändert die Passwörter des Nutzers. Referenzwerte: `original-vectors.csv`, `v3-vectors.csv`. Die Bezeichnung „Version 2.0“ nicht wiederverwenden.

## Sonst
- Lokal liegt der Klon in `HiDrive\Sync\Android\passmo`, der Schlüssel in `HiDrive\Sync\Schluessel\passmo`.
- Veröffentlichung intern: `docs/Veroeffentlichung.md`. Version erhöhen mit `.\tools\version-erhoehen.ps1`, Commit „Version X (N)“, Push auf `main`, dann Workflow `release-intern.yml`.
- Store-Eintrag liegt in `play/`, Workflow `store-eintrag.yml`.
- Öffentliche Play-Store-Variante läuft als eigene App `de.olidoh.passmo` (Play App Signing durch Google) – nicht mit der internen App verwechseln.
- Niemals ändern: `applicationId`, `signingConfigs`, `PACKAGE_NAME` und `EXPECTED_CERT_SHA256` im Workflow.
- Niemals lesen, ausgeben oder committen: `keystore.properties`, `*.jks`, Dienstkonto-JSON. Das Repo ist öffentlich.
- Schlägt die Signatur- oder Rechenwegprüfung fehl: abbrechen und melden, nichts „reparieren“. Play App Signing für die interne App nicht einschalten.
- `gh workflow run` geht nicht (GraphQL gesperrt), REST nutzen.
