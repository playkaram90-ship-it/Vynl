package app.vynl.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** One drop running down the pane: it sticks, then slips, and leaves a trail of tiny beads. */
private class Drop(var x: Float, var y: Float, var r: Float, var speed: Float, var stick: Float, var wobble: Float)

private class Bead(val x: Float, val y: Float, val r: Float, var life: Float)

/** A drop sitting still on the glass until a running one sweeps it away. */
private class Still(val x: Float, val y: Float, val r: Float, var grow: Float = 0f)

private class Flake(var x: Float, var y: Float, val r: Float, val speed: Float, val phase: Float, val blur: Float)

/**
 * Wet window glass in front of the backdrop: drops run down slowly and leave trails ("Regenfenster"),
 * fewer drops plus snow falling outside ("Winterfenster"). Everything is drawn in code.
 */
@Composable
fun WindowGlass(winter: Boolean, modifier: Modifier = Modifier, view: ImageBitmap? = null, drops: Boolean = true, calm: Boolean = false) {
    val calmState = androidx.compose.runtime.rememberUpdatedState(calm)
    var tick by remember { mutableLongStateOf(0L) }
    val sim = remember(winter, drops) { GlassSim(winter, drops) }
    LaunchedEffect(sim) {
        var last = 0L
        while (isActive) {
            withFrameMillis { t ->
                // while a panel is open the drops run at half the frame rate: scrolling and sliders stay smooth
                if (calmState.value && last != 0L && t - last < 30L) return@withFrameMillis
                val dt = if (last == 0L) 16L else (t - last).coerceIn(0L, 64L)
                last = t
                sim.step(dt / 1000f)
                tick = t
            }
        }
    }
    Canvas(modifier) {
        @Suppress("UNUSED_EXPRESSION") tick
        sim.ensure(size)
        sim.view = view
        sim.draw(this)
    }
}

private class GlassSim(val winter: Boolean, val wet: Boolean = true) {
    private val rnd = Random(7)
    private var size = Size.Zero
    private var unit = 1f
    private val drops = ArrayList<Drop>()
    private val beads = ArrayList<Bead>()
    private val still = ArrayList<Still>()
    private val flakes = ArrayList<Flake>()
    /** What is outside: each drop is a tiny lens and shows it sharp, upside down and mirrored. */
    var view: ImageBitmap? = null
    private val lens = Path()

    fun ensure(s: Size) {
        if (s == size || s.width <= 0f) return
        size = s
        unit = min(s.width, s.height) / 400f
        drops.clear(); beads.clear(); flakes.clear(); still.clear()
        if (wet) {
            repeat(if (winter) 35 else 70) { still += newStill().also { s -> s.grow = 1f } }
            repeat(if (winter) 7 else 16) { drops += newDrop(rnd.nextFloat() * s.height) }
        }
        // only snow: more flakes, falling thick
        if (winter) repeat(if (wet) 90 else 140) { flakes += newFlake(rnd.nextFloat() * s.height) }
    }

    private fun newStill() = Still(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height, unit * (1.2f + rnd.nextFloat() * rnd.nextFloat() * 4.5f))

    private fun newDrop(y: Float) = Drop(
        x = rnd.nextFloat() * size.width, y = y, r = unit * (2.8f + rnd.nextFloat() * 4f),
        speed = 0f, stick = rnd.nextFloat() * 3f, wobble = rnd.nextFloat() * 6f,
    )

    private fun newFlake(y: Float): Flake {
        val far = rnd.nextFloat()
        return Flake(rnd.nextFloat() * size.width, y, unit * (0.6f + far * 2.2f), unit * (8f + far * 26f), rnd.nextFloat() * 6f, far)
    }

