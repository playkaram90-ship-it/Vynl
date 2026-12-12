package app.vynl.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vynl.data.Prefs
import app.vynl.data.Settings
import app.vynl.data.Vibe

/**
 * The four moods as tiles (two per row): each shows its colours as a soft glass gradient with a little record;
 * one tap puts the whole mood on. Works with the remote (focus ring).
 */
@Composable
fun VibeTiles(settings: Settings, modifier: Modifier = Modifier, onPicked: () -> Unit = {}) {
    val haptics = rememberHaptics()
    val current = Vibe.of(settings)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Vibe.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { v ->
                    VibeTile(v, v == current, Modifier.weight(1f)) { haptics.confirm(); Prefs.update(v.apply); onPicked() }
                }
            }
        }
    }
}

@Composable
private fun VibeTile(v: Vibe, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cols = v.colors.map { Color(it) }
    val s by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 400f), label = "vibe")
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.height(92.dp).graphicsLayer { scaleX = 1f + 0.02f * s; scaleY = 1f + 0.02f * s }
            .focusRing(shape).clip(shape)
            .background(Brush.linearGradient(listOf(cols[0], cols[1], cols[2].copy(alpha = 0.85f))))
            .border(if (on) 2.dp else 0.5.dp, if (on) Color.White else Color.White.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick).testTag("vibe_${v.name}")
            // a small record peeking in at the right, plus a glass sheen on top
            .drawBehind {
                val r = size.height * 0.62f
                val c = Offset(size.width - r * 0.55f, size.height * 0.62f)
                drawCircle(Color(0xFF0E0E10), r, c)
                for (k in 1..5) drawCircle(Color.White.copy(alpha = 0.05f), r * (0.45f + k * 0.1f), c, style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
                drawCircle(cols[2], r * 0.3f, c)
                drawCircle(Color(0xFF0E0E10), r * 0.04f, c)
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), endY = size.height * 0.55f))
            }
            .padding(12.dp),
    ) {
        Column(Modifier.align(Alignment.BottomStart).padding(end = 40.dp)) {
            Text(v.label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(v.sub, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (on) Icon(Icons.Rounded.CheckCircle, "Aktiv", Modifier.align(Alignment.TopStart).size(20.dp), tint = Color.White)
    }
}
