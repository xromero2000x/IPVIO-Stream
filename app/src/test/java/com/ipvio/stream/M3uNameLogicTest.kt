package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** T-153: whole M3U titles with commas; the old rule stays for ids. */
class M3uNameLogicTest {
    @Test fun titleWithCommaIsKeptWhole() {
        val l = """#EXTINF:-1 tvg-name="Twilight" group-title="Films",Twilight, chapitre 2 : Tentation"""
        assertEquals("chapitre 2 : Tentation", M3uNameLogic.legacyName(l))
        assertEquals("Twilight, chapitre 2 : Tentation", M3uNameLogic.title(l))
    }

    @Test fun commaInsideQuotedAttributeIsSkipped() {
        val l = """#EXTINF:-1 tvg-name="Tiger, Dragon" group-title="A, B",Tiger, Dragon"""
        assertEquals("Tiger, Dragon", M3uNameLogic.title(l))
        val single = """#EXTINF:-1 tvg-name='A, B',Title, Part 2"""
        assertEquals("Title, Part 2", M3uNameLogic.title(single))
    }

    @Test fun titleWithoutCommaIsTheSameInstance() {
        val l = """#EXTINF:-1 group-title="News",CNN International"""
        val legacy = M3uNameLogic.legacyName(l)
        assertSame(legacy, M3uNameLogic.title(l, legacy))
        val attrComma = """#EXTINF:-1 tvg-name="x, y",Plain"""
        val lg = M3uNameLogic.legacyName(attrComma)
        assertSame(lg, M3uNameLogic.title(attrComma, lg))
    }

    @Test fun unreadableLineKeepsTheOldRule() {
        // unclosed quote: no safe comma found
        assertEquals("b", M3uNameLogic.title("""#EXTINF:-1 tvg-name="a,b"""))
        // attributes after the first comma: the old rule
        assertEquals("Name", M3uNameLogic.title("""#EXTINF:-1,tvg-logo="x" group-title="y",Name"""))
    }

    @Test fun apostropheInTitleIsText() {
        val l = """#EXTINF:-1 group-title="FR",L'amour, toujours"""
        assertEquals("L'amour, toujours", M3uNameLogic.title(l))
    }

    @Test fun seriesTitleKeepsTheHead() {
        val full = "Law & Order, SVU S01E02"
        val legacy = "SVU S01E02"
        assertEquals("Law & Order, SVU ", M3uNameLogic.seriesTitle(full, legacy, "SVU "))
        assertEquals("SVU ", M3uNameLogic.seriesTitle(legacy, legacy, "SVU "))
    }
}
