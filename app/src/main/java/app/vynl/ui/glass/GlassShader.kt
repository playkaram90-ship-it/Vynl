package app.vynl.ui.glass

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * What the device can do for the glass:
 * - [shaders]: AGSL (Android 13+) for the lens gloss and the slight bending of the light at the edges
 * - [blur]: live blur of what is behind the glass (Android 12+; switched off on TVs - their chips are weak -
 *   on low-memory devices and when the user turned it off). Without it the glass is tinted instead.
 */
object GlassCaps {
    /** Tests and the screensaver can turn the expensive parts off. */
    @Volatile var forceSimple = false

    val shaders: Boolean get() = !forceSimple && Build.VERSION.SDK_INT >= 33

    fun blur(context: Context, userWants: Boolean): Boolean {
        if (forceSimple || !userWants || Build.VERSION.SDK_INT < 31) return false
        if (app.vynl.ui.Tv.isTv(context)) return false
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        return am?.isLowRamDevice != true
    }
}

/** Signed distance to a rounded rectangle, shared by both shaders. */
private const val SD_ROUND_RECT = """
float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}
"""

/**
 * Lens gloss on top of the glass: a bright rim that is strongest on the side facing the light (top left)
 * and fades inwards, plus a soft oval highlight near the top - like light caught in a curved glass edge.
 * Output is premultiplied white, drawn over the content.
 */
private const val GLOSS_SRC = """
uniform float2 size;
uniform float radius;
uniform float strength;
$SD_ROUND_RECT
half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 p = coord - c;
    float d = sdRoundRect(p, c, radius);
    if (d > 0.0) return half4(0.0);
    float inside = -d;
    float band = exp(-inside / max(4.0, min(size.x, size.y) * 0.10));
    float2 n = normalize(p + float2(0.0001, 0.0001));
    float facing = dot(n, normalize(float2(-1.0, -1.25))) * 0.5 + 0.5;
    float rim = band * mix(0.18, 1.0, facing * facing);
    float2 hp = (coord / size - float2(0.30, 0.10)) * float2(1.0, 2.4);
    float hl = exp(-dot(hp, hp) * 7.0);
    float a = clamp((rim * 0.30 + hl * 0.10) * strength, 0.0, 1.0);
    return half4(a, a, a, a);
}
"""

/**
 * Bends what is seen through the glass a little near its edges (it is sampled from slightly further
 * inside), so the background seems to curve into the rim like through thick glass.
 */
private const val REFRACT_SRC = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float depth;
$SD_ROUND_RECT
half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 p = coord - c;
    float d = sdRoundRect(p, c, radius);
    float inside = max(-d, 0.0);
    float edge = 1.0 - smoothstep(0.0, depth * 3.5, inside);
    float2 e = float2(1.0, 0.0);
    float2 g = float2(sdRoundRect(p + e.xy, c, radius) - sdRoundRect(p - e.xy, c, radius),
                      sdRoundRect(p + e.yx, c, radius) - sdRoundRect(p - e.yx, c, radius));
    float2 n = normalize(g + float2(0.0001, 0.0001));
    float2 src = coord - n * edge * edge * depth;
    return content.eval(src);
}
"""

/** Gloss brush for one surface size. Create it once per size (it compiles the shader). */
@RequiresApi(33)
class GlossShader {
    private val shader = RuntimeShader(GLOSS_SRC)
    val brush = ShaderBrush(shader)

    fun update(w: Float, h: Float, radiusPx: Float, strength: Float) {
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("radius", radiusPx.coerceAtMost(minOf(w, h) / 2f))
        shader.setFloatUniform("strength", strength)
    }
}

/** Edge refraction as a layer effect for the glass background. */
@RequiresApi(33)
class RefractShader {
    private val shader = RuntimeShader(REFRACT_SRC)

    fun effect(w: Float, h: Float, radiusPx: Float, depthPx: Float): androidx.compose.ui.graphics.RenderEffect {
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("radius", radiusPx.coerceAtMost(minOf(w, h) / 2f))
        shader.setFloatUniform("depth", depthPx)
        return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}
