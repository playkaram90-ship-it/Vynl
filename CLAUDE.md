# Vinyla (Repo "Vynl")

Mit dem Besitzer auf Deutsch sprechen, locker und einfach (kein Fachchinesisch).

## Eine App, drei Versionen – immer alle mitziehen

Wunsch des Besitzers: Jede Änderung an Design, Bedienung oder Einstellungen wird – wo es sinnvoll ist – für **alle** Versionen gemacht:

1. **Android Handy/Tablet** (Galaxy S-Serie, Samsung-Tablets, iPad-ähnliche Bedienung) – `app/`
2. **Android-Fernseher** (Google TV / Android TV, z. B. TCL) – dieselbe APK, Fernseher-Teile in `app/.../ui/Tv.kt`,
   `TvOverlay.kt` und überall hinter `Tv.isTv(context)`; Bedienung nur mit Fernbedienung (Pfeile, OK, Zurück)
3. **Windows-PC** (exe) – `desktop/` (WinForms + WebView2), die Oberfläche ist `desktop/web/` (HTML/JS)

Wenn eine Änderung für eine Version keinen Sinn ergibt (z. B. Fingergesten am Fernseher), das kurz sagen.

## Ablauf

- Jede Änderung sofort committen und pushen (auf den Branch `ccr-1b46cabf-s2dkql`, der einzige Branch = Hauptbranch).
- Bei neuer App-Version: `versionCode`/`versionName` in `app/build.gradle.kts` hochzählen, Release-APK nach
  `apk/Vinyla-vX.Y.Z.apk` legen (alte TV-Version entfernen; `Vinyla-v2.18.1.apk` bleibt für Handys mit dem alten Schlüssel),
  README anpassen.
- Fernseher-Installation läuft über die App „Downloader“ mit dem GitHub-Raw-Link der APK.

## YouTube am Fernseher

Die YouTube-TV-App meldet keine MediaSession. Vinyla liest sie stattdessen über die YouTube-„Lounge“-Fernbedienungs-Schnittstelle
(`music/YtLounge.kt`, wie „Mit TV-Code verknüpfen“ / pyytlounge). `MediaHub` nimmt den YouTube-Stand, solange er spielt, und leitet
Pause/Weiter/Spulen dorthin. youtube.com ist in der Cloud-Sitzung gesperrt – nur der Parser ist getestet (`YtLoungeTest`).

## Geräte verbinden (Handy ↔ Tablet ↔ Fernseher ↔ PC)

`data/TvLink.kt`: Jedes Vinyla öffnet einen kleinen Dienst im WLAN (NSD `_vinyla._tcp`, TXT `kind`=phone/tablet/tv/pc und `id`),
alle finden sich gegenseitig und schicken Stil (als Look-Code, `Looks.snapshot/encode`) und Befehle – eine Zeile JSON pro
Verbindung, Antwort = was dort läuft (Titel, Position, Cover nur wenn neu). Alte Versionen (nur TV als Dienst) verstehen dieselbe Sprache.
„Musik überall“: `TvLink.followedState()` ist in `MediaHub.publish()` eine dritte Quelle (wie YouTube-Lounge), Tasten gehen dann ans andere Gerät.
Oberfläche: `ui/DevicesPanel.kt` (Liste, Fernbedienung, Verbindungs-Leuchten `ConnectGlow`). PC: `desktop/DeviceLink.cs`
(DNS-SD per WinRT, gleiche JSON-Sprache) und `desktop/web/js/devices.js` (Taste G).
Gespeicherte Stile = „Meine Stile“ (`data/Looks.kt`, `ui/LooksPanel.kt`, erster Reiter unter Gestalten).

## Signieren

- **Fester Vinyla-Schlüssel (ab 3.0.0):** `vinyla-release.jks` + `keystore.properties` (Alias `vinyla`),
  SHA-1 `4A:44:23:FE:44:7D:73:42:B2:4D:9F:B0:B0:4D:F4:89:93:00:B5:6E`. Neu gemacht für 3.0.0, weil der Schlüssel von 2.25
  nicht mehr auffindbar war; der Besitzer hat beide Dateien als „vinyla-schluessel.zip“ bekommen. Für eine neue Version:
  ihn bitten, die Zip (oder beide Dateien) hochzuladen, nach Repo-Root kopieren (sind per .gitignore ausgeschlossen) –
  `./gradlew assembleRelease` signiert dann damit. Das Repo ist ÖFFENTLICH:
  Schlüssel und Passwort NIE committen, nie in Antworten oder Logs ausgeben.
  Ohne die Dateien NICHT mit dem Debug-Schlüssel veröffentlichen, sondern nach den Dateien fragen.
- Der SHA-1 muss in Firebase (Projekteinstellungen → Android-App app.vynl) eingetragen sein, sonst geht die Google-Anmeldung nicht.
- Alt: 2.25.0–2.31.0 (Handy) mit dem Schlüssel SHA-1 `EE:D4:DE:C2:…` (verloren); 2.18.1 und älter mit `CN=Vynl` (SHA-1 `9eb2ab4d…`, Schlüssel verloren); 2.19–2.26.0 (TV) mit Debug-Schlüsseln (2.26.0 TV noch mit dem Debug-Schlüssel der Sitzung gebaut, damit es über 2.25 geht).
  Wechsel auf den festen Schlüssel = alte App einmal deinstallieren.

## Bauen und testen

- Android SDK 35 (`local.properties` mit `sdk.dir`), `./gradlew assembleRelease`.
- Screenshot-Tests (Robolectric): `./gradlew testDebugUnitTest` → Bilder in `app/build/screens/`.
  Fernseher simulieren mit `@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")`, Arabisch mit `ar-ldrtl-…`.
