package app.vynl

import app.vynl.lyrics.Names
import app.vynl.ui.isRtl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NamesTest {
    @Test fun youtubeNoise() {
        assertEquals("Tamally Maak" to "Amr Diab", Names.clean("Tamally Maak (Official Video)", "Amr Diab VEVO"))
        assertEquals("Blinding Lights" to "The Weeknd", Names.clean("Blinding Lights [Official Lyric Video]", "The Weeknd - Topic"))
        assertEquals("Levitating" to "Dua Lipa", Names.clean("Levitating (feat. DaBaby)", "Dua Lipa"))
    }

    @Test fun titleVariants() {
        val v = Names.titleVariants("NARI NARI NARI / ناري ناري ناري")
        assertTrue(v.contains("NARI NARI NARI") && v.contains("ناري ناري ناري"))
        assertTrue(Names.titleVariants("Yesterday - Remastered 2009").contains("Yesterday"))
        assertEquals(listOf("24/7"), Names.titleVariants("24/7"))
    }

    @Test fun artistInTitle() {
        assertEquals("Get Lucky" to "Daft Punk", Names.clean("Daft Punk - Get Lucky (Official Audio)", "Daft Punk"))
    }

    @Test fun arabic() {
        val (t, a) = Names.clean("تملي معاك (فيديو كليب)", "عمرو دياب")
        assertEquals("تملي معاك", t)
        assertEquals("عمرو دياب", a)
    }

    @Test fun similarity() {
        assertTrue(Names.similarity("Get Lucky", "get lucky") > 0.99)
        assertTrue(Names.similarity("Get Lucky", "Harder Better Faster") < 0.2)
    }

    @Test fun direction() {
        assertTrue(isRtl("حبيبي يا نور العين"))
        assertTrue(isRtl("  (♪) حبيبي"))
        assertFalse(isRtl("Like the legend of the phoenix"))
        assertFalse(isRtl("♪ ♪ ♪"))
    }
}
