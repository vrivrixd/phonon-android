package io.github.vrivrixd.phonon

import java.text.DateFormat
import java.util.Calendar
import java.util.Locale

/** How a time with minutes is read: "12 e 2", or "12 horas e 2 minutos". */
enum class TimeStyle { SHORT, LONG }

/**
 * Dates and times read in full, in every language: "27/12/2026" as "27 de dezembro de 2026",
 * "12:00" as "12 horas" and "12:02" as "12 e 2" (or "12 horas e 2 minutos").
 *
 * Only what cannot be anything else is read: a date needs its year, a time two digits of minutes
 * and an hour up to 23. Links and e-mail addresses are left alone. The numbers stay in digits, for
 * the numbers step that comes after.
 */
object DateTime {
    // Day and month either way, then a year of two or four digits; or the year first, as ISO does.
    private val DATE = Regex("(?<![\\d/.\\-])(\\d{1,2})([/.\\-])(\\d{1,2})\\2(\\d{4}|\\d{2})(?![\\d/\\-]|\\.\\d)")
    private val ISO = Regex("(?<![\\d/.\\-])(\\d{4})-(\\d{1,2})-(\\d{1,2})(?![\\d\\-]|\\.\\d)")

    // "14:05", "2:05 PM", "2:05pm", "14h05" (French only). Not "1:2:3", not "12:345".
    private val TIME = Regex("(?<![\\d:.,])([01]?\\d|2[0-3])([:hH])([0-5]\\d)(?:\\s?([AaPp])\\.?[Mm]\\.?(?![\\p{L}]))?(?![\\d\\p{IsLatin}]|:\\d)")

    /** The word around a match, to leave links and e-mail addresses as they are. */
    private val LINKISH = Regex("://|www\\.|@")

    fun process(text: String, lang: String, locale: Locale, style: TimeStyle): String {
        if (text.none { it.isDigit() }) return text
        var out = DATE.replace(text) { m ->
            if (inLink(text, m.range)) return@replace m.value
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[3].toInt()
            val year = year(m.groupValues[4])
            // The day comes first, except in American English, unless the numbers say otherwise.
            val monthFirst = (lang == "en" && locale.country == "US" && b <= 31 && a <= 12) || (a <= 12 && b > 12)
            val (day, month) = if (monthFirst) b to a else a to b
            date(year, month, day, lang, locale) ?: m.value
        }
        out = ISO.replace(out) { m ->
            if (inLink(out, m.range)) return@replace m.value
            date(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(), lang, locale) ?: m.value
        }
        val dated = out
        return TIME.replace(dated) { m ->
            val separator = m.groupValues[2]
            if (inLink(dated, m.range) || (separator != ":" && lang != "fr")) return@replace m.value
            var hour = m.groupValues[1].toInt()
            val minute = m.groupValues[3].toInt()
            val meridiem = m.groupValues[4].lowercase(Locale.ROOT)
            if (meridiem.isNotEmpty() && (hour == 0 || hour > 12)) return@replace m.value
            if (meridiem.isNotEmpty() && lang != "en") {
                // Other languages say the hour of the day.
                if (meridiem == "p" && hour < 12) hour += 12
                if (meridiem == "a" && hour == 12) hour = 0
            }
            val spoken = time(hour, minute, lang, style)
            if (meridiem.isNotEmpty() && lang == "en") "$spoken ${meridiem.uppercase(Locale.ROOT)}M" else spoken
        }
    }

    private fun inLink(text: String, range: IntRange): Boolean {
        var start = range.first
        while (start > 0 && !text[start - 1].isWhitespace()) start--
        var end = range.last + 1
        while (end < text.length && !text[end].isWhitespace()) end++
        return LINKISH.containsMatchIn(text.substring(start, end))
    }

    private fun year(text: String): Int {
        val n = text.toInt()
        if (text.length == 4) return n
        // Two digits: this century unless that is more than twenty years ahead.
        val now = Calendar.getInstance().get(Calendar.YEAR)
        val year = now / 100 * 100 + n
        return if (year > now + 20) year - 100 else year
    }

