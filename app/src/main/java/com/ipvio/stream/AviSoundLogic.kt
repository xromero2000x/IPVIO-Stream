package com.ipvio.stream

/**
 * T-656: what an AVI header says about sound and picture where Media3 does not understand it, although the content is one it can play: the
 * "extensible" sound header (written for more than two channels), MP2 sound, and other names for known picture formats. Such a stream was
 * left out without a word. Pure rules (no Android), covered by AviSoundLogicTest; used by [AviIndexExtractor].
 */
object AviSoundLogic {
    /** Sound whose pieces have to be cut into whole frames. */
    enum class Sound { AC3, MPEG, DTS }

    /** Picture formats, by what a picture says about its order (T-660): MPEG-4 and H.264 can hold B pictures, [MS] (DivX 3) not, [WHOLE] = every picture is one of its own. */
    enum class Picture { MPEG4, H264, MS, WHOLE }

    /** [patch] = bytes of the header to replace, by position in the file; [sound] by stream number; [picture] too; [setUp] = what an MPEG-4 decoder needs first, where it stands in the header; [notes] for Diagnostics. */
    class Fix(val patch: Map<Long, Byte>, val sound: Map<Int, Sound>, val notes: List<String>, val picture: Map<Int, Picture> = emptyMap(), val setUp: Map<Int, ByteArray> = emptyMap())

    private const val EXTENSIBLE = 0xFFFE
    private const val MP2 = 0x50
    private const val MP3 = 0x55
    private const val AC3 = 0x2000
    private const val DTS = 0x2001
    /** PCM, MP3, AC-3, DTS: what Media3 reads. AAC (0xFF) is not in it: its set-up data stand elsewhere in the extensible header. */
    private val INSIDE = setOf(1, MP2, MP3, AC3, DTS)
    private val KNOWN = setOf(1, MP3, 0xFF, AC3, DTS)

    /** Names Media3 knows, exactly as written. */
    private val PICTURE = setOf("MP42", "MP43", "H264", "avc1", "AVC1", "3VID", "divx", "DIVX", "DX50", "FMP4", "xvid", "XVID", "MJPG", "mjpg")
    /** Other names of the same formats, in capitals. */
    private val SAME = mapOf(
        "DIV3" to "MP43", "DIV4" to "MP43", "DIV5" to "MP43", "DIV6" to "MP43", "MP43" to "MP43", "MPG3" to "MP43", "AP41" to "MP43", "COL1" to "MP43",
        "DIV2" to "MP42", "MP42" to "MP42",
        "XVID" to "XVID", "DIVX" to "XVID", "DX50" to "XVID", "FMP4" to "XVID", "MP4V" to "XVID", "M4S2" to "XVID",
        "H264" to "H264", "X264" to "H264", "AVC1" to "H264", "MJPG" to "MJPG"
    )

    /** The picture format behind a name in a header, or null. */
    fun picture(name: String): Picture? = when (SAME[name.uppercase()] ?: if (name == "3VID") "MP43" else null) {
        "XVID" -> Picture.MPEG4
        "H264" -> Picture.H264
        "MP42", "MP43" -> Picture.MS
        "MJPG" -> Picture.WHOLE
        else -> null
    }

    /** DivX 3 comes in two kinds that need different decoders. */
    fun isMp42(name: String): Boolean = SAME[name.uppercase()] == "MP42"

    /** The set-up data behind the 40 bytes of a picture header [b], or null when there are none that a decoder understands. */
    fun setUp(b: ByteArray): ByteArray? =
        if (b.size > 44 && b[40].toInt() == 0 && b[41].toInt() == 0 && (b[42].toInt() == 1 || (b[42].toInt() == 0 && b[43].toInt() == 1))) b.copyOfRange(40, b.size) else null

    private fun u16(b: ByteArray, i: Int): Int = (b[i].toInt() and 255) or ((b[i + 1].toInt() and 255) shl 8)

