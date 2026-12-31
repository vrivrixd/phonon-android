package io.github.vrivrixd.phonon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class LanguagesTest {
    @Test fun androidNamesForEveryLanguage() {
        assertEquals("pt", Languages.code("por"))
        assertEquals("de", Languages.code("ger"))
        for (no in listOf("nb", "nob", "no", "nor", "nn")) assertEquals(no, "no", Languages.code(no))
        assertEquals("ja", Languages.code("jpn"))
        assertEquals("ar", Languages.code("ara"))
        assertNull(Languages.code("zh"))
        assertNull(Languages.code(""))
    }

    @Test fun tenPinnedPacks() {
        assertEquals(listOf("ar", "fi", "hi", "it", "ja", "ko", "nl", "no", "pl", "sv"), Languages.EXTRA.map { it.code })
        for (lang in Languages.EXTRA) {
            val pack = lang.pack!!
            assertTrue(lang.code, pack.sha256.matches(Regex("[0-9a-f]{64}")))
            assertTrue(lang.code, pack.size > 50_000_000)
            assertTrue(lang.code, pack.voices.size >= 5)
        }
        assertEquals("nb-NO", Languages.byCode("no")!!.locale.toLanguageTag())
    }

    @Test fun everyLanguageHasASample() {
        for (lang in Languages.ALL) assertNotNull(lang.code, DataActivity.SAMPLES[lang.code])
    }

    @Test fun downloadedLanguagesNameTheirSymbols() {
        for (lang in Languages.EXTRA) {
            val slash = Punctuation.name("/", lang.code)
            assertNotNull(lang.code, slash)
            assertTrue("${lang.code}: $slash", slash != "slash")
        }
        assertEquals("barra", Punctuation.name("/", "pt"))
        assertEquals("ukośnik", Punctuation.name("/", "pl"))
    }

    @Test fun everyNewLanguageIsTranslated() {
        val en = File("src/main/res/values/strings.xml").readText()
        val keys = Regex("<string name=\"([^\"]+)\"(?![^>]*translatable=\"false\")").findAll(en).map { it.groupValues[1] }.toSet()
        for (folder in listOf("ar", "fi", "hi", "it", "ja", "ko", "nl", "nb", "pl", "sv", "pt", "es", "fr", "de")) {
            val text = File("src/main/res/values-$folder/strings.xml").readText()
            val have = Regex("<string name=\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toSet()
            assertEquals(folder, emptySet<String>(), keys - have)
        }
    }

    @Test fun displayNames() {
        assertEquals("Norueguês", Languages.byCode("no")!!.name(Locale("pt")))
        assertEquals("Italiano", Languages.byCode("it")!!.name(Locale("pt")))
    }
}
