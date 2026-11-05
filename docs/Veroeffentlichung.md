# PassMo intern veröffentlichen (automatisiert)

Neue Versionen der Android-App (`de.modapp.passmo`) werden über den GitHub-Workflow
`.github/workflows/release-intern.yml` veröffentlicht. Er prüft den Rechenweg gegen das Original, baut,
prüft die Signatur, lädt zu Managed Google Play hoch (Intune holt die App von dort) und legt APK und
Windows-ZIP als GitHub-Release ab.

## Feste Werte – niemals ändern

| Was | Wert |
|---|---|
| Paketname | `de.modapp.passmo` |
| Signaturschlüssel | `android_studio-keystore.jks`, Alias `passmo_key-0`, CN=Marc-Oliver Dohrenbusch, gültig bis 2073 |
| Zertifikat SHA-256 | `AC:A8:9C:5F:31:64:59:DD:68:B3:30:85:7D:2B:00:04:30:EB:8E:F7:31:54:B6:35:DF:3E:7B:DD:30:65:9E:B6` |
| Rechenweg | Nur „Version 1.0“; `PasswordModifier` nie ändern |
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
Für den automatischen Upload:

1. Play Console des Kontos öffnen, über das Intune private Apps veröffentlicht
   (dasselbe wie bei easyTDD): *Nutzer und Berechtigungen* › Dienstkonto
   `play-upload@easytdd-publish.iam.gserviceaccount.com` für **PassMo** mit Release-Rechten freigeben.
2. Im PassMo-Repository das Secret `PLAY_SERVICE_ACCOUNT_JSON` anlegen
   (kompletter Inhalt der JSON-Datei dieses Dienstkontos).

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
| HTTP 403 / `The caller does not have permission` | Dienstkonto in der Play Console für PassMo nicht oder ohne Release-Rechte freigegeben; teils bis zu 24 h Wartezeit. |
| HTTP 404 / `Package not found` | Dienstkonto gehört zu einem anderen Play-Konto als dem, in dem Intune PassMo angelegt hat. |
