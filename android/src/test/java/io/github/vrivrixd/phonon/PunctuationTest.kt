package io.github.vrivrixd.phonon

import org.junit.Assert.assertEquals
import org.junit.Test

class PunctuationTest {
    private fun pt(text: String, level: PunctuationLevel) = Punctuation.process(text, "pt", level)

    @Test fun sentencePunctuationStaysBelowItsLevel() {
        assertEquals("Olá, tudo bem? Sim.", pt("Olá, tudo bem? Sim.", PunctuationLevel.SOME))
    }

    @Test fun allNamesSentencePunctuation() {
        assertEquals("Olá vírgula mundo ponto", pt("Olá, mundo.", PunctuationLevel.ALL))
    }

    @Test fun someNamesCommonSymbols() {
        assertEquals("fale com arroba maria", pt("fale com @maria", PunctuationLevel.SOME))
    }

    @Test fun noneDropsSymbols() {
        assertEquals("e ou", pt("e/ou", PunctuationLevel.NONE))
    }

    @Test fun numbersAndAmountsAreLeftToTheRuntime() {
        assertEquals("Custa R$ 10,50 ponto", pt("Custa R$ 10,50.", PunctuationLevel.ALL))
        assertEquals("50% de 27/12", pt("50% de 27/12", PunctuationLevel.ALL))
    }

    @Test fun addressesAndLinksAreLeftAsWritten() {
        assertEquals("escreva para ana@exemplo.com.br", pt("escreva para ana@exemplo.com.br", PunctuationLevel.ALL))
        assertEquals("veja https://site.com/a ponto", pt("veja https://site.com/a.", PunctuationLevel.ALL))
    }

    @Test fun runsAreCounted() {
        assertEquals("a 5 hífen b", pt("a ----- b", PunctuationLevel.MOST))
        assertEquals("a ----- b", pt("a ----- b", PunctuationLevel.SOME))
    }

    @Test fun threeDotsAreAnEllipsis() {
        assertEquals("Bem reticências", pt("Bem...", PunctuationLevel.ALL))
    }

    @Test fun bracketsAreKeptForTheVoice() {
        assertEquals("abre parênteses(oi fecha parênteses)", pt("(oi)", PunctuationLevel.MOST))
    }

    @Test fun keycapEmojiAreLeftForTheEmojiNames() {
        assertEquals("#\uFE0F\u20E3", pt("#\uFE0F\u20E3", PunctuationLevel.ALL))
    }

    @Test fun otherLanguagesHaveTheirNames() {
        assertEquals("Hi comma there", Punctuation.process("Hi, there", "en", PunctuationLevel.ALL))
        assertEquals("number sign", Punctuation.name("#", "en"))
    }

    @Test fun aLoneSymbolIsNamed() {
        assertEquals("interrogação", Spelling.name("?", "pt"))
        assertEquals("ponto", Spelling.name(" . ", "pt"))
    }
}
