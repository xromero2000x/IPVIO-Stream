package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * T-708: older GPUs (Mali-400, Mali-450) calculate with 16 bit in the fragment shader, too coarse for a place in a Full HD picture. The app decoder must
 * therefore hand the places over ready made. Looks at the source and at both built libraries, so a library that was not built again is noticed.
 */
class PictureShaderTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "native/picture-decoder").isDirectory }
    private val libraries = listOf("arm64-v8a", "armeabi-v7a").map { File(root, "app/src/main/jniLibs/$it/libipviocodec.so").readBytes().toString(Charsets.ISO_8859_1) }

    @Test fun `the fragment shader reads the picture only at places handed over`() {
        val source = File(root, "native/picture-decoder/decoder.c").readText()
        val reads = Regex("""texture2D\(\w+, ([^)]*)\)""").findAll(source).map { it.groupValues[1] }.toList()
        assertEquals(listOf("above", "below", "t", "t"), reads)
    }

    @Test fun `both libraries hold the same drawing as the source`() {
        for (l in libraries) {
            assertTrue(l.contains("above = t - n; below = t + n;"))
            assertTrue(l.contains("texture2D(y, above).r + texture2D(y, below).r"))
            assertFalse(l.contains("texture2D(y, t - n)"))
        }
    }

    @Test fun `with 16 bit places in a Full HD picture move by almost half a column, with 24 bit they stay`() {
        fun moved(bits: Int, width: Int): Double = (0 until width).maxOf { x ->
            val place = (x + 0.5) / width
            val steps = Math.pow(2.0, bits - Math.floor(Math.log(place) / Math.log(2.0)))
            Math.abs(Math.round(place * steps) / steps - place) * width
        }
        assertTrue(moved(10, 1920) > 0.4)
        assertTrue(moved(16, 1920) < 0.01)
    }
}
