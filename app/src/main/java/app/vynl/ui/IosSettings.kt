package app.vynl.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Colours of iOS' dark grouped settings. */
object Ios {
    val GroupBg = Color(0xFF1C1C1E)
    val Pressed = Color(0xFF2C2C2E)
    val Focused = Color(0xFF3A3A3C)
    val Divider = Color(0xFF38383A)
    val Secondary = Color(0xFF8E8E93)
    val Chevron = Color(0xFF5A5A5F)
    val Off = Color(0xFF39393D)
    val Green = Color(0xFF34C759)
    val Blue = Color(0xFF0A84FF)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Pink = Color(0xFFFF375F)
    val Purple = Color(0xFFBF5AF2)
    val Indigo = Color(0xFF5E5CE6)
    val Teal = Color(0xFF40C8E0)
    val Yellow = Color(0xFFFFCC00)
    val Gray = Color(0xFF8E8E93)
    val Mint = Color(0xFF00C7BE)
}

/** The rounded square of iOS icons: a superellipse, softer than rounded corners. */
val SquircleShape = GenericShape { size, _ ->
    val n = 5.0
    val a = size.width / 2f
    val b = size.height / 2f
    for (i in 0..72) {
        val t = i / 72.0 * 2 * Math.PI
        val c = cos(t); val s = sin(t)
        val x = a + a * (abs(c).pow(2 / n) * sign(c)).toFloat()
        val y = b + b * (abs(s).pow(2 / n) * sign(s)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** A group of rows on one rounded card (24 dp), with a small grey header and footer like in iOS settings. */
@Composable
fun IosGroup(header: String? = null, footer: String? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = 22.dp)) {
        if (header != null) Text(
            header.uppercase(), color = Ios.Secondary, fontSize = 13.sp, letterSpacing = 0.4.sp,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 7.dp),
        )
        DividedColumn(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Ios.GroupBg), content)
        if (footer != null) Text(
            footer, color = Ios.Secondary, fontSize = 13.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 7.dp),
        )
    }
}

/** Rows one below the other with hairlines (0.5 dp) between them, starting after the icon like in iOS. */
@Composable
private fun DividedColumn(modifier: Modifier, content: @Composable () -> Unit) {
    var tops by remember { mutableStateOf(emptyList<Int>()) }
    Layout(
        content,
        modifier.drawWithContent {
            drawContent()
            val stroke = 0.5.dp.toPx()
            val inset = 60.dp.toPx()
            val rtl = layoutDirection == LayoutDirection.Rtl
            for (y in tops) drawRect(Ios.Divider, Offset(if (rtl) 0f else inset, y - stroke / 2), Size(size.width - inset, stroke))
        },
    ) { measurables, c ->
        val ps = measurables.map { it.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)) }
        val h = ps.sumOf { it.height }
        layout(c.maxWidth, h) {
            var y = 0
            val n = ArrayList<Int>()
            ps.forEachIndexed { i, p ->
                if (i > 0 && p.height > 0 && y > 0) n.add(y)
                p.placeRelative(0, y)
                y += p.height
            }
            if (n != tops) tops = n
        }
    }
}

/** The coloured icon tile in front of a row (30 dp, white symbol). */
@Composable
fun IosBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.size(30.dp).clip(SquircleShape)
            .background(Brush.verticalGradient(listOf(lerp(tint, Color.White, 0.12f), tint))),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(19.dp), tint = Color.White) }
}

/** Press / remote-focus highlight of a row, like iOS cells. */
@Composable
private fun Modifier.rowTouch(onClick: (() -> Unit)?, toggle: Pair<Boolean, (Boolean) -> Unit>? = null): Modifier {
    if (onClick == null && toggle == null) return this
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val base = this.onFocusChanged { focused = it.isFocused }
        .background(if (pressed) Ios.Pressed else if (focused) Ios.Focused else Color.Transparent)
    return if (toggle != null) base.toggleable(toggle.first, src, null, role = Role.Switch) { haptics.toggle(it); toggle.second(it) }
    else base.clickable(src, null) { haptics.tap(); onClick?.invoke() }
}

