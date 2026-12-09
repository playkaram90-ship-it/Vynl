package app.vynl.music

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max

/**
 * Reads how loud the music is right now (bass + a few frequency bands) from the phone's audio output,
 * so the light around the record can move with the beat. Nothing is recorded or stored: Android only
 * hands over the current loudness numbers. Needs the audio permission; without it the app uses a
 * gentle simulated pulse instead.
 */
object BeatHub {
    const val BANDS = 32
    private var viz: Visualizer? = null
    private var users = 0

    private val _bands = MutableStateFlow(FloatArray(BANDS))
    val bands: StateFlow<FloatArray> = _bands.asStateFlow()
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()
    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()

    private val peak = FloatArray(BANDS) { 1f }
    private val smooth = FloatArray(BANDS)

    fun hasPermission(context: Context) =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun acquire(context: Context) {
        users++
        if (viz != null || !hasPermission(context)) return
        viz = runCatching {
            Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, w: ByteArray?, rate: Int) {}
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, rate: Int) { if (fft != null) onFft(fft) }
                }, (Visualizer.getMaxCaptureRate() * 2 / 3), false, true)
                enabled = true
            }
        }.getOrNull()
        _working.value = viz != null
    }

    fun release() {
        users = (users - 1).coerceAtLeast(0)
        if (users > 0) return
        runCatching { viz?.enabled = false; viz?.release() }
        viz = null
        _working.value = false
        _level.value = 0f
    }

    private fun onFft(fft: ByteArray) {
        val n = fft.size / 2
        if (n < 8) return
        val out = FloatArray(BANDS)
        // logarithmic bands: a lot of detail in the bass, less in the highs
        val maxBin = n - 1
        for (b in 0 until BANDS) {
            val lo = max(1, (Math.pow(maxBin.toDouble(), b / BANDS.toDouble())).toInt())
            val hi = max(lo + 1, (Math.pow(maxBin.toDouble(), (b + 1) / BANDS.toDouble())).toInt()).coerceAtMost(maxBin)
            var sum = 0f
            for (k in lo until hi) sum += hypot(fft[2 * k].toFloat(), fft[2 * k + 1].toFloat())
            val mag = ln(1f + sum / (hi - lo))
            peak[b] = max(peak[b] * 0.995f, max(mag, 0.5f))
            val v = (mag / peak[b]).coerceIn(0f, 1f)
            smooth[b] = if (v > smooth[b]) v else smooth[b] * 0.82f + v * 0.18f
            out[b] = smooth[b]
        }
        _bands.value = out
        _level.value = (out[0] + out[1] + out[2] + out[3]) / 4f
    }
}
