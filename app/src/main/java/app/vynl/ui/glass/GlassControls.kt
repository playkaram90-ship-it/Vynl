package app.vynl.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Round (or concentric-cornered) glass button with an icon. [active] fills it softly white, as on iOS
 * when a toggle is on.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    corner: Dp = size / 2,
    look: GlassLook = GlassLook(),
    active: Boolean = false,
    filled: Boolean = false,
    feel: PressFeel = PressFeel.TAP,
) {
    val shape = RoundedCornerShape(corner)
    val bg = when {
        active -> look.content.copy(alpha = 0.9f)
        filled -> look.content.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val fg = if (active) (if (look.dark) Color(0xFF1C1C1E) else Color.White) else look.content
    Box(
        modifier.size(size).testTag("btn_$description").pressable(onClick, shape, feel, label = description).clip(shape).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, Modifier.size(iconSize), tint = fg)
    }
}

/** Small glass chip with text (and an optional icon), used for quick choices. */
@Composable
fun GlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    look: GlassLook = GlassLook(),
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier.pressable(onClick, shape, label = text)
            .clip(shape)
            .background(if (selected) look.content.copy(alpha = 0.92f) else look.content.copy(alpha = 0.10f))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (selected) (if (look.dark) Color(0xFF1C1C1E) else Color.White) else look.content
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp), tint = fg)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
