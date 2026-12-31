package io.github.vrivrixd.phonon

import com.ibm.icu.text.MessageFormat
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class DateTimeTest {
    @Before fun icu4j() {
        Spellout.engine = { locale, n -> MessageFormat("{0,spellout}", locale).format(arrayOf<Any>(n)) }
    }

    private fun read(text: String, lang: String, locale: Locale = Locale(lang), style: TimeStyle = TimeStyle.SHORT) =
        DateTime.process(text, lang, locale, style)

    @Test fun portugueseTimes() {
        assertEquals("São 12 horas.", read("São 12:00.", "pt"))
        assertEquals("Às 12 e 2", read("Às 12:02", "pt"))
        assertEquals("Às 12 horas e 2 minutos", read("Às 12:02", "pt", style = TimeStyle.LONG))
        assertEquals("1 hora e 1 minuto", read("01:01", "pt", style = TimeStyle.LONG))
        assertEquals("1 hora", read("1:00", "pt"))
    }

    @Test fun otherLanguagesTimes() {
        assertEquals("3 oh 5 PM", read("3:05pm", "en"))
        assertEquals("12 o'clock", read("12:00", "en"))
        assertEquals("14 Uhr 30", read("14:30", "de"))
        assertEquals("14 heures 30", read("14h30", "fr"))
        assertEquals("klockan 9 0 5", read("9:05", "sv"))
        assertEquals("12時2分", read("12:02", "ja"))
        assertEquals("12時2分に", read("12:02に", "ja"))
        assertEquals("열두 시 2분", read("12:02", "ko"))
        assertEquals("스무 시", read("20:00", "ko"))
        assertEquals("godzina druga i dwadzieścia dwie minuty", read("2:22", "pl", style = TimeStyle.LONG))
        assertEquals("godzina piąta i jedna minuta", read("5:01", "pl", style = TimeStyle.LONG))
        assertEquals("godzina dwudziesta pierwsza 0 5", read("21:05", "pl"))
        assertEquals("godzina dwunasta", read("12:00", "pl"))
        assertEquals("الساعة الثانية عشرة ودقيقتان ظهرًا", read("12:02", "ar", style = TimeStyle.LONG))
        assertEquals("الساعة الثالثة و5 مساءً", read("15:05", "ar"))
        assertEquals("الساعة الواحدة صباحًا", read("1:00", "ar"))
        assertEquals("3 oh 5 PM", read("3:05pm", "en", style = TimeStyle.LONG))
        assertEquals("klockan 12 och 2 minuter", read("12:02", "sv", style = TimeStyle.LONG))
        assertEquals("ore 12 e 2 minuti", read("12:02", "it", style = TimeStyle.LONG))
        assertEquals("12 heures 2 minutes", read("12:02", "fr", style = TimeStyle.LONG))
        assertEquals("12 बजकर 2", read("12:02", "hi"))
    }

    @Test fun notTimes() {
        for (text in listOf("3:1", "24:00", "12:345", "1:2:3", "10:30:15", "ratio 2:30x")) assertEquals(text, text, read(text, "pt"))
        assertEquals("14h30", read("14h30", "pt"))
        assertEquals("https://site.com:8080/x", read("https://site.com:8080/x", "pt"))
    }

    @Test fun dates() {
        assertEquals("Em 27 de dezembro de 2026.", read("Em 27/12/2026.", "pt", Locale("pt", "BR")))
        assertEquals("27 de dezembro de 2026", read("2026-12-27", "pt"))
        assertEquals("December 25, 2026", read("12/25/2026", "en", Locale("en", "US")))
        assertEquals("1 May 2026", read("01/05/2026", "en", Locale("en", "GB")))
        assertEquals("27. Dezember 2026", read("27.12.2026", "de"))
        assertEquals("27 grudnia 2026", read("27.12.2026", "pl"))
    }

    @Test fun notDates() {
        for (text in listOf("31/02/2026", "1/2", "27/12", "12/13/14/15", "v1.2.3", "10.5.2026.1")) assertEquals(text, text, read(text, "pt"))
    }

    @Test fun arabicDatesUseLatinDigits() {
        val text = read("27/12/2026", "ar")
        assertEquals(text, true, text.contains("27") && text.contains("2026"))
    }
}
