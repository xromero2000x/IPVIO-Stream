package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * T-709: the ready texts in `app/src/main/assets/texts/` say the same as the dictionaries. They are a generated copy: after every change of a
 * `Dict*.kt` file write them again with
 * `WRITE_READY_TEXTS=1 ./gradlew testDebugUnitTest --tests '*ReadyTextsTest*'` and commit them.
 */
class ReadyTextsTest {
    private val folder = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main/assets").isDirectory }.resolve("app/src/main/assets/texts")

    /** An own copy of the texts, because other tests add rows to the shared one. */
    private class Texts {
        private val loader = object : ClassLoader(ReadyTextsTest::class.java.classLoader) {
            override fun loadClass(name: String, resolve: Boolean): Class<*> = synchronized(this) {
                findLoadedClass(name) ?: if (OWN.any { name.startsWith(it) }) {
                    val b = parent.getResourceAsStream(name.replace('.', '/') + ".class")!!.use { it.readBytes() }
                    defineClass(name, b, 0, b.size)
                } else super.loadClass(name, resolve)
            }
        }
        private val core = loader.loadClass("com.ipvio.stream.I18nCore")
        private val o = core.getField("INSTANCE").get(null)
        fun source(ready: (Int) -> List<String>?, all: () -> Unit) { core.methods.first { it.name == "source" }.invoke(o, ready, all) }
        fun registerAll() {
            val lang = loader.loadClass("com.ipvio.stream.Lang")
            val m = lang.declaredMethods.first { it.name.startsWith("registerDictionaries") }
            m.isAccessible = true
            m.invoke(lang.getField("INSTANCE").get(null))
        }
        @Suppress("UNCHECKED_CAST") fun export(li: Int) = core.methods.first { it.name == "export" }.invoke(o, li) as List<String>
        fun translate(s: String, li: Int) = core.methods.first { it.name == "translate" }.invoke(o, s, li) as String
        fun load(s: String) { core.methods.first { it.name == "load" }.invoke(o, arrayOf(s)) }

        companion object { val OWN = listOf("com.ipvio.stream.I18nCore", "com.ipvio.stream.Lang", "com.ipvio.stream.Dict") }
    }

    private fun full() = Texts().apply { registerAll() }
    private fun file(code: String) = File(folder, "$code.txt")
    private fun li(code: String) = I18nCore.CODES.indexOf(code)

    @Test fun `the files say the same as the dictionaries`() {
        val full = full()
        for (code in Lang.READY) {
            val want = full.export(li(code))
            if (System.getenv("WRITE_READY_TEXTS") == "1") { folder.mkdirs(); file(code).writeText(want.joinToString("\n", postfix = "\n")) }
            val have = if (file(code).exists()) file(code).readLines() else emptyList()
            val first = want.indices.firstOrNull { want[it] != have.getOrNull(it) }
            assertTrue("texts/$code.txt is not up to date (line ${first?.plus(1)}): run WRITE_READY_TEXTS=1 ./gradlew testDebugUnitTest --tests '*ReadyTextsTest*'",
                first == null && want.size == have.size)
        }
    }

    @Test fun `every text reads the same with and without the ready file, and no dictionary is touched`() {
        val full = full()
        for (code in Lang.READY) {
            var all = 0
            val quick = Texts().apply { source({ i -> if (i == li(code)) file(code).readLines() else null }) { all++; registerAll() } }
            val keys = file(code).readLines().drop(1).map { it.substringBefore('¦').replace("\\n", "\n") }
            assertTrue(keys.size > 3000)
            val fill = listOf("7", "Rocky II", "12:30", "Filme", "a · b")
            val samples = keys.flatMap { k -> if ('{' in k) fill.map { f -> k.replace(Regex("""\{#?\d\}"""), Regex.escapeReplacement(f)) } else listOf(k) } +
                keys.filter { '{' !in it }.zipWithNext { a, b -> "$a · $b" } + keys.take(400).flatMap { listOf(" $it ›", "$it: 5", "x$it") } +
                listOf("", " ", "Le Grand Voyage 2", "2 h 10 min · Action", "Unbekannt 9")
            for (s in samples) assertEquals("$code: $s", full.translate(s, li(code)), quick.translate(s, li(code)))
            assertEquals(0, all)
            // Another language still works afterwards, and rows added meanwhile are there
            quick.load("Test T-709¦Late row")
            full.load("Test T-709¦Late row")
            for (s in listOf("Filme", "Test T-709", keys[500], keys[900])) assertEquals(full.translate(s, li("it")), quick.translate(s, li("it")))
            assertEquals(1, all)
        }
    }

    @Test fun `a missing or cut file falls back to the dictionaries`() {
        val fr = li("fr")
        for (bad in listOf<(Int) -> List<String>?>({ null }, { file("fr").readLines().dropLast(3) }, { error("no file") }, { listOf("1", "no separator") })) {
            var all = 0
            val t = Texts().apply { source(bad) { all++; registerAll() } }
            assertEquals("Films", t.translate("Filme", fr))
            assertEquals(1, all)
        }
    }
}
