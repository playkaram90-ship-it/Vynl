# Vynl 🎶

Dein Musik-Player als **Plattenspieler**: Vynl erkennt den Song, der gerade in *irgendeiner* Musik-App läuft
(Spotify, YouTube Music, Deezer, Apple Music, SoundCloud, lokale Player …) und zeigt ihn als drehende Schallplatte –
in der App und als Widget auf dem Startbildschirm.

**APK herunterladen:** [`apk/Vynl-v1.0.0.apk`](apk/Vynl-v1.0.0.apk) (Android 8.0+)

<p>
<img src="docs/now_playing.png" width="260">
<img src="docs/designs.png" width="520">
</p>

## Funktionen

- **Spielt gerade** – drehende Platte mit Albumcover als Label, Tonarm der sich beim Abspielen auflegt und mit dem
  Songfortschritt nach innen wandert, Play/Pause, Vor/Zurück, Spulen, Hintergrund in der Coverfarbe.
  - Tippen auf die Platte = Play/Pause, wischen = nächster/vorheriger Song
  - Vollbild-/Querformat-Modus („Plattenspieler auf dem Tisch“), Bildschirm-anlassen-Option
  - „Now Spinning“-Bild teilen (Instagram-Story-Format)
- **Vinyl-Designer** – 8 Vorlagen + eigene Designs: Klassisch, Farbig (transparent), Splatter, Marmor, Zweifarbig,
  Galaxie, Bild-Vinyl. Farben, Transparenz, Muster würfeln, Label als Cover oder farbig.
- **Widgets** in 3 Größen (Platte · Player · Plattenspieler) mit Steuerung, Fortschritt und drehender Platte.
- **Statistik** – Songs & Hörzeit heute / 7 Tage / gesamt, Wochen-Diagramm, Top-Songs und Top-Künstler.
- Komplett offline, keine Werbung, kein Tracking.

## Einrichtung auf dem Handy

1. APK installieren (Installation aus unbekannten Quellen erlauben).
2. Vynl öffnen → **Zugriff erlauben** → Vynl bei „Benachrichtigungszugriff“ aktivieren.
   - Ist der Schalter ausgegraut (Android 13+ bei Apps außerhalb des Play Stores):
     *Einstellungen → Apps → Vynl → ⋮ oben rechts → „Eingeschränkte Einstellungen zulassen“*, dann nochmal.
3. Optional in den Einstellungen die Akku-Optimierung ausschalten, damit die Widgets zuverlässig aktualisieren.
4. Musik in einer beliebigen App starten.

## Bauen

```bash
./gradlew assembleRelease   # braucht Android SDK 35 (ANDROID_HOME oder local.properties)
```

Ohne `keystore.properties` wird das Release mit dem Debug-Schlüssel signiert.
Screenshot-Tests (Robolectric): `./gradlew testDebugUnitTest` → Bilder in `app/build/screens/`.

Technik: Kotlin, Jetpack Compose (Material 3), `NotificationListenerService` + `MediaSessionManager` für die
Song-Erkennung, eigener Canvas-Renderer für die Platten, RemoteViews-Widgets.
