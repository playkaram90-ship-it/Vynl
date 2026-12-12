package app.vynl.music

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Schlaf-Timer: after the chosen time the music gets quieter over 30 seconds, then pauses
 * (and the volume goes back to where it was, for next time). "Nach diesem Lied" waits for the song to end.
 */
object SleepTimer {
    private val scope = MainScope()
    private var job: Job? = null

    /** End time (elapsedRealtime), -1 = after the current song, null = off. */
    private val _endAt = MutableStateFlow<Long?>(null)
    val endAt: StateFlow<Long?> = _endAt.asStateFlow()

    const val AFTER_SONG = -1L

    /** When the running timer was started (elapsedRealtime), to draw how much of it is left. */
    private var startAt = 0L

    /** Share of the timer still left (1 = just started), null when no timer with an end time runs. */
    fun remainingFraction(now: Long = SystemClock.elapsedRealtime()): Float? {
        val e = _endAt.value ?: return null
        if (e == AFTER_SONG || e <= startAt) return null
        return ((e - now).toFloat() / (e - startAt)).coerceIn(0f, 1f)
    }

    /**
     * Schlaf-Modus: start and end of the evening (elapsedRealtime). While it runs the record turns slower and
     * slower, the light goes down and gets warmer, stars come out; the music fades over the last minutes.
     */
    data class Dream(val start: Long, val end: Long, val done: Boolean = false) {
        fun progress(now: Long = SystemClock.elapsedRealtime()) = if (done) 1f else ((now - start).toFloat() / (end - start).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    private val _dream = MutableStateFlow<Dream?>(null)
    val dream: StateFlow<Dream?> = _dream.asStateFlow()

    fun startDream(context: Context, minutes: Int) {
        cancel()
        val now = SystemClock.elapsedRealtime()
        val end = now + minutes * 60_000L
        startAt = now
        _endAt.value = end
        _dream.value = Dream(now, end)
        val fade = minOf(180_000L, minutes * 60_000L / 3)
        job = scope.launch {
            delay((end - SystemClock.elapsedRealtime() - fade).coerceAtLeast(0))
            fadeAndPause(context.applicationContext, fade)
            _dream.value = _dream.value?.copy(done = true)
        }
    }

    fun setDreamForTest(d: Dream?) { _dream.value = d }

    /** "Gute Nacht" screen away (tap). */
    fun dismissDream() { if (_dream.value?.done == true) _dream.value = null }
    private const val FADE_MS = 30_000L

    fun start(context: Context, minutes: Int) {
        cancel()
        startAt = SystemClock.elapsedRealtime()
        val end = startAt + minutes * 60_000L
        _endAt.value = end
        job = scope.launch {
            delay((end - SystemClock.elapsedRealtime() - FADE_MS).coerceAtLeast(0))
            fadeAndPause(context.applicationContext)
        }
    }

    fun afterThisSong() {
        cancel()
        val key = MediaHub.state.value.track?.key ?: return
        _endAt.value = AFTER_SONG
        job = scope.launch {
            MediaHub.state.first { it.track?.key != key }
            MediaHub.pause()
            _endAt.value = null
        }
    }

    fun cancel() {
        job?.cancel(); job = null
        _endAt.value = null
        _dream.value = null
    }

    /** Minutes left, rounded up, or null. */
    fun minutesLeft(now: Long = SystemClock.elapsedRealtime()): Int? {
        val e = _endAt.value ?: return null
        if (e == AFTER_SONG) return null
        return (((e - now).coerceAtLeast(0) + 59_999) / 60_000).toInt()
    }

    private suspend fun fadeAndPause(context: Context, fadeMs: Long = FADE_MS) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val start = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        try {
            if (am != null && start > 0) {
                val steps = start.coerceAtMost(30)
                for (i in 1..steps) {
                    delay(fadeMs / steps)
                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, start - (start * i / steps), 0) }
                }
            } else delay(fadeMs)
            MediaHub.pause()
            delay(800)
        } finally {
            if (am != null && start > 0) runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, start, 0) }
            _endAt.value = null
        }
    }
}
