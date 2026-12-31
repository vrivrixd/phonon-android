package io.github.vrivrixd.phonon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpellingTest {
    @Test fun loneLettersAndDigitsHaveNames() {
        assertEquals("bê", Spelling.name("b", "pt"))
        assertEquals("bê", Spelling.name(" B ", "pt"))
        assertEquals("cê cedilha", Spelling.name("Ç", "pt"))
        assertEquals("três", Spelling.name("3", "pt"))
        assertEquals("uve doble", Spelling.name("w", "es"))
        assertEquals("zee", Spelling.name("z", "en", "US"))
        assertEquals("zed", Spelling.name("z", "en", "GB"))
    }

    @Test fun everythingElseIsLeftAlone() {
        for (text in listOf("", " ", "oi", "10", "b.", "\uD83D\uDE00")) assertNull(text, Spelling.name(text, "pt"))
    }

    @Test fun everyLanguageNamesEveryLetterAndDigit() {
        for (lang in Languages.ALL.map { it.code }) {
            for (c in ('a'..'z') + ('0'..'9')) assertNotNull("$lang $c", Spelling.name(c.toString(), lang))
        }
    }
}
