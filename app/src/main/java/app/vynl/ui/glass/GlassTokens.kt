package app.vynl.ui.glass

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One place for the measures of the "Liquid Glass" look.
 *
 * Corners are concentric: an element sitting [DockPadding] inside a rounded surface gets the outer radius
 * minus that padding, so the gap between the two curves stays the same all the way round (like on iOS).
 */
object GlassTokens {
    val DockRadius: Dp = 32.dp
    val DockPadding: Dp = 10.dp
    /** Buttons inside the dock: 32 - 10 = 22. */
    val InnerRadius: Dp = inner(DockRadius, DockPadding)

    val PillRadius: Dp = 50.dp
    val SheetRadius: Dp = 32.dp
    val CardRadius: Dp = 24.dp

    /** The thin light edge on every glass surface. */
    val RimWidth: Dp = 0.8.dp

    /** Blur of the background seen through the glass. */
    val Blur: Dp = 26.dp

    /** How much the cover colour tints the glass. */
    const val TintAlpha = 0.14f

    /** Concentric inner radius for an element [padding] inside a surface with [outer] corners. */
    fun inner(outer: Dp, padding: Dp): Dp = (outer - padding).coerceAtLeast(0.dp)
}

/** Spring physics used everywhere instead of fixed-time tweens: things feel like they have weight. */
object Springs {
    /** Buttons: quick press, elastic release. */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)

    /** Things that grow / shrink when touched (scrubber, pills). */
    fun <T> grow(): SpringSpec<T> = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

    /** Sheets and panels sliding in. */
    fun <T> sheet(): SpringSpec<T> = spring(dampingRatio = 0.86f, stiffness = 420f)

    /** Calm movements (colours, fades). */
    fun <T> calm(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = Spring.StiffnessLow)

    /** Sliding selection indicators (segmented controls, tabs). */
    fun <T> slide(): SpringSpec<T> = spring(dampingRatio = 0.75f, stiffness = 600f)
}
