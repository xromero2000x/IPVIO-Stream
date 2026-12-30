package com.ipvio.stream

import org.junit.Assert.*
import org.junit.Test

/** T-722: two connections of one channel become one stream. */
class TsJoinTest {
    private var t = 0L
    private val holes = ArrayList<Long>()
    private fun join() = TsJoin({ t }) { holes += it }

    private fun out(j: TsJoin): List<Int> { val b = ByteArray(j.waiting); j.take(b, 0, b.size); return b.toList().chunked(188).map(TestTs::number) }
    private fun put(j: TsJoin, s: List<ByteArray>, piece: Int = 1316) { val all = s.fold(ByteArray(0)) { a, b -> a + b }; var i = 0; while (i < all.size) { val n = minOf(piece, all.size - i); j.put(all.copyOfRange(i, i + n), n); i += n } }

    @Test fun oneConnection_passesUnchanged_inAnyPieces() {
        for (piece in listOf(1, 100, 188, 1316, 5000)) { val j = join(); put(j, TestTs.packets(0, 300), piece); assertEquals((0 until 300).toList(), out(j)) }
    }

    @Test fun repeatedPart_isDroppedToThePacket() {
        val j = join(); put(j, TestTs.packets(0, 517)); j.begin(); put(j, TestTs.packets(203, 900))
        assertEquals((0 until 900).toList(), out(j)); assertTrue(holes.isEmpty())
    }

    @Test fun manyEnds_leaveNoTrace() {
        val j = join(); var at = 0
        for (end in listOf(310, 555, 556, 1200, 1301)) { put(j, TestTs.packets(maxOf(0, at - 150), end)); j.begin(); at = end }
        put(j, TestTs.packets(1200, 1500))
        assertEquals((0 until 1500).toList(), out(j))
    }

    @Test fun missingPart_isTold_soundGoesOn_pictureWaitsForACompleteOne() {
        val j = join(); put(j, TestTs.packets(0, 500)); out(j); j.begin(); put(j, TestTs.packets(1050, 1600))
        val o = out(j)
        assertEquals(1, holes.size); assertEquals(550 * TestTs.MS_PER_PACKET.toDouble(), holes[0] / 1000.0, 120.0)
        val key = (1050 until 1600).first { it % TestTs.GOP == 0 }
        assertTrue(o.filter { it % 4 != 0 }.first() < key)   // sound
        assertEquals(key, o.first { it % 4 == 0 })
        assertEquals((key until 1600).toList(), o.filter { it >= key })
    }

    @Test fun anotherClock_dropsNothingButThePictureWithoutAStart() {
        val j = join(); put(j, TestTs.packets(100_000, 100_400)); out(j); j.begin(); put(j, TestTs.packets(0, 400))
        val o = out(j)
        assertTrue(holes.isEmpty()); assertEquals(0, o.first { it % 4 == 0 } % TestTs.GOP); assertTrue(o.last() == 399)
    }

    @Test fun clockOverItsEnd_isTheSameClock() {
        val top = TsJoin.WRAP / TestTs.TICKS_PER_PACKET
        assertEquals(20L, TsJoin.ahead(10, TsJoin.WRAP - 10)); assertEquals(-20L, TsJoin.ahead(TsJoin.WRAP - 10, 10))
        val base = (top - 200).toInt()
        val j = join(); put(j, TestTs.packets(base, base + 400)); j.begin(); put(j, TestTs.packets(base + 100, base + 700))
        assertEquals((base until base + 700).toList(), out(j)); assertTrue(holes.isEmpty())
    }

    @Test fun serverThatIsBehind_isShownTwiceRatherThanWaitedFor() {
        val j = join(); put(j, TestTs.packets(0, 2000)); out(j); j.begin()
        put(j, TestTs.packets(500, 600)); assertEquals(emptyList<Int>(), out(j))
        t += TsJoin.SEEK_MS + 1; put(j, TestTs.packets(600, 1100))
        assertTrue(out(j).last() == 1099)
    }

    @Test fun otherNumbers_canNotBeJoined() {
        val j = join(); put(j, TestTs.packets(0, 400)); j.begin(); put(j, TestTs.packets(900, 950, picture = 0x300)); assertFalse(j.broken)
        t += TsJoin.KEY_MS + 1; put(j, TestTs.packets(950, 1000, picture = 0x300)); assertTrue(j.broken)
    }

    @Test fun noTransportStream_isGivenOutAsItIs() {
        val j = join(); val b = ByteArray(4000) { (it * 7).toByte() }; j.put(b, b.size); assertFalse(j.ts)
        val o = ByteArray(4000); assertEquals(4000, j.take(o, 0, 4000)); assertArrayEquals(b, o)
    }

    @Test fun beginningInsideAPacket_isFound() {
        val j = join(); val b = TestTs.packets(0, 20).fold(ByteArray(0)) { a, c -> a + c }.copyOfRange(77, 20 * 188); j.put(b, b.size)
        assertTrue(j.ts); assertEquals((1 until 20).toList(), out(j))
    }
}

/** A small channel: every fourth packet is picture (a complete one every [GOP] packets), the others sound; the clock stands in every eighth packet. */
internal object TestTs {
    const val GOP = 200; const val MS_PER_PACKET = 5L; const val TICKS_PER_PACKET = MS_PER_PACKET * TsJoin.TICKS_MS
    fun number(p: List<Byte>): Int = (184..187).fold(0) { a, i -> (a shl 8) or (p[i].toInt() and 0xFF) }
    fun packets(from: Int, to: Int, picture: Int = 0x100): List<ByteArray> = (from until to).map { n ->
        val video = n % 4 == 0; val clock = n % 8 == 0; val pid = if (video) picture else 0x101; val p = ByteArray(188) { 0xFF.toByte() }
        p[0] = 0x47; p[1] = ((if (video) 0x40 else 0) or (pid shr 8)).toByte(); p[2] = pid.toByte(); p[3] = if (clock) 0x30 else 0x10
        var i = 4
        if (clock) { val c = (n * TICKS_PER_PACKET) % TsJoin.WRAP; val b = c / 300; val e = c % 300
            p[4] = 7; p[5] = 0x10; p[6] = (b shr 25).toByte(); p[7] = (b shr 17).toByte(); p[8] = (b shr 9).toByte(); p[9] = (b shr 1).toByte(); p[10] = (((b and 1) shl 7) or 0x7E or (e shr 8)).toByte(); p[11] = e.toByte(); i = 12 }
        if (video) for (x in intArrayOf(0, 0, 1, 0xE0, 0, 0, 0x80, 0x80, 0, 0, 0, 1, 9, 0x10, 0, 0, 1, if (n % GOP == 0) 0x67 else 0x41)) p[i++] = x.toByte()
        for (k in 0..3) p[184 + k] = (n shr (24 - 8 * k)).toByte()
        p
    }
}
