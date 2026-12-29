package com.ipvio.stream

/**
 * T-653: what the start of an AVI file says about its index ("idx1", at the very end of the file). Media3 believes the header: an index that
 * is announced but missing ends in an error before the first picture, an index that is not announced is never looked for, so no jump works.
 * Pure rules (no Android), covered by AviIndexLogicTest; used by [AviIndexExtractor].
 */
object AviIndexLogic {
    /** So much of the start is looked at; the headers of an AVI take a few KB. */
    const val HEAD = 64 * 1024
    /** The byte with the "has an index" mark (AVIF_HASINDEX) in the main header, which stands right at the start of the file. */
    const val FLAG_AT = 44
    private const val FLAG = 0x10
    /** The index is looked for behind this many other chunks at most. */
    const val MAX_CHUNKS = 4

    enum class Kind {
        /** Read the file as Media3 does: the header is right as far as can be seen, or not understood. */
        AS_IT_IS,
        /** The film data reaches to the end of the file or beyond it: there is no index, whatever the header says. */
        NO_INDEX,
        /** The header announces none, but there is something behind the film data. */
        LOOK
    }

    /** [end] = first byte behind the film data; [cut] = the file is shorter than its header says. */
    data class Head(val kind: Kind, val end: Long = 0L, val announced: Boolean = false, val cut: Boolean = false)

    fun u32(b: ByteArray, i: Int): Long =
        (b[i].toLong() and 255) or ((b[i + 1].toLong() and 255) shl 8) or ((b[i + 2].toLong() and 255) shl 16) or ((b[i + 3].toLong() and 255) shl 24)

    fun isId(b: ByteArray, i: Int, id: String): Boolean = id.indices.all { b[i + it] == id[it].code.toByte() }

    /** [len] valid bytes from the start of the file in [b]; [fileLength] is -1 when unknown. */
    fun head(b: ByteArray, len: Int, fileLength: Long): Head {
        val asItIs = Head(Kind.AS_IT_IS)
        if (fileLength <= 0L || len < FLAG_AT + 4 || !isId(b, 0, "RIFF") || !isId(b, 24, "avih")) return asItIs
        val announced = b[FLAG_AT].toInt() and FLAG != 0
        var p = 12L
        while (p + 12 <= len) {
            val at = p.toInt()
            val next = p + 8 + u32(b, at + 4)
            if (isId(b, at, "LIST") && isId(b, at + 8, "movi")) return when {
                next + 8 > fileLength -> Head(Kind.NO_INDEX, next, announced, cut = next > fileLength)
                announced -> asItIs
                else -> Head(Kind.LOOK, next)
            }
            p = next
        }
        return asItIs
    }

    /** The mark of the main header with or without an index. */
    fun withMark(b: Byte, index: Boolean): Byte = (if (index) b.toInt() or FLAG else b.toInt() and FLAG.inv()).toByte()
}
