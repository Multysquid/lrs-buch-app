# LRS Buch

Android-App zum Lesen von E-Books **Wort für Wort** – inspiriert vom Open-Source-Reader
[ttsu](https://reader.ttsu.app). Gedacht für Menschen mit Lese-Rechtschreib-Schwäche
(LRS) und alle, die konzentrierter lesen möchten.

## Funktionen

- **EPUB- und TXT-Import**: Buch auswählen, die App zerlegt den Text in Wörter.
- **Lesemodus**: Es wird immer nur ein Wort groß angezeigt. Tippen irgendwo auf den
  Bildschirm zeigt das nächste Wort. Optional wird darunter der bisher gelesene Teil des
  Satzes eingeblendet. Schriftgröße und dunkler Modus sind einstellbar.
- **Lesefortschritt** wird pro Buch automatisch gespeichert.
- **Statistik**: Wörter pro Minute, Lesezeit, Verlauf des Tempos und Wörter pro Tag.
  Pausen über 10 Sekunden zählen nur mit 10 Sekunden, damit Unterbrechungen das Tempo nicht verfälschen.
- **Vorlesen**: Der Lautsprecher-Knopf liest das aktuelle Wort vor, auf Wunsch auch automatisch.
  Standardmäßig spricht die Android-Systemstimme. Im Menü lässt sich einmalig die natürliche
  Piper-Stimme „Thorsten“ ([Hugging Face: rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices),
  ca. 67 MB) laden, die danach offline über [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) läuft.
- **Spielelemente**: Tagesziel, Serie (Streak), Level mit XP (1 Wort = 1 XP) und 22 Abzeichen.
- **Für Kinder**: Tempo-Combo für Wörter, die schneller als am letzten Lesetag gelesen werden
  (bloßes Durchtippen unter 0,18 Sekunden zählt nicht), Sterne für Combos und alle 100 Wörter,
  Turbo-Tage (30 schnelle Wörter) und Turbo-Serie.

Alle Daten bleiben lokal auf dem Gerät.

## Bauen

```bash
./scripts/fetch-sherpa-libs.sh   # einmalig: native Vorlese-Engine laden
./gradlew assembleDebug
```

Die fertige APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`. Jeder Push baut
die APK außerdem über GitHub Actions; sie ist im jeweiligen Lauf unter „Artifacts“ zu finden.

Technik: Kotlin, Jetpack Compose (Material 3), Room, Jsoup. Mindestens Android 8.0.

## Release erstellen

Jeder Push auf `main` baut die APK und legt sie im Release zur aktuellen `versionName` (z. B. `v0.1.0`) ab. Für eine neue Version `versionName` in `app/build.gradle.kts` erhöhen.
