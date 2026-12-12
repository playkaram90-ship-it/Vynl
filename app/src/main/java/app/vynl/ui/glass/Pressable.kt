package app.vynl.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.semantics.Role
import app.vynl.ui.focusRing
import app.vynl.ui.rememberHaptics
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What kind of vibration a press gives. */
enum class PressFeel { TAP, CONFIRM, NONE }

/**
 * Tactile button behaviour: shrinks to 88 % while pressed and springs back elastically, with a soft light
 * spot (as if the finger pressed into the glass) and a short vibration. The animation runs in the
 * graphics layer only - the button itself is not rebuilt on every frame.
 *
 * Works with the TV remote too (focus ring, OK = press).
 */
fun Modifier.pressable(
    onClick: () -> Unit,
    shape: Shape = RoundedCornerShape(50),
    feel: PressFeel = PressFeel.TAP,
    pressedScale: Float = 0.88f,
    enabled: Boolean = true,
    label: String? = null,
): Modifier = composed {
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val scale = remember { Animatable(1f) }
    val light = remember { Animatable(0f) }
    LaunchedEffect(pressed) {
        if (pressed) {
            coroutineScope {
                launch { scale.animateTo(pressedScale, Springs.press()) }
                launch { light.animateTo(1f, Springs.press()) }
            }
        } else {
            coroutineScope {
                launch { scale.animateTo(1f, Springs.press()) }
                launch { light.animateTo(0f, Springs.calm()) }
            }
        }
    }
    val cb = rememberUpdatedState(onClick)
    this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .focusRing(shape)
        .drawWithContent {
            drawContent()
            val l = light.value + if (focused) 0.35f else 0f
            if (l > 0.01f) {
                // specular highlight where light would catch the pressed glass (only inside the button's shape)
                drawOutline(
                    shape.createOutline(size, layoutDirection, this),
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.22f * l.coerceAtMost(1f)), Color.Transparent),
                        center = Offset(size.width * 0.35f, size.height * 0.2f),
                        radius = size.maxDimension * 0.75f,
                    ),
                )
            }
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClickLabel = label,
        ) {
            when (feel) {
                PressFeel.TAP -> haptics.tap()
                PressFeel.CONFIRM -> haptics.confirm()
                PressFeel.NONE -> {}
            }
            cb.value()
        }
}
