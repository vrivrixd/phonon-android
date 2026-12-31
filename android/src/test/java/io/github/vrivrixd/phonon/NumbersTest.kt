package io.github.vrivrixd.phonon

import org.junit.Assert.assertEquals
import org.junit.Test

class NumbersTest {
    private fun p(text: String, grouping: NumberGrouping = NumberGrouping.NONE, words: Boolean = false, lang: String = "pt") =
        Numbers.process(text, lang, grouping, words)

    @Test fun offLeavesTextAlone() {
        assertEquals("Tenho 123 reais", p("Tenho 123 reais"))
    }

    @Test fun groupsCountFromTheLeft() {
        assertEquals("1 2 3", p("123", NumberGrouping.DIGITS))
        assertEquals("12 34 5", p("12345", NumberGrouping.PAIRS))
        assertEquals("123 456", p("123456", NumberGrouping.TRIPLES))
        assertEquals("1234 5678 9", p("123456789", NumberGrouping.QUADS))
        assertEquals("ligue 99 88 77", p("ligue 998877", NumberGrouping.PAIRS))
    }

    @Test fun linksAndKeycapsAreLeftAlone() {
        assertEquals("site2.com.br", p("site2.com.br", NumberGrouping.DIGITS, true))
        assertEquals("ana12@mail.com", p("ana12@mail.com", NumberGrouping.DIGITS, true))
        assertEquals("1\uFE0F\u20E3", p("1\uFE0F\u20E3", NumberGrouping.DIGITS, true))
    }

    @Test fun portugueseWords() {
        val w = Portuguese
        assertEquals("zero", w.cardinal(0))
        assertEquals("cem", w.cardinal(100))
        assertEquals("cento e um", w.cardinal(101))
        assertEquals("vinte e três", w.cardinal(23))
        assertEquals("mil", w.cardinal(1000))
        assertEquals("mil e cem", w.cardinal(1100))
        assertEquals("mil duzentos e trinta e quatro", w.cardinal(1234))
        assertEquals("dois mil e vinte e seis", w.cardinal(2026))
        assertEquals("um milhão", w.cardinal(1_000_000))
        assertEquals("dois milhões e quinhentos mil", w.cardinal(2_500_000))
    }

    @Test fun amountsInPortuguese() {
        assertEquals("custa dez vírgula cinquenta", p("custa 10,50", words = true))
        assertEquals("mil e quinhentos", p("1.500", words = true))
        assertEquals("cinquenta por cento", p("50%", words = true))
        assertEquals("menos cinco graus", p("-5°", words = true))
        assertEquals("dez km", p("10km", words = true))
        assertEquals("mp três", p("mp3", words = true))
        assertEquals("1º lugar", p("1º lugar", words = true))
        assertEquals("zero zero sete", p("007", words = true))
    }

    @Test fun groupingThenWords() {
        assertEquals("um dois três", p("123", NumberGrouping.DIGITS, true))
        assertEquals("doze trinta e quatro", p("1234", NumberGrouping.PAIRS, true))
        assertEquals("cento e vinte e três quatrocentos e cinquenta e seis", p("123456", NumberGrouping.TRIPLES, true))
    }

    @Test fun otherLanguages() {
        assertEquals("one thousand two hundred thirty-four", English.cardinal(1234))
        assertEquals("ten point five zero", p("10.50", words = true, lang = "en"))
        assertEquals("the 1st time", p("the 1st time", words = true, lang = "en"))
        assertEquals("veintiún mil", Spanish.cardinal(21_000))
        assertEquals("ciento uno", Spanish.cardinal(101))
        assertEquals("un millón doscientos mil", Spanish.cardinal(1_200_000))
        assertEquals("soixante et onze", French.cardinal(71))
        assertEquals("quatre-vingts", French.cardinal(80))
        assertEquals("quatre-vingt-dix-neuf", French.cardinal(99))
        assertEquals("deux cents", French.cardinal(200))
        assertEquals("deux cent mille", French.cardinal(200_000))
        assertEquals("einundzwanzig", German.cardinal(21))
        assertEquals("eintausendzweihundertvierunddreißig", German.cardinal(1234))
        assertEquals("zwei Millionen dreihunderttausend", German.cardinal(2_300_000))
    }

    @Test fun unknownLanguageFallsBackToEnglish() {
        assertEquals("seven", p("7", words = true, lang = "zh"))
    }
}