    /** The date in the language's long form, or null if there is no such day. */
    fun date(year: Int, month: Int, day: Int, lang: String, locale: Locale): String? {
        if (month !in 1..12 || day !in 1..31) return null
        val calendar = Calendar.getInstance()
        calendar.isLenient = false
        calendar.clear()
        calendar.set(year, month - 1, day)
        val format = DateFormat.getDateInstance(DateFormat.LONG, formatLocale(lang, locale))
        format.timeZone = calendar.timeZone
        val written = try {
            format.format(calendar.time)
        } catch (e: IllegalArgumentException) {
            return null // 31/02 and the like
        }
        return asciiDigits(written)
    }

    private fun formatLocale(lang: String, locale: Locale): Locale {
        val language = if (lang == "no") "nb" else lang
        // Latin digits, which the numbers step and the models read.
        return Locale.Builder().setLanguage(language).setRegion(locale.country.takeIf { it.length == 2 } ?: "")
            .setUnicodeLocaleKeyword("nu", "latn").build()
    }

    private fun asciiDigits(text: String): String = buildString(text.length) {
        for (c in text) {
            val d = if (c.isDigit()) Character.digit(c, 10) else -1
            // Some formats put direction marks around the numbers.
            when {
                d >= 0 -> append('0' + d)
                c == '\u200F' || c == '\u200E' || c == '\u061C' -> {}
                else -> append(c)
            }
        }
    }

    /** [hour]:[minute] as said in [lang]. */
    fun time(hour: Int, minute: Int, lang: String, style: TimeStyle): String {
        val long = style == TimeStyle.LONG
        val h = hour
        val m = minute
        // Minutes under ten said with a zero before, as in "kello 12 0 2".
        val mm = if (m < 10) "0 $m" else "$m"
        if (m == 0) return when (lang) {
            "pt" -> "$h ${if (h <= 1) "hora" else "horas"}"
            "en" -> "$h o'clock"
            "es" -> "$h ${if (h == 1) "hora" else "horas"}"
            "fr" -> "$h ${if (h <= 1) "heure" else "heures"}"
            "de" -> "$h Uhr"
            "it" -> "ore $h"
            "nl" -> "$h uur"
            "fi" -> "kello $h"
            "sv" -> "klockan $h"
            "no" -> "klokka $h"
            "pl" -> "godzina ${polishHour(h)}"
            "ar" -> "الساعة ${arabicHour(h)}${arabicPeriod(h)}"
            "hi" -> "$h बजे"
            "ja" -> "${h}時"
            "ko" -> "${koreanHour(h)} 시"
            else -> "$h:00"
        }
        return when (lang) {
            "pt" -> if (long) "$h ${if (h <= 1) "hora" else "horas"} e $m ${if (m == 1) "minuto" else "minutos"}" else "$h e $m"
            // English has no clock-time form with the words "hours" and "minutes": both read alike.
            "en" -> "$h ${if (m < 10) "oh $m" else "$m"}"
            "es" -> if (long) "$h ${if (h == 1) "hora" else "horas"} y $m ${if (m == 1) "minuto" else "minutos"}" else "$h y $m"
            "fr" -> if (long) "$h ${if (h <= 1) "heure" else "heures"} $m ${if (m == 1) "minute" else "minutes"}"
                else "$h ${if (h <= 1) "heure" else "heures"} $m"
            "de" -> if (long) "$h Uhr und $m ${if (m == 1) "Minute" else "Minuten"}" else "$h Uhr $m"
            "it" -> if (long) "ore $h e $m ${if (m == 1) "minuto" else "minuti"}" else "$h e $m"
            "nl" -> if (long) "$h uur en $m ${if (m == 1) "minuut" else "minuten"}" else "$h uur $m"
            // The clock word first, as on the hour, so the long form is a time of day, not a duration.
            "fi" -> if (long) "kello $h ja $m ${if (m == 1) "minuutti" else "minuuttia"}" else "kello $h $mm"
            "sv" -> if (long) "klockan $h och $m ${if (m == 1) "minut" else "minuter"}" else "klockan $h $mm"
            "no" -> if (long) "klokka $h og $m ${if (m == 1) "minutt" else "minutter"}" else "klokka $h $mm"
            // Polish and Arabic say the hour as an ordinal ("the twelfth"), written here in words.
            "pl" -> if (long) "godzina ${polishHour(h)} i ${polishMinutes(m)} ${polish(m, "minuta", "minuty", "minut")}"
                else "godzina ${polishHour(h)} $mm"
            "ar" -> "الساعة ${arabicHour(h)} ${if (long) arabicMinutes(m) else "و$m"}${arabicPeriod(h)}"
            "hi" -> if (long) "$h बजकर $m मिनट" else "$h बजकर $m"
            "ja" -> "${h}時${m}分"
            "ko" -> "${koreanHour(h)} 시 ${m}분"
            else -> "$h:${"%02d".format(m)}"
        }
    }

