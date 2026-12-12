package app.vynl.ui.glass

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import app.vynl.render.ColorUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.WeakHashMap

/** The two colours the glass takes from the cover: [dominant] tints the glass, [bright] glows. */
@Immutable
data class CoverColors(val dominant: Color, val bright: Color) {
    companion object {
        val Neutral = CoverColors(Color(0xFF8A7F74), Color(0xFFFFE2B8))
    }
}

private val cache = WeakHashMap<Bitmap, CoverColors>()

/** Cover colours, worked out once per cover in the background (the first frame shows neutral glass). */
@Composable
fun rememberCoverColors(art: Bitmap?): CoverColors {
    val c by produceState(art?.let { synchronized(cache) { cache[it] } } ?: CoverColors.Neutral, art) {
        if (art == null) { value = CoverColors.Neutral; return@produceState }
        synchronized(cache) { cache[art] }?.let { value = it; return@produceState }
        value = withContext(Dispatchers.Default) {
            CoverColors(Color(ColorUtil.dominant(art)), Color(ColorUtil.brightest(art))).also { synchronized(cache) { cache[art] = it } }
        }
    }
    return c
}