/** One settings row: icon tile, title, optional grey line below, and what sits at the end. */
@Composable
fun IosRow(
    icon: ImageVector?,
    tint: Color,
    title: String,
    sub: String? = null,
    modifier: Modifier = Modifier,
    value: String? = null,
    chevron: Boolean = false,
    titleColor: Color = Color.White,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).rowTouch(onClick).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { RowBody(icon, tint, title, sub, value, chevron, titleColor, trailing) }
}

@Composable
private fun RowScope.RowBody(
    icon: ImageVector?, tint: Color, title: String, sub: String?, value: String?, chevron: Boolean, titleColor: Color,
    trailing: (@Composable () -> Unit)?,
) {
    if (icon != null) { IosBadge(icon, tint); Spacer(Modifier.width(14.dp)) }
    Column(Modifier.weight(1f)) {
        Text(title, color = titleColor, fontSize = 17.sp, lineHeight = 22.sp)
        if (sub != null) Text(sub, color = Ios.Secondary, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 1.dp))
    }
    if (value != null) Text(value, color = Ios.Secondary, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 10.dp))
    if (trailing != null) Box(Modifier.padding(start = 10.dp)) { trailing() }
    if (chevron) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.padding(start = 4.dp).size(22.dp), tint = Ios.Chevron)
}

/** A row with a capsule switch; the whole row switches (also with the remote's OK). */
@Composable
fun IosToggleRow(
    icon: ImageVector?, tint: Color, title: String, sub: String? = null, checked: Boolean,
    modifier: Modifier = Modifier, onChange: (Boolean) -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).rowTouch(null, checked to onChange).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { RowBody(icon, tint, title, sub, null, false, Color.White) { IosSwitch(checked) } }
}

/** The iOS capsule switch (51 x 31 dp): green when on, the white knob springs across. */
@Composable
fun IosSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val t by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.68f, stiffness = 520f), label = "sw")
    Box(
        modifier.size(51.dp, 31.dp).clip(RoundedCornerShape(50)).background(lerp(Ios.Off, Ios.Green, t.coerceIn(0f, 1f))),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.padding(2.dp).offset(x = 20.dp * t).size(27.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape))
    }
}

/** iOS segmented control: the light thumb slides (with a spring) under the chosen item. */
@Composable
fun IosSegmented(items: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val haptics = rememberHaptics()
    BoxWithConstraints(modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(50)).background(Color(0xFF2C2C2E)).padding(2.dp)) {
        val w = maxWidth / items.size.coerceAtLeast(1)
        val x by animateDpAsState(w * selected.coerceAtLeast(0), spring(dampingRatio = 0.8f, stiffness = 420f), label = "seg")
        if (selected >= 0) Box(Modifier.offset(x = x).width(w).fillMaxHeight().shadow(3.dp, RoundedCornerShape(50)).background(Color(0xFF636366), RoundedCornerShape(50)))
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, s ->
                val sel = i == selected
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50)).focusRing()
                        .semantics { this.selected = sel }
                        .clickable { if (!sel) haptics.tick(); onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(s, color = Color.White, fontSize = 13.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp))
                }
            }
        }
    }
}

/** A segmented control inside a group, as its own row. */
@Composable
fun IosSegmentRow(items: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) { IosSegmented(items, selected, onSelect = onSelect) }
}

/** Many choices as capsules (when there are too many for a segmented control). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IosChipRow(items: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val haptics = rememberHaptics()
    FlowRow(
        modifier.fillMaxWidth().padding(start = 60.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { i, s ->
            val sel = i == selected
            Text(
                s, color = if (sel) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(RoundedCornerShape(50)).focusRing()
                    .background(if (sel) Color.White else Color(0xFF2C2C2E))
                    .semantics { this.selected = sel }
                    .clickable { if (!sel) haptics.tick(); onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
