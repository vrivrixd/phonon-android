package io.github.vrivrixd.phonon

import com.ibm.icu.text.MessageFormat
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class SpelledOutTest {
    @Before fun icu4j() {
        // As on the phone: MessageFormat's spellout argument.
        Spellout.engine = { locale, n -> MessageFormat("{0,spellout}", locale).format(arrayOf<Any>(n)) }
    }

    private fun words(text: String, lang: String) = Numbers.process(text, lang, NumberGrouping.NONE, true)

    @Test fun newLanguagesSpellNumbers() {
        assertEquals("ventitré", words("23", "it"))
        assertEquals("meno cinque", words("-5", "it"))
        assertEquals("tre virgola cinque", words("3,5", "it"))
        assertEquals("tjugotre", words("23", "sv"))
        assertEquals("tjugotre procent", words("23%", "sv"))
        assertEquals("dwadzieścia trzy", words("23", "pl"))
        assertEquals("drieëntwintig", words("23", "nl"))
        assertEquals("kaksikymmentäkolme", words("23", "fi"))
        assertEquals("tjuetre", words("23", "no"))
    }
}
