package app.vynl.ui.glass

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A glass sheet that slides up from the bottom - in the same window as the screen behind it, so the
 * live blur sees what lies under it (a system bottom sheet is its own window and can't).
 * Swipe the handle down, tap beside it or press Back to close.
 *
 * [scrim]: how much the screen behind gets darker. Keep it low where changes should be seen live behind.
 */
@Composable
fun GlassSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    look: GlassLook = GlassLook(),
    scrim: Float = 0.28f,
    maxWidth: Dp = 560.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = remember { MutableTransitionState(false) }
    LaunchedEffect(visible) { state.targetState = visible }
    if (!state.currentState && !state.targetState) return
    if (visible) BackHandler { onDismiss() }
    val density = LocalDensity.current
    val drag = remember { Animatable(0f) }
    LaunchedEffect(visible) { if (visible) drag.snapTo(0f) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(state, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim))
                    .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            )
        }
        AnimatedVisibility(
            state,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(Springs.sheet()) { it } + fadeIn(tween(160)),
            exit = slideOutVertically(Springs.sheet()) { it } + fadeOut(tween(200)),
        ) {
            CompositionLocalProvider(LocalContentColor provides look.content) {
                GlassSurface(
                    modifier
                        .widthIn(max = maxWidth).fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .offset { IntOffset(0, drag.value.roundToInt()) },
                    look = look.copy(thick = true),
                    cornerRadius = GlassTokens.SheetRadius,
                ) {
                    Column(Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }) {
                        // grab area: handle + title - swipe down here to close
                        Column(
                            Modifier.fillMaxWidth()
                                .draggable(
                                    rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } },
                                    Orientation.Vertical,
                                    onDragStopped = { v ->
                                        if (drag.value > with(density) { 110.dp.toPx() } || v > 1800f) onDismiss()
                                        else drag.animateTo(0f, Springs.sheet())
                                    },
                                )
                                .padding(top = 8.dp, bottom = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(width = 38.dp, height = 5.dp).background(look.content.copy(alpha = 0.32f), RoundedCornerShape(50)))
                            if (title != null) Text(
                                title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                color = look.content, modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 18.dp), content = content)
                    }
                }
            }
        }
    }
}
