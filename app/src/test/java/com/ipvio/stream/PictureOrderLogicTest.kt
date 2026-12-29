package com.ipvio.stream

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** T-660: times of B pictures in files that store none. */
class PictureOrderLogicTest {
    private val got = ArrayList<Pair<Long, Long>>()   // start of the picture to its time
    private val order = PictureOrder { p, t -> got += p.start to t }
    private fun pic(start: Int, rank: Int? = null) = PictureOrder.Picture(start.toLong(), 1, 0, rank)
    /** One letter per piece: I, P, B, or - for an empty piece; pieces are 40 apart. */
    private fun run(s: String): Map<Int, Long> {
        got.clear(); order.reset()
        s.forEachIndexed { i, c -> order.piece(i * 40L, if (c == '-') emptyList() else listOf(pic(i, if (c == 'B') 0 else null))) }
        order.flush()
        return got.associate { it.first.toInt() to it.second }
    }

    @Test fun `without B pictures nothing changes`() {
        assertEquals((0..5).associateWith { it * 40L }, run("IPPPIP"))
    }

    @Test fun `a B picture is shown before the picture it was built from`() {
        // stored I P B B P B: shown I B B P B P
        assertEquals(mapOf(0 to 0L, 1 to 120L, 2 to 40L, 3 to 80L, 4 to 200L, 5 to 160L), run("IPBBPB"))
    }

    @Test fun `every time is used once and the data keep their order`() {
        val s = "IPBBPBBPBPPBBIBBPB"
        assertEquals(s.indices.map { it * 40L }, run(s).values.sorted())
        assertEquals(s.indices.map { it.toLong() }, got.map { it.first })
    }

    @Test fun `a picture waits only until the next one shows the order`() {
        order.piece(0, listOf(pic(0))); assertEquals(0, got.size)
        order.piece(40, listOf(pic(1))); assertEquals(1, got.size)
        order.piece(80, listOf(pic(2, 0))); assertEquals(1, got.size)
        order.piece(120, listOf(pic(3))); assertEquals(3, got.size)
    }

    @Test fun `ranks give the order when B pictures build on each other`() {
        order.piece(0, listOf(pic(0)))
        order.piece(40, listOf(pic(1))); order.piece(80, listOf(pic(2, -4))); order.piece(120, listOf(pic(3, -6))); order.piece(160, listOf(pic(4, -2)))
        order.flush()
        assertEquals(mapOf(0L to 0L, 1L to 160L, 2L to 80L, 3L to 40L, 4L to 120L), got.toMap())
    }

    @Test fun `times that are right already stay`() {
        order.piece(0, listOf(pic(0))); order.piece(120, listOf(pic(1))); order.piece(40, listOf(pic(2, 0))); order.piece(80, listOf(pic(3, 0))); order.flush()
        assertEquals(listOf(0L, 120L, 40L, 80L), got.map { it.second })
    }

    @Test fun `two pictures in one piece use the time of the empty piece behind them`() {
        order.piece(0, listOf(pic(0)))
        order.piece(40, listOf(pic(1), pic(2, 0)))
        assertTrue(order.owed)
        order.piece(80, emptyList())
        assertFalse(order.owed)
        order.piece(120, listOf(pic(3))); order.flush()
        assertEquals(mapOf(0L to 0L, 1L to 80L, 2L to 40L, 3L to 120L), got.toMap())
    }

    @Test fun `without the empty piece a time is added`() {
        order.piece(0, listOf(pic(0))); order.piece(40, listOf(pic(1), pic(2, 0))); order.flush()
        assertEquals(mapOf(0L to 0L, 1L to 80L, 2L to 40L), got.toMap())
    }

    @Test fun `a picture that cannot be judged keeps its time`() {
        order.piece(0, listOf(pic(0))); order.asItIs(40, pic(1)); order.piece(80, listOf(pic(2))); order.flush()
        assertEquals(listOf(0L, 40L, 80L), got.map { it.second })
    }

    @Test fun `after a jump nothing of the old place is left`() {
        order.piece(0, listOf(pic(0))); order.reset(); order.flush()
        assertTrue(got.isEmpty())
        order.piece(9_000, listOf(pic(9))); order.flush()
        assertEquals(listOf(9L to 9_000L), got)
    }

    @Test fun `a damaged file with endless B pictures does not wait for ever`() {
        order.piece(0, listOf(pic(0)))
        for (i in 1..100) order.piece(i * 40L, listOf(pic(i, 0)))
        assertTrue(got.size > 80)
    }

    @Test fun `the bytes of an MPEG-4 picture say what it is`() {
        assertArrayEquals(intArrayOf(0, 1, 2, 3), intArrayOf(0x10, 0x50, 0x90, 0xD0).map { Mpeg4Logic.kind(it.toByte()) }.toIntArray())
        val b = byteArrayOf(9, 0, 0, 1, 0xB6.toByte(), 0x50)
        assertEquals(1, Mpeg4Logic.find(b, b.size, Mpeg4Logic.PICTURE))
        assertEquals(-1, Mpeg4Logic.find(b, 5, Mpeg4Logic.PICTURE))   // the byte behind the mark is missing
    }

    @Test fun `packed files are known by the name of the encoder`() {
        fun named(s: String) = (byteArrayOf(0, 0, 1, 0xB0.toByte(), 1, 0, 0, 1, 0xB2.toByte()) + s.toByteArray() + byteArrayOf(0, 0, 1, 0xB6.toByte(), 0)).let { Mpeg4Logic.packed(it, it.size) }
        assertTrue(named("DivX503b1393p"))
        assertTrue(named("DivX503Build1393p"))
        assertFalse(named("DivX503b1393"))
        assertFalse(named("XviD0046"))
        assertFalse(named("Lavc60.31.102"))
    }

    @Test fun `H264 numbers become ranks`() {
        val o = H264Order(32)
        assertNull(o.rank(0, true)); assertNull(o.rank(8, false)); assertEquals(-4, o.rank(4, false)); assertEquals(-6, o.rank(2, false))
        assertNull(o.rank(14, false)); assertEquals(-2, o.rank(12, false)); assertNull(o.rank(26, false))
        assertNull(o.rank(2, false)); assertEquals(-2, o.rank(0, false))   // the numbers start over
        o.jumped(); assertNull(o.rank(30, false)); assertNull(o.rank(2, false))
    }
}
