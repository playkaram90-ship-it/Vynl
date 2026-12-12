package app.vynl.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.ui.platform.testTag
import app.vynl.data.ArabicFont
import app.vynl.data.LyricsAlign
import app.vynl.data.LyricsStage
import app.vynl.data.LyricsColorMode
import app.vynl.data.LyricsFont
import app.vynl.data.LyricsMode
import app.vynl.data.Prefs
import app.vynl.data.Settings
import app.vynl.data.TonearmStyle
import app.vynl.render.ColorUtil
import app.vynl.render.VinylRenderer

/** Lyrics look: colours (from the cover, classic or own), font and alignment. */
@Composable
fun LyricsStylePanel(settings: Settings, art: Bitmap?, look: LyricsLook, g: GlassColors, startTab: Int = 0, onInteract: () -> Unit) {
    var tab by androidx.compose.runtime.saveable.rememberSaveable(startTab) { androidx.compose.runtime.mutableIntStateOf(startTab) }
    Column(
        Modifier.panelWidth(340.dp).glass(g, RoundedCornerShape(26.dp)).blockParentGestures()
            .panelScroll().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Segmented(listOf("Ansicht", "Farbe", "Schrift"), tab, g) { onInteract(); tab = it }
        if (tab == 0) {
        // two rows: the classic ones, then the story-style ones
        LyricsMode.entries.chunked(4).forEach { row ->
            Segmented(row.map { it.label }, row.indexOf(settings.lyricsMode), g) { i ->
                onInteract(); Prefs.update { it.copy(lyricsMode = row[i]) }
            }
        }
        // where the lyrics stand: next to the record, alone, as film subtitles or as a big quote
        Segmented(LyricsStage.entries.map { it.label }, settings.stage.ordinal, g, Modifier.testTag("lyricsStage")) { i ->
            onInteract(); Prefs.update { it.withStage(LyricsStage.entries[i]) }
        }
        if (settings.stage == LyricsStage.SUBTITLE || settings.stage == LyricsStage.POSTER) {
            Text(if (settings.stage == LyricsStage.SUBTITLE) "Untertitel: die Platte bleibt groß, die Zeile läuft unten wie im Kino mit – die nächste Zeile schon klein darunter."
                else "Poster: die Platte tritt zurück, die gesungene Zeile steht riesig da wie ein Zitat auf einem Plakat.",
                color = g.subtle, style = MaterialTheme.typography.bodySmall)
        }
        Text(when (settings.lyricsMode) {
                LyricsMode.FOCUS -> "Fokus: eine große Zeile, die Wörter steigen nacheinander auf, während sie gesungen werden."
                LyricsMode.POP -> "Wort-Pop: jedes Wort ploppt genau dann auf, wenn es gesungen wird – mit kleinem Federn und Dreh."
                LyricsMode.WAVE -> "Farbwelle: Buchstabe für Buchstabe läuft eine Farbwelle durch die Zeile, jeder Buchstabe hüpft kurz mit."
                LyricsMode.STORY -> "Story: wie ein Lyrics-Sticker in einer Insta-Story – jedes Wort springt in seinem eigenen Farbkästchen hoch, leicht schräg."
                LyricsMode.TYPE -> "Tippen: die Zeile wird live getippt, mit blinkendem Strich – wie die Schreibmaschinen-Schrift in Stories."
                LyricsMode.KARAOKE -> "Karaoke: die ganze Zeile steht da, die Farbe läuft Wort für Wort genau mit dem Gesang durch."
                LyricsMode.KINO -> "Kino: jedes Wort fliegt aus der Tiefe auf dich zu, unscharf und riesig, und wird scharf – wie ein Filmtitel."
                LyricsMode.FALL -> "Fallen: die Wörter fallen von oben herein und hüpfen auf der Zeile aus; die alte Zeile fällt nach unten weg."
                LyricsMode.DECODE -> "Decode: wirre Zeichen flackern wie in einem Hacker-Film und rasten genau beim Singen in die richtigen Buchstaben ein."
                LyricsMode.COLLAGE -> "Collage: jede Zeile knallt wie ein Sticker irgendwo auf den Bildschirm, schräg und mal groß, mal klein – die alten bleiben blass dahinter."
                else -> "Liste: der ganze Songtext läuft mit, die aktuelle Zeile füllt sich."
            }, color = g.subtle, style = MaterialTheme.typography.bodySmall)
        if (settings.lyricsMode == LyricsMode.LIST && settings.stage != LyricsStage.SUBTITLE && settings.stage != LyricsStage.POSTER) {
            IconChip(Icons.Rounded.BlurOn, if (settings.lyricsDepth) "Tiefenschärfe  ·  An" else "Tiefenschärfe  ·  Aus", settings.lyricsDepth, g,
                Modifier.fillMaxWidth().testTag("lyricsDepth")) { onInteract(); Prefs.update { it.copy(lyricsDepth = !it.lyricsDepth) } }
            Text(if (android.os.Build.VERSION.SDK_INT >= 31) "Wie bei einer Kamera: nur die gesungene Zeile ist scharf, die anderen verschwimmen. Beim Scrollen wird alles scharf."
                else "Nur die gesungene Zeile leuchtet, die anderen treten zurück. (Weichzeichnen geht erst ab Android 12.)",
                color = g.subtle, style = MaterialTheme.typography.bodySmall)
        }
        SliderRow("Größe", "${(settings.lyricsScale * 100).toInt()} %", g) { m -> GlassSlider(settings.lyricsScale, { v -> onInteract(); Prefs.update { it.copy(lyricsScale = v) } }, 0.7f..1.7f, g, m) }
        Text("Füllung beim Singen", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        Segmented(app.vynl.data.LyricsFill.entries.map { it.label }, settings.lyricsFill.ordinal, g) { i ->
            onInteract(); Prefs.update { it.copy(lyricsFill = app.vynl.data.LyricsFill.entries[i]) }
        }
        Text(if (settings.lyricsFill == app.vynl.data.LyricsFill.CLEAN) "Klar: die Farbe liegt genau auf den gesungenen Buchstaben, scharfe Kante, kein Schleier."
            else "Weich: Farbverlauf mit Glühen und weicher Kante.", color = g.subtle, style = MaterialTheme.typography.bodySmall)
        }
        if (tab == 1) {
        AutoMatchSwitch(g, onInteract)
        Segmented(LyricsColorMode.entries.map { it.label }, settings.lyricsColorMode.ordinal, g) { i ->
            onInteract(); Prefs.update { it.copy(lyricsColorMode = LyricsColorMode.entries[i], autoMatch = it.autoMatch && i == 0) }
        }
        // preview of the gradient the sung line gets
        Box(
            Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(look.sungA, look.sungB)))
                .border(1.dp, g.content.copy(alpha = 0.15f), RoundedCornerShape(50)),
        )
        if (settings.lyricsColorMode == LyricsColorMode.CUSTOM) {
            val suggestions = (ColorUtil.palette(art, 5) + listOf(0xFFFF5A8A, 0xFFFFC83D, 0xFF34C759, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF7A1A).map { it.toInt() }).distinct()
            ColorPickerPro(settings.lyricsColor, { c -> onInteract(); Prefs.update { it.copy(lyricsColor = c) } }, suggestions, g)
        } else if (settings.lyricsColorMode == LyricsColorMode.AUTO) {
            Text(if (settings.bgMode == app.vynl.data.BgMode.PHOTO) "Die Farben kommen aus deinem Hintergrundbild." else "Vinyla sucht die Farben aus dem Cover, die am besten leuchten – bei jedem Song neu.",
                color = g.subtle, style = MaterialTheme.typography.bodySmall)
        }
        }
        if (tab == 2) {
        LyricsFont.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { f ->
                    val sel = settings.lyricsFont == f
                    val spec = LyricsFontSpec.of(f)
                    Column(
                        Modifier.weight(1f).height(66.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (sel) g.content else g.content.copy(alpha = 0.08f))
                            .tap { onInteract(); Prefs.update { it.copy(lyricsFont = f) } }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val tc = if (sel) (if (g.dark) Color.Black else Color.White) else g.content
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Aa", color = tc, style = TextStyle(fontFamily = spec.latin, fontWeight = spec.latinWeight, fontSize = 20.sp))
                            Text(" أب", color = tc, style = TextStyle(fontFamily = spec.arabic, fontWeight = spec.arabicWeight, fontSize = 19.sp))
                        }
                        Text(f.label, color = tc, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                    }
                }
            }
        }

        // Arabic / Persian lyrics get their own font (Latin songs keep the one above)
        Text("Arabisch / Persisch", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ArabicFont.entries.forEach { a ->
                val sel = settings.arabicFont == a
                val spec = LyricsFontSpec.of(settings.lyricsFont, a)
                Column(
                    Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) g.content else g.content.copy(alpha = 0.08f))
                        .tap { onInteract(); Prefs.update { it.copy(arabicFont = a) } }
                        .testTag("arFont_${a.name}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val tc = if (sel) (if (g.dark) Color.Black else Color.White) else g.content
                    Text("سلام", color = tc, maxLines = 1, style = TextStyle(fontFamily = spec.arabic, fontWeight = spec.arabicWeight, fontSize = 17.sp))
                    Text(a.label, color = tc, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Text("Ausrichtung", color = g.subtle, style = MaterialTheme.typography.labelMedium)
        Segmented(LyricsAlign.entries.map { it.label }, settings.lyricsAlign.ordinal, g) { i ->
            onInteract(); Prefs.update { it.copy(lyricsAlign = LyricsAlign.entries[i]) }
        }
        }
    }
}

/** Row with the four tonearms to choose from. */
@Composable
fun TonearmPicker(selected: TonearmStyle, g: GlassColors, onInteract: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TonearmStyle.entries.forEach { s ->
            val sel = s == selected
            Column(
                Modifier.width(78.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) g.selected else Color.Transparent)
                    .tap { onInteract(); Prefs.update { it.copy(tonearmStyle = s) } }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TonearmPreview(s, Modifier.size(70.dp))
                Text(s.label, color = g.content, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
fun TonearmPreview(style: TonearmStyle, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension * 0.42f
        val cx = size.width * 0.5f - r * 0.62f
        val cy = size.height * 0.5f + r * 0.2f
        drawCircle(Color(0xFF151515), r, androidx.compose.ui.geometry.Offset(cx, cy))
        drawCircle(Color(0xFF3A3A3A), r * 0.33f, androidx.compose.ui.geometry.Offset(cx, cy))
        drawIntoCanvas { VinylRenderer.drawTonearm(it.nativeCanvas, cx, cy, r, 14f, style) }
    }
}