    fun step(dt: Float) {
        if (size.width <= 0f) return
        for (i in drops.indices) {
            val d = drops[i]
            if (d.stick > 0f) {
                d.stick -= dt
                if (d.stick <= 0f) d.speed = unit * (30f + rnd.nextFloat() * 90f) * (d.r / (unit * 4f))
                continue
            }
            val dy = d.speed * dt
            d.y += dy
            d.wobble += dt * 2f
            d.x += sin(d.wobble) * unit * 0.15f
            // running drops swallow the still ones in their way and leave a clean path
            val si = still.iterator()
            while (si.hasNext()) { val st = si.next(); if (abs(st.x - d.x) < d.r + st.r && st.y > d.y - dy - d.r && st.y < d.y + d.r) si.remove() }
            if (rnd.nextFloat() < dt * 6f) beads += Bead(d.x + (rnd.nextFloat() - 0.5f) * d.r * 0.5f, d.y - d.r * 1.4f, d.r * (0.18f + rnd.nextFloat() * 0.22f), 1f)
            // stick-slip: sometimes it stops again for a moment
            if (rnd.nextFloat() < dt * 0.5f) { d.stick = 0.3f + rnd.nextFloat() * 1.6f; d.speed = 0f }
            if (d.y - d.r * 3f > size.height) drops[i] = newDrop(-d.r * 2f - rnd.nextFloat() * size.height * 0.3f).also { it.stick = rnd.nextFloat() * 2f }
        }
        // new rain lands on the glass
        val target = if (winter) 35 else 70
        if (wet && still.size < target && rnd.nextFloat() < dt * (if (winter) 2f else 8f)) still += newStill()
        for (st in still) if (st.grow < 1f) st.grow = (st.grow + dt * 3f).coerceAtMost(1f)
        val it = beads.iterator()
        while (it.hasNext()) { val b = it.next(); b.life -= dt / 14f; if (b.life <= 0f) it.remove() }
        if (beads.size > 500) beads.subList(0, beads.size - 500).clear()
        for (i in flakes.indices) {
            val f = flakes[i]
            f.y += f.speed * dt
            f.x += sin(f.y / (unit * 40f) + f.phase) * unit * 6f * dt
            if (f.y > size.height + f.r) flakes[i] = newFlake(-f.r * 2f)
        }
    }

    fun draw(s: DrawScope) = with(s) {
        for (f in flakes) {
            val a = 0.45f + f.blur * 0.45f
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color.White.copy(alpha = 0f)), Offset(f.x, f.y), f.r * 1.8f), f.r * 1.8f, Offset(f.x, f.y))
        }
        for (b in beads) bead(b.x, b.y, b.r, b.life)
        for (st in still) if (st.grow > 0.05f) drop(st.x, st.y, st.r * st.grow)
        for (d in drops) {
            // the running drop: a bit longer at the bottom, a thin wet streak above it
            if (d.speed > 0f) {
                drawLine(Color.White.copy(alpha = 0.06f), Offset(d.x, d.y - d.r * 8f), Offset(d.x, d.y), strokeWidth = d.r * 0.7f)
            }
            drop(d.x, d.y, d.r)
        }
    }

    private fun DrawScope.bead(x: Float, y: Float, r: Float, a: Float) {
        drawCircle(Color.Black.copy(alpha = 0.2f * a), r, Offset(x, y + r * 0.15f))
        drawCircle(Color.White.copy(alpha = 0.22f * a), r * 0.8f, Offset(x, y))
        drawCircle(Color.White.copy(alpha = 0.7f * a), r * 0.28f, Offset(x - r * 0.3f, y - r * 0.3f))
    }

    /** A lens of water: dark rim, light bottom (it flips the light), bright highlight at the top. */
    private fun DrawScope.drop(x: Float, y: Float, r: Float) {
        val tl = Offset(x - r, y - r * 1.25f)
        val sz = Size(r * 2f, r * 2.3f)
        drawOval(Color.Black.copy(alpha = 0.28f), tl + Offset(0f, r * 0.12f), sz)
        val v = view
        if (v != null) {
            lens.reset()
            lens.addOval(androidx.compose.ui.geometry.Rect(tl + Offset(r * 0.08f, r * 0.08f), Size(sz.width - r * 0.16f, sz.height - r * 0.16f)))
            // the whole window squeezed into the drop, turned around like in a real lens
            val k = r * 3.2f / size.width
            clipPath(lens) {
                withTransform({ scale(-k, -k, Offset(x, y - r * 0.1f)) }) {
                    drawImage(v, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
                }
            }
            drawOval(
                Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), Offset(x, y - r * 0.1f), r * 1.2f),
                tl, sz,
            )
            drawCircle(Color.White.copy(alpha = 0.9f), r * 0.2f, Offset(x - r * 0.35f, y - r * 0.6f))
            return
        }
        drawOval(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.34f)), tl.y, tl.y + sz.height),
            tl + Offset(r * 0.12f, r * 0.12f), Size(sz.width - r * 0.24f, sz.height - r * 0.24f),
        )
        drawCircle(Color.White.copy(alpha = 0.85f), r * 0.24f, Offset(x - r * 0.35f, y - r * 0.6f))
    }
}