    /** [len] valid bytes from the start of the file in [b]. */
    fun look(b: ByteArray, len: Int): Fix {
        val patch = HashMap<Long, Byte>()
        val sound = HashMap<Int, Sound>()
        val notes = ArrayList<String>()
        val picture = HashMap<Int, Picture>()
        val setUp = HashMap<Int, ByteArray>()
        fun put(at: Int, bytes: List<Byte>) = bytes.forEachIndexed { i, v -> if (b[at + i] != v) patch[(at + i).toLong()] = v }
        var p = 12L
        var stream = -1
        var kind = ""
        if (len < 12 || !AviIndexLogic.isId(b, 0, "RIFF")) return Fix(patch, sound, notes)
        while (p + 12 <= len) {
            val at = p.toInt()
            val size = AviIndexLogic.u32(b, at + 4)
            if (AviIndexLogic.isId(b, at, "LIST")) {
                if (AviIndexLogic.isId(b, at + 8, "movi")) break
                if (AviIndexLogic.isId(b, at + 8, "strl")) { stream++; kind = "" }
                p += 12
                continue
            }
            if (AviIndexLogic.isId(b, at, "strh")) kind = String(b, at + 8, 4, Charsets.ISO_8859_1)
            if (AviIndexLogic.isId(b, at, "strf") && at + 8 + size <= len) {
                if (kind == "auds" && size >= 14) {
                    var tag = u16(b, at + 8)
                    if (tag == EXTENSIBLE && size >= 40) u16(b, at + 8 + 24).let { if (it in INSIDE) tag = it }
                    if (tag == MP2 || tag == MP3) sound[stream] = Sound.MPEG else if (tag == AC3) sound[stream] = Sound.AC3 else if (tag == DTS) sound[stream] = Sound.DTS
                    val name = if (tag == MP2) MP3 else tag   // the frames say themselves which of the two they are
                    if (name in KNOWN) put(at + 8, listOf(name.toByte(), (name shr 8).toByte()))
                    else notes += "AVI: sound format 0x" + tag.toString(16) + " cannot be read"
                } else if (kind == "vids" && size >= 20) {
                    val raw = String(b, at + 24, 4, Charsets.ISO_8859_1)
                    val same = SAME[raw.uppercase()]
                    picture(raw)?.let { picture[stream] = it }
                    // Programs that copy a film into an AVI leave the set-up data here only, others repeat them in the film
                    if (picture[stream] == Picture.MPEG4) setUp(b.copyOfRange(at + 8, at + 8 + size.toInt()))?.let { setUp[stream] = it }
                    if (raw !in PICTURE && same != null) put(at + 24, same.map { it.code.toByte() })
                    else if (raw !in PICTURE) notes += "AVI: picture format " + raw.map { if (it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z') it else '?' }.joinToString("") + " cannot be read"
                }
            }
            p += 8 + size + (size and 1)
        }
        return Fix(patch, sound, notes, picture, setUp)
    }
}

/**
 * T-656: cuts a stream of sound bytes into whole frames, however the pieces of the file are cut. [sizeAt] gives the size of the frame that
 * begins at a place (0 or less = none begins there) and needs [head] bytes. A frame found by searching only counts when another one follows it, because
 * its two or three marking bytes also occur by chance inside other frames.
 */
class SoundFrames(private val head: Int, private val sizeAt: (ByteArray, Int) -> Int) {
    private var b = ByteArray(16 * 1024)
    private var n = 0
    private var locked = false

    fun reset() { n = 0; locked = false }

    fun add(data: ByteArray, length: Int, frame: (ByteArray, Int, Int) -> Unit) {
        if (n + length > b.size) b = b.copyOf(maxOf(b.size * 2, n + length))
        System.arraycopy(data, 0, b, n, length)
        n += length
        var p = 0
        while (p + head <= n) {
            val size = sizeAt(b, p)
            if (size < head) { p++; locked = false; continue }
            if (p + size > n) break
            if (!locked) {
                if (p + size + head > n) break
                if (sizeAt(b, p + size) < head) { p++; continue }
                locked = true
            }
            frame(b, p, size)
            p += size
        }
        System.arraycopy(b, p, b, 0, n - p)
        n -= p
    }
}
