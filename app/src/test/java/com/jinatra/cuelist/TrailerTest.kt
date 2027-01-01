package com.jinatra.cuelist

import com.jinatra.cuelist.data.Lookup
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which video a title page offers behind "Watch trailer".
 *
 * TMDB returns everything anybody uploaded, so the picking is the whole job: an official
 * trailer beats an unofficial one, a trailer beats a teaser, and a featurette is never
 * offered at all.
 */
class TrailerTest {

    private fun videos(vararg rows: String): JsonObject =
        Json.parseToJsonElement("""{"videos":{"results":[${rows.joinToString(",")}]}}""")
            as JsonObject

    private fun video(type: String, key: String, official: Boolean = true, site: String = "YouTube") =
        """{"type":"$type","key":"$key","official":$official,"site":"$site"}"""

    @Test fun `no videos at all`() {
        assertEquals("", Lookup.pickTrailer(Json.parseToJsonElement("{}") as JsonObject))
        assertEquals("", Lookup.pickTrailer(videos()))
    }

    @Test fun `an official trailer wins over everything`() {
        val o = videos(
            video("Featurette", "feat"),
            video("Teaser", "teas"),
            video("Trailer", "unoff", official = false),
            video("Trailer", "good"),
        )
        assertEquals("good", Lookup.pickTrailer(o))
    }

    @Test fun `an unofficial trailer beats an official teaser`() {
        val o = videos(video("Teaser", "teas"), video("Trailer", "unoff", official = false))
        assertEquals("unoff", Lookup.pickTrailer(o))
    }

    @Test fun `a teaser is offered when there is no trailer`() {
        assertEquals("teas", Lookup.pickTrailer(videos(video("Teaser", "teas"))))
    }

    /** A featurette behind a button marked trailer is worse than no button. */
    @Test fun `nothing is offered for clips and featurettes`() {
        val o = videos(video("Featurette", "feat"), video("Clip", "clip"), video("Bloopers", "blo"))
        assertEquals("", Lookup.pickTrailer(o))
    }

    /** A Vimeo key in a YouTube address is a broken link. */
    @Test fun `vimeo is passed over`() {
        val o = videos(video("Trailer", "vim", site = "Vimeo"), video("Trailer", "yt"))
        assertEquals("yt", Lookup.pickTrailer(o))
    }

    @Test fun `a video with no key is not offered`() {
        val o = videos("""{"type":"Trailer","key":"","official":true,"site":"YouTube"}""")
        assertEquals("", Lookup.pickTrailer(o))
    }
}
