# PassMo intern veröffentlichen (automatisiert)

Neue Versionen der Android-App (`de.modapp.passmo`) werden über den GitHub-Workflow
`.github/workflows/release-intern.yml` veröffentlicht. Er prüft den Rechenweg gegen das Original, baut,
prüft die Signatur, lädt zu Managed Google Play hoch (Intune holt die App von dort) und legt APK und
Windows-ZIP als GitHub-Release ab.

## Feste Werte – niemals ändern

| Was | Wert |
|---|---|
| Paketname | `de.modapp.passmo` |
| Signaturschlüssel | `passmo-release.jks`, Alias `passmo_key-0`, CN=Marc-Oliver Dohrenbusch, gültig bis 2073, liegt in `HiDrive\Sync\Schluessel\passmo` |
| Quellcode lokal | `HiDrive\Sync\Android\passmo` (Git-Klon von olidoh/passmo) |
| Zertifikat SHA-256 | `AC:A8:9C:5F:31:64:59:DD:68:B3:30:85:7D:2B:00:04:30:EB:8E:F7:31:54:B6:35:DF:3E:7B:DD:30:65:9E:B6` |
| Rechenweg | „Version 1.0“ (`PasswordModifier`) und „Version 3.0“ (`PasswordModifierV3`); beide nie ändern |
| Play App Signing | **nicht einschalten** – sonst passen Play-Version und Direkt-APK nicht mehr zusammen |

Der Workflow bricht ab, wenn Rechenweg, Signatur oder Paketname abweichen oder der `versionCode`
nicht höher ist als bei Google Play.

## Ablauf „neue Version veröffentlichen“

1. Alle Änderungen sind auf `main` committet und zu GitHub gepusht.
2. Version erhöhen: `.\tools\version-erhoehen.ps1` (5.0.0 → 5.0.1, 16 → 17)
   oder `.\tools\version-erhoehen.ps1 -Name 5.1.0`.
3. Commit `Version 5.0.1 (17)` und auf `main` pushen.
4. GitHub › Actions › *Release intern* › **Run workflow** (Branch `main`), oder Tag `v5.0.1` pushen.
   Der Workflow legt Tag und GitHub-Release selbst an. Dauer ca. 5–10 Minuten.
5. Ergebnis prüfen: Workflow grün, Release `v5.0.1` mit APK und Windows-ZIP vorhanden. Geräte erhalten
   das Update über Managed Google Play, je nach Update-Richtlinie meist innerhalb eines Tages.

Nur bauen und prüfen, ohne Upload: *Run workflow* mit abgewähltem „hochladen“.
Interner Test statt alle Geräte: Track `internal` wählen.

## Einmalige Einrichtung des Uploads

Die erste Version (5.0.0, versionCode 16) wurde von Hand in Intune als private App angelegt.
PassMo nutzt ein eigenes Dienstkonto, unabhängig von easyTDD.

1. **Google-Cloud-Projekt** anlegen: <https://console.cloud.google.com/projectcreate>, Name `passmo-publish`.
2. **API aktivieren** (Projekt `passmo-publish` oben ausgewählt):
   <https://console.cloud.google.com/apis/library/androidpublisher.googleapis.com> › *Aktivieren*.
3. **Dienstkonto anlegen:** *IAM und Verwaltung › Dienstkonten › Dienstkonto erstellen*, Name `play-upload`.
   Projektrollen sind nicht nötig. Die E-Mail-Adresse notieren
   (z. B. `play-upload@passmo-publish.iam.gserviceaccount.com`).
4. **Schlüssel erzeugen:** Dienstkonto öffnen › *Schlüssel › Schlüssel hinzufügen › Neuen Schlüssel erstellen › JSON*.
   Die Datei wird heruntergeladen.
5. **In der Play Console freigeben** (das Konto, in dem Intune PassMo angelegt hat):
   *Nutzer und Berechtigungen › Neue Nutzer einladen* › E-Mail des Dienstkontos ›
   *App-Berechtigungen › App hinzufügen › PassMo* › Rechte „Releases für die Produktion …“ und
   „Releases für Test-Tracks …“ › *Nutzer einladen*.
