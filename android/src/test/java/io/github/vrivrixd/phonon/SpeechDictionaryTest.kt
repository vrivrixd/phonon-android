package io.github.vrivrixd.phonon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SpeechDictionaryTest {
    @Test fun wholeWordsByDefault() {
        assertEquals("você sabe? vcs", DictionaryEntry("vc", "você").apply("vc sabe? vcs"))
        assertEquals("você", DictionaryEntry("vc", "você").apply("VC"))
    }

    @Test fun wordsWithAccentsHaveTheirOwnEdges() {
        assertEquals("reação x", DictionaryEntry("ação", "x").apply("reação ação"))
    }

    @Test fun caseCanMatter() {
        assertEquals("nvda ene vê dê á", DictionaryEntry("NVDA", "ene vê dê á", caseSensitive = true).apply("nvda NVDA"))
    }

    @Test fun anywhereMatchesInsideWords() {
        assertEquals("asão", DictionaryEntry("ção", "são", type = EntryType.ANYWHERE).apply("ação"))
    }

    @Test fun replacementsAreLiteralOutsideRegularExpressions() {
        assertEquals("US$ \\1", DictionaryEntry("us", "US$ \\1").apply("us"))
    }

    @Test fun regularExpressionsBringBackGroups() {
        assertEquals("às 10 horas", DictionaryEntry("(\\d+)h", "\\1 horas", type = EntryType.REGEX).apply("às 10h"))
        assertEquals("a\\b", DictionaryEntry("x", "a\\\\b", type = EntryType.REGEX).apply("x"))
    }

    @Test fun aBadRegularExpressionChangesNothing() {
        val entry = DictionaryEntry("(", "x", type = EntryType.REGEX)
        assertFalse(entry.valid)
        assertEquals("(oi", entry.apply("(oi"))
    }

    @Test fun nvdaFilesAreRead() {
        val dic = "\uFEFF\t#a line with two fields, skipped\r\n" +
            "#a comment\r\n" +
            "Sr.\tSenhor\t0\t0\r\n" +
            "\r\n" +
            "Received from (.*) today\tRecebido de \\1 hoje\t0\t1\r\n" +
            "C\\#\tC sharp\t1\t2\r\n" +
            "bad\tline\tx\t0\r\n"
        val entries = SpeechDictionary.fromDic(dic)
        assertEquals(3, entries.size)
        assertEquals("a comment", entries[0].comment)
        assertEquals(EntryType.ANYWHERE, entries[0].type)
        assertEquals("Recebido de Ana hoje", entries[1].apply("Received from Ana today"))
        assertEquals("C#", entries[2].original)
        assertEquals(EntryType.WORD, entries[2].type)
        assertEquals(true, entries[2].caseSensitive)
    }

    @Test fun nvdaFilesAreWrittenBack() {
        val entries = listOf(DictionaryEntry("C#", "C sharp", true, EntryType.WORD, "linguagem"))
        val dic = SpeechDictionary.toDic(entries)
        assertEquals("\uFEFF#linguagem\r\nC\\#\tC sharp\t1\t2\r\n", dic)
        val back = SpeechDictionary.fromDic(dic).single()
        assertEquals("C#", back.original)
        assertEquals("linguagem", back.comment)
    }

    @Test fun nvdaWordPartTypes() {
        assertEquals("xcasa", DictionaryEntry("pre", "x", type = EntryType.START_OF_WORD).apply("precasa"))
        assertEquals("pre", DictionaryEntry("pre", "x", type = EntryType.START_OF_WORD).apply("pre"))
        assertEquals("casax", DictionaryEntry("mente", "x", type = EntryType.END_OF_WORD).apply("casamente"))
        assertEquals("axb", DictionaryEntry("-", "x", type = EntryType.PART_OF_WORD).apply("a-b"))
        assertEquals("x", DictionaryEntry("ca*o", "x", type = EntryType.WILDCARDS).apply("carro"))
        assertEquals("Olá Ana", DictionaryEntry("(?P<n>\\w+)!", "Olá \\g<1>", type = EntryType.REGEX).apply("Ana!"))
    }
}
