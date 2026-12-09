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
    private const val FADE_MS = 30_000L

    fun start(context: Context, minutes: Int) {
        cancel()
        val end = SystemClock.elapsedRealtime() + minutes * 60_000L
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
    }

    /** Minutes left, rounded up, or null. */
    fun minutesLeft(now: Long = SystemClock.elapsedRealtime()): Int? {
        val e = _endAt.value ?: return null
        if (e == AFTER_SONG) return null
        return (((e - now).coerceAtLeast(0) + 59_999) / 60_000).toInt()
    }

    private suspend fun fadeAndPause(context: Context) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val start = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
        try {
            if (am != null && start > 0) {
                val steps = start.coerceAtMost(30)
                for (i in 1..steps) {
                    delay(FADE_MS / steps)
                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, start - (start * i / steps), 0) }
                }
            } else delay(FADE_MS)
            MediaHub.pause()
            delay(800)
        } finally {
            if (am != null && start > 0) runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, start, 0) }
            _endAt.value = null
        }
    }
}