6. **GitHub-Secret:** Den kompletten Dateiinhalt in die Zwischenablage holen

   ```powershell
   Get-Content -Raw "$env:USERPROFILE\Downloads\<Dateiname>.json" | Set-Clipboard
   ```

   und unter *Settings › Secrets and variables › Actions* als `PLAY_SERVICE_ACCOUNT_JSON` einfügen.
   Danach die JSON-Datei aus „Downloads“ nach `HiDrive\Sync\Schluessel\passmo` verschieben (nicht ins Projekt).
7. Neue Rechte in der Play Console wirken teils erst nach einigen Stunden (bis zu 24 h).

Der Workflow prüft den Aufbau des Schlüssels als ersten Schritt und meldet fehlende Felder sofort.

## GitHub-Secrets (Repo › Settings › Secrets and variables › Actions)

| Secret | Inhalt |
|---|---|
| `KEYSTORE_BASE64` | Keystore als Base64 |
| `KEYSTORE_PASSWORD` | Keystore-Passwort |
| `KEY_ALIAS` | `passmo_key-0` |
| `KEY_PASSWORD` | Schlüssel-Passwort |
| `PLAY_SERVICE_ACCOUNT_JSON` | JSON des Dienstkontos (nur für den Upload) |

## Neue Berechtigungen

Bringt eine Version neue Android-Berechtigungen mit und ist „Neue Berechtigungen automatisch genehmigen“
nicht aktiv, muss die App im Intune Admin Center (Managed Google Play) erneut **genehmigt** werden.

## Typische Fehler

| Meldung | Ursache / Lösung |
|---|---|
| `FALSCHE SIGNATUR` | Secrets enthalten einen anderen Keystore. **Nicht** den Sollwert ändern – richtigen Keystore hinterlegen. |
| `Abweichungen` beim Rechenweg | `PasswordModifier` wurde geändert. Änderung zurücknehmen. |
| `versionCode … nicht höher` | Version vergessen zu erhöhen → Schritt 2. |
| `Tag … passt nicht zu versionName` | Tag muss `v` + versionName aus `android/app/build.gradle.kts` sein. |
| `Version … bereits veröffentlicht` | Diese Version gibt es schon → Schritt 2. |
| `PLAY_SERVICE_ACCOUNT_JSON unvollstaendig` / `kein gueltiges JSON` | Nicht der komplette Dateiinhalt im Secret. Mit dem Befehl aus Schritt 6 erneut einfügen. |
| HTTP 403 / `The caller does not have permission` | Dienstkonto in der Play Console für PassMo nicht oder ohne Release-Rechte freigegeben; teils bis zu 24 h Wartezeit. |
| `API has not been used in project …` | Schritt 2: API im Projekt `passmo-publish` aktivieren. |
| HTTP 404 / `Package not found` | Dienstkonto gehört zu einem anderen Play-Konto als dem, in dem Intune PassMo angelegt hat. |

## Store-Eintrag

Texte, Symbol, Vorstellungsgrafik und Screenshots liegen im Ordner `play/`:

| Datei | Inhalt |
|---|---|
| `play/de-DE/titel.txt` | App-Name, max. 30 Zeichen |
| `play/de-DE/kurzbeschreibung.txt` | Kurzbeschreibung, max. 80 Zeichen |
| `play/de-DE/beschreibung.txt` | Vollständige Beschreibung, max. 4000 Zeichen |
| `play/en-US/…` | Englische Übersetzung (gleiche Dateinamen); eigene `feature-graphic.png` mit englischem Text. Deutsch ist Standardsprache. |
| `play/icon-512.png` | App-Symbol 512 × 512 |
| `play/feature-graphic.png` | Vorstellungsgrafik 1024 × 500 |
| `play/screenshots/telefon/` | Handy-Screenshots, 2 bis 8, alphabetisch sortiert |
| `play/screenshots/tablet7/`, `tablet10/` | optional, Tablet-Screenshots |

Ändern, pushen, dann Workflow `store-eintrag.yml` starten:

```
gh api -X POST repos/olidoh/passmo/actions/workflows/store-eintrag.yml/dispatches -f ref=main -f 'inputs[hochladen]=true'
```

Ohne `hochladen=true` prüft der Workflow nur (Längen, Bildgrößen) und zeigt den aktuellen Eintrag bei Google Play.
Er ersetzt jeweils alle Bilder eines Typs. Eine neue App-Version ist dafür nicht nötig.