    /** Polish plurals: 1 godzina, 2 to 4 godziny (not 12 to 14), else godzin. */
    private fun polish(n: Int, one: String, few: String, many: String): String = when {
        n == 1 -> one
        n % 10 in 2..4 && n % 100 !in 12..14 -> few
        else -> many
    }

    /** The hour as Polish says it, a feminine ordinal agreeing with "godzina": dwunasta. */
    private fun polishHour(h: Int): String {
        val ones = listOf(
            "zero", "pierwsza", "druga", "trzecia", "czwarta", "piąta", "szósta", "siódma", "ósma", "dziewiąta",
            "dziesiąta", "jedenasta", "dwunasta", "trzynasta", "czternasta", "piętnasta", "szesnasta",
            "siedemnasta", "osiemnasta", "dziewiętnasta", "dwudziesta",
        )
        return if (h <= 20) ones[h] else "dwudziesta ${ones[h - 20]}"
    }

    /** Minutes in Polish words, feminine as "minuta" asks: jedna minuta, dwie minuty, dwadzieścia dwie. */
    private fun polishMinutes(m: Int): String {
        if (m == 1) return "jedna"
        val words = Spellout.cardinal(Locale("pl"), m.toLong())
        return if (words == "dwa" || words.endsWith(" dwa")) words.removeSuffix("dwa") + "dwie" else words
    }

    /** The hour on a twelve-hour clock as Arabic says it, a feminine ordinal: الثانية عشرة. */
    private fun arabicHour(h: Int): String {
        val names = listOf(
            "الثانية عشرة", "الواحدة", "الثانية", "الثالثة", "الرابعة", "الخامسة", "السادسة", "السابعة",
            "الثامنة", "التاسعة", "العاشرة", "الحادية عشرة",
        )
        return names[h % 12]
    }

    /** Arabic tells the part of the day rather than counting to 24. */
    private fun arabicPeriod(h: Int): String = when (h) {
        0 -> " ليلًا"
        in 1..11 -> " صباحًا"
        12 -> " ظهرًا"
        else -> " مساءً"
    }

    /** Arabic counted minutes: ودقيقة، ودقيقتان، و3 دقائق، و11 دقيقة. */
    private fun arabicMinutes(m: Int): String = when (m) {
        1 -> "ودقيقة"
        2 -> "ودقيقتان"
        in 3..10 -> "و$m دقائق"
        else -> "و$m دقيقة"
    }

    /** Whether the two ways of [style] read differently in [lang]: not in English, Japanese or Korean. */
    fun hasStyles(lang: String): Boolean = lang !in setOf("en", "ja", "ko")

    /** Korean says the hour with its native numbers: 한 시, 열두 시. */
    private fun koreanHour(h: Int): String {
        val ones = listOf("", "한", "두", "세", "네", "다섯", "여섯", "일곱", "여덟", "아홉")
        return when {
            h == 0 -> "영"
            h < 10 -> ones[h]
            h == 10 -> "열"
            h < 20 -> "열" + ones[h - 10]
            h == 20 -> "스무"
            else -> "스물" + ones[h - 20]
        }
    }
}
