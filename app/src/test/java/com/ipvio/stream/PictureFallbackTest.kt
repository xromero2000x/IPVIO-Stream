package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** T-086: the first available picture among channel variants, series episodes and duplicate movies. */
class PictureFallbackTest {
    private fun ch(id: String, title: String, logo: String?) = Item(id, Kind.LIVE, title, null, "http://h/live/u/p/$id.ts", logo, "FR")
    private fun mv(id: String, logo: String?) = Item(id, Kind.MOVIE, "Dune", 2021, "http://h/movie/u/p/$id.mkv", logo, "FR")

    @Test fun bundle_bestVariantWithoutLogo_takesLogoOfAnother() {
        val r = LiveBundleLogic.bundle(listOf(ch("1", "TF1 4K", null), ch("2", "TF1 HD", "http://p/tf1.png")))
        assertEquals(1, r.list.size)
        assertEquals("1", r.list[0].id)
        assertEquals("http://p/tf1.png", r.list[0].logo)
    }

    @Test fun withLogoOf_keepsOwnLogoAndObject() {
        val a = ch("1", "TF1 4K", "http://p/own.png")
        assertSame(a, LiveBundleLogic.withLogoOf(a, listOf(a, ch("2", "TF1 HD", "http://p/other.png"))))
    }

    @Test fun withLogoOf_noLogoAnywhere_staysWithout() {
        val a = ch("1", "TF1 4K", null)
        assertNull(LiveBundleLogic.withLogoOf(a, listOf(a, ch("2", "TF1 HD", " "))).logo)
    }

    @Test fun duplicates_firstKeptTakesLaterPicture() {
        val out = PlaylistLogic.firstPerKeyWithLogo(listOf(mv("a", null), mv("b", "http://p/dune.jpg"), mv("c", "http://p/x.jpg"))) { it.mk }
        assertEquals(1, out.size)
        assertEquals("a", out[0].id)
        assertEquals("http://p/dune.jpg", out[0].logo)
    }

    @Test fun duplicates_firstWithPictureUnchanged() {
        val first = mv("a", "http://p/a.jpg")
        val out = PlaylistLogic.firstPerKeyWithLogo(listOf(first, mv("b", "http://p/b.jpg"))) { it.mk }
        assertSame(first, out[0])
    }

    @Test fun series_takesFirstEpisodePictureFound() {
        val m3u = """#EXTM3U
#EXTINF:-1 tvg-logo="" group-title="FR NETFLIX",Lupin S01 E01
http://h/series/u/p/1.mkv
#EXTINF:-1 tvg-logo="http://p/lupin.jpg" group-title="FR NETFLIX",Lupin S01 E02
http://h/series/u/p/2.mkv
#EXTINF:-1 tvg-logo="http://p/other.jpg" group-title="FR NETFLIX",Lupin S01 E03
http://h/series/u/p/3.mkv
"""
        val s = M3uParser.parse(m3u).single { it.kind == Kind.SERIES }
        assertEquals("http://p/lupin.jpg", s.logo)
    }
}
