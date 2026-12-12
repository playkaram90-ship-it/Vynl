package app.vynl

import app.vynl.music.YtLounge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Reading YouTube's remote-control messages (the same ones a phone gets when it is linked with the TV). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YtLoungeTest {
    private fun feed(vararg chunks: String) {
        val lines = chunks.flatMap { c -> listOf((c.length + 1).toString(), c) }
        YtLounge.parseChunks(lines.iterator())
    }

    @Test fun nowPlayingAndPause() {
        var changes = 0
        YtLounge.onChange = { changes++ }
        feed("""[[0,["c","SID1","",8]],[1,["S","gs1"]]]""")
        feed("""[[2,["nowPlaying",{"videoId":"abc123","currentTime":"12.5","duration":"241.0","state":"1"}]]]""")
        assertEquals("abc123", YtLounge.videoId)
        assertTrue(YtLounge.isPlaying)
        assertEquals(12_500L, YtLounge.positionMs())
        feed("""[[3,["onStateChange",{"currentTime":"20","state":"2","duration":"241"}]]]""")
        assertFalse(YtLounge.isPlaying)
        assertEquals(20_000L, YtLounge.positionMs())
        assertEquals(2, changes)
        YtLounge.onChange = null
    }

    /** Several messages in one piece, the JSON over several lines, and a length that is off (emoji). */
    @Test fun sturdyReading() {
        val lines = listOf(
            "999",
            """[[4,["noop"]]""",
            """,[5,["nowPlaying",{"videoId":"xyz","currentTime":"1","state":"3"}]]""",
            "]",
            "40",
            """[[6,["onStateChange",{"state":"1","currentTime":"2"}]]]""",
        )
        YtLounge.parseChunks(lines.iterator())
        assertEquals("xyz", YtLounge.videoId)
        assertTrue(YtLounge.isPlaying)
        assertEquals(2_000L, YtLounge.positionMs())
    }

    @Test fun advertIsNotPlaying() {
        feed("""[[7,["nowPlaying",{"videoId":"ad1","currentTime":"0","state":"1081"}]]]""")
        assertFalse(YtLounge.isPlaying)
        feed("""[[8,["nowPlaying",{}]]]""")
        assertEquals(null, YtLounge.videoId)
        assertFalse(YtLounge.isPlaying)
    }

    @Test fun songNames() {
        assertEquals("Tamally Maak" to "Amr Diab", YtLounge.splitTitle("Tamally Maak", "Amr Diab - Topic"))
        assertEquals("Kifak Inta" to "Fairuz", YtLounge.splitTitle("Fairuz - Kifak Inta (Official Video)", "Fairuz Official"))
        assertEquals("Get Lucky" to "Daft Punk", YtLounge.splitTitle("Get Lucky (Official Audio)", "DaftPunkVEVO".let { "Daft Punk" }))
    }
}
