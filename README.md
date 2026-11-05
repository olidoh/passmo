# Passwort Modifizierer (PassMo)

Aus einem Passwort und einem Modifizierer wird reproduzierbar ein modifiziertes Passwort berechnet.
Es gibt keine Passwortliste: Die App speichert keine Passwoerter.

| Teil | Inhalt |
| --- | --- |
| `core/` | Rechenkern, von Windows und Android gemeinsam genutzt |
| `desktop/` | Windows-App mit eigener Java-Laufzeit (`build-windows.ps1`) |
| `android/` | Android-App samt PassMo-Tastatur |
| `tools/compat/` | Vergleich mit dem Original-JAR 2.3.2 |

## Wichtigste Regel

Der Rechenweg in `PasswordModifier` darf nie geaendert werden, auch nicht bei scheinbaren Fehlern.
Jede Aenderung aendert die Passwoerter des Nutzers. Ab App-Version 3.0.0/5.0.0 gibt es nur noch den Rechenweg "Version 1.0"; "Version 2.0" wurde entfernt und steckt nur noch in der Git-Historie. `core/src/test/resources/original-vectors.csv`
enthaelt Referenzwerte aus dem Original (Zufallsdaten); jeder Build prueft dagegen.

## Bauen

GitHub Actions baut bei jedem Push die Windows-ZIP und die APKs (Reiter "Actions", Bereich "Artifacts").

Ohne Keystore-Secrets ist die Release-APK unsigniert und nicht installierbar. Die Debug-APK heisst
"PassMo Test", hat die App-ID `de.modapp.passmo.test` und laeuft neben der installierten App.

Die Release-APK hat die App-ID `de.modapp.passmo`, wird mit dem Schluessel `passmo_key-0` signiert und ersetzt Version 4.1.1 nicht:
Sie ist eine eigene App fuer die Verteilung ueber Intune (verwaltetes Google Play). Alle kuenftigen Versionen brauchen denselben Schluessel.
Dafuer werden diese Repository-Secrets gebraucht:
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Der Keystore selbst gehoert nie ins Repository.

## Veroeffentlichen

Neue Versionen gehen ueber den Workflow `Release intern` an Intune (Managed Google Play), siehe [docs/Veroeffentlichung.md](docs/Veroeffentlichung.md).
