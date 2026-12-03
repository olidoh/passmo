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

Die Rechenwege in `PasswordModifier` (Version 1.0) und `PasswordModifierV3` (Version 3.0) duerfen nie geaendert werden,
auch nicht bei scheinbaren Fehlern. Jede Aenderung aendert die Passwoerter des Nutzers.

| Rechenweg | Klasse | Referenzwerte |
| --- | --- | --- |
| Version 1.0 (bisherige Passwoerter, Standard) | `PasswordModifier` | `original-vectors.csv`, aus dem Original-JAR 2.3.2 (Zufallsdaten) |
| Version 3.0 (sicher, ab Windows 3.2.0 / Android 5.1.0) | `PasswordModifierV3` | `v3-vectors.csv`, unabhaengig mit Python nachgerechnet |

"Version 2.0" war ein frueherer Rechenweg, der ab App-Version 3.0.0/5.0.0 entfernt wurde und nur noch in der Git-Historie steckt.
Die Bezeichnung wird deshalb nicht wiederverwendet. Version 3.0 ist der letzte Rechenweg; weitere sind nicht vorgesehen.
Jeder Build prueft beide Rechenwege gegen ihre Referenzwerte.

### Version 3.0 im Ueberblick

- PBKDF2-HMAC-SHA256, 310.000 Iterationen; Schluessel: Passwort (Unicode NFC, UTF-8), Salz: `passmo-v3:` + Modifizierer
  (getrimmt, kleingeschrieben, NFC).
- Ergebnis immer 16 Zeichen mit mindestens einem Klein- und Grossbuchstaben, einer Ziffer und einem Sonderzeichen aus `!#$%&*+-=?@_`.
- Fuer ein neues Passwort bei derselben Seite den Modifizierer abwandeln (z. B. `amazon2`).
- Die Auswahl steht im Menue "Rechenweg" (Windows: Schluessel `rechenweg` in `prop.properties`, Android: Einstellung `rechenweg`).
  Die alten Schluessel `versionAlg` / `oldNewVersion` des entfernten Rechenwegs 2.0 werden bewusst nicht gelesen.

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
