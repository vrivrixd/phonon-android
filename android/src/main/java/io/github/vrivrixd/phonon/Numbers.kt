package io.github.vrivrixd.phonon

import java.util.Locale

/** How digits are split before they are read. NONE leaves numbers to the model. */
enum class NumberGrouping(val size: Int) { NONE(0), DIGITS(1), PAIRS(2), TRIPLES(3), QUADS(4) }

/**
 * Number processing, as other synthesizers offer it: digits can be split into groups of one, two,
 * three or four, counted from the left as phone and card numbers are read, and numbers can be written out
 * in words in the voice's language, for when the model reads them wrong.
 *
 * It runs after the dictionary and the symbols, so a currency sign or a percent next to a number is
 * still seen as part of an amount. Links, e-mail addresses and keycap emoji are left alone.
 */
object Numbers {
    private val SPACE_SPLIT = Regex("""\s+|\S+""")
    private val LINK = Regex(
        """^(https?://|www\.)|^[^@\s]+@[^@\s]+\.[^@\s]+$|^[\w-]+(\.[\w-]+)*\.[a-z]{2,}(/\S*)?[.,;:!?]?$""",
        RegexOption.IGNORE_CASE,
    )
    private val DIGIT_RUN = Regex("[0-9]+")
    private val NUMBER = Regex("""[0-9]+(?:[.,][0-9]+)*""")
    private const val KEYCAP = "\uFE0F\u20E3"
    private const val LONGEST = 15

    fun process(text: String, lang: String, grouping: NumberGrouping, asWords: Boolean): String {
        if (grouping == NumberGrouping.NONE && !asWords) return text
        if (text.none { it in '0'..'9' }) return text
        val words = Words.forLanguage(lang)
        return SPACE_SPLIT.findAll(text).joinToString("") { match ->
            val token = match.value
            when {
                token.isBlank() || token.none { it in '0'..'9' } || LINK.containsMatchIn(token) -> token
                else -> {
                    val grouped = if (grouping == NumberGrouping.NONE) token else group(token, grouping.size)
                    if (asWords) spell(grouped, words, grouping) else grouped
                }
            }
        }
    }

    /** Splits each run of digits into pieces of [size], from the left. */
    private fun group(token: String, size: Int) = DIGIT_RUN.replace(token) { m ->
        if (keycap(token, m.range.last + 1)) m.value else m.value.chunked(size).joinToString(" ")
    }

    private fun keycap(text: String, at: Int) = text.getOrNull(at)?.let { it in KEYCAP } == true

    /** Writes out the numbers of a token, which may hold several after grouping. */
    private fun spell(token: String, words: Words, grouping: NumberGrouping): String {
        val out = StringBuilder()
        var last = 0
        for (m in NUMBER.findAll(token)) {
            val start = m.range.first
            val end = m.range.last + 1
            if (keycap(token, end) || words.isOrdinal(token, end)) continue
            var before = token.substring(last, start)
            var minus = false
            if (before.endsWith("-") || before.endsWith("−")) {
                val sign = start - 1
                // A minus only at the start of a word: "5-3" and "a-5" keep their hyphen.
                if (sign == 0 || !token[sign - 1].isLetterOrDigit()) {
                    minus = true
                    before = before.dropLast(1)
                }
            }
            out.append(before)
            if (out.isNotEmpty() && out.last().isLetterOrDigit()) out.append(' ')
            if (minus) out.append(words.minus).append(' ')
            out.append(number(m.value, words, grouping))
            last = end
            // The sign after an amount, said as words, so "50%" is not left for the model to guess.
            when (token.getOrNull(end)) {
                '%' -> {
                    out.append(' ').append(words.percent)
                    last = end + 1
                }
                '°' -> {
                    out.append(' ').append(if (m.value == "1") words.degree else words.degrees)
                    last = end + 1
                }
            }
            if (token.getOrNull(last)?.isLetter() == true) out.append(' ')
        }
        out.append(token.substring(last))
        return out.toString()
    }

    /** One number: thousands and decimals in the language's way, else each part on its own. */
    private fun number(text: String, words: Words, grouping: NumberGrouping): String {
        if (grouping == NumberGrouping.NONE) {
            val t = Regex.escape(words.thousands)
            val d = Regex.escape(words.decimal)
            val whole = Regex("""([0-9]{1,3}(?:$t[0-9]{3})+|[0-9]+)(?:$d([0-9]+))?""").matchEntire(text)
            if (whole != null) {
                val integer = whole.groupValues[1].replace(words.thousands, "")
                val decimals = whole.groupValues[2]
                val said = spoken(integer, words)
                return if (decimals.isEmpty()) said else "$said ${words.point} ${fraction(decimals, words)}"
            }
        }
        val parts = Regex("([.,])").split(text)
        val seps = Regex("[.,]").findAll(text).map { it.value }.toList()
        return parts.mapIndexed { i, part ->
            val said = spoken(part, words)
            if (i < seps.size) "$said ${Punctuation.name(seps[i], words.lang) ?: seps[i]}" else said
        }.joinToString(" ")
    }

    /** A run of digits: as one number, or digit by digit when it starts with 0 or is too long. */
    private fun spoken(digits: String, words: Words): String =
        if (digits.length > LONGEST || (digits.length > 1 && digits[0] == '0')) eachDigit(digits, words)
        else words.cardinal(digits.toLong())

    private fun eachDigit(digits: String, words: Words) = digits.map { words.cardinal((it - '0').toLong()) }.joinToString(" ")

    /** Short decimals as a number ("dez vírgula cinquenta"), the rest digit by digit. */
    private fun fraction(digits: String, words: Words) =
        if (words.fractionAsNumber && digits.length <= 2 && digits[0] != '0') words.cardinal(digits.toLong())
        else eachDigit(digits, words)
}

/** Number words in one language. */
abstract class Words(val lang: String) {
    abstract val minus: String
    abstract val point: String
    abstract val percent: String
    abstract val degree: String
    abstract val degrees: String
    open val thousands = "."
    open val decimal = ","
    open val fractionAsNumber = true

    /** [n] in words, from 0 up to 15 digits. */
    abstract fun cardinal(n: Long): String

    /** True if what follows a number at [end] makes it an ordinal, which is left to the model. */
    open fun isOrdinal(text: String, end: Int): Boolean = text.getOrNull(end)?.let { it == 'º' || it == 'ª' } == true

    /** Groups of three digits, the highest first, with their power of a thousand. */
    protected fun groups(n: Long): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        var rest = n
        var scale = 0
        while (rest > 0) {
            val v = (rest % 1000).toInt()
            if (v > 0) out.add(0, v to scale)
            rest /= 1000
            scale++
        }
        return out
    }

    companion object {
        fun forLanguage(lang: String): Words = when (lang) {
            "pt" -> Portuguese
            "es" -> Spanish
            "fr" -> French
            "de" -> German
            "en" -> English
            else -> SpelledOut.ALL[lang] ?: English
        }
    }
}

object Portuguese : Words("pt") {
    override val minus = "menos"
    override val point = "vírgula"
    override val percent = "por cento"
    override val degree = "grau"
    override val degrees = "graus"

    private val units = ("zero um dois três quatro cinco seis sete oito nove dez onze doze treze quatorze quinze " +
        "dezesseis dezessete dezoito dezenove").split(' ')
    private val tens = " _ vinte trinta quarenta cinquenta sessenta setenta oitenta noventa".split(' ')
    private val hundreds = " cento duzentos trezentos quatrocentos quinhentos seiscentos setecentos oitocentos novecentos".split(' ')
    private val scales = listOf("" to "", "mil" to "mil", "milhão" to "milhões", "bilhão" to "bilhões", "trilhão" to "trilhões")

    fun below1000(n: Int): String {
        if (n == 100) return "cem"
        val parts = ArrayList<String>()
        if (n >= 100) parts += hundreds[n / 100]
        val r = n % 100
        if (r in 1..19) parts += units[r]
        else if (r >= 20) parts += if (r % 10 == 0) tens[r / 10] else "${tens[r / 10]} e ${units[r % 10]}"
        return parts.joinToString(" e ")
    }

    override fun cardinal(n: Long): String {
        if (n == 0L) return units[0]
        val gs = groups(n)
        val said = gs.map { (v, scale) ->
            when {
                scale == 0 -> below1000(v)
                scale == 1 -> if (v == 1) "mil" else "${below1000(v)} mil"
                else -> "${below1000(v)} ${if (v == 1) scales[scale].first else scales[scale].second}"
            }
        }
        // "mil e cem", "dois mil e vinte", but "mil duzentos e trinta": "e" before a last group
        // under a hundred or of whole hundreds.
        val (lastValue, _) = gs.last()
        return said.indices.joinToString("") { i ->
            val sep = when {
                i == 0 -> ""
                i == said.lastIndex && (lastValue < 100 || lastValue % 100 == 0) -> " e "
                else -> " "
            }
            sep + said[i]
        }
    }
}

object English : Words("en") {
    override val minus = "minus"
    override val point = "point"
    override val percent = "percent"
    override val degree = "degree"
    override val degrees = "degrees"
    override val thousands = ","
    override val decimal = "."
    override val fractionAsNumber = false

    private val units = ("zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen " +
        "fifteen sixteen seventeen eighteen nineteen").split(' ')
    private val tens = " _ twenty thirty forty fifty sixty seventy eighty ninety".split(' ')
    private val scales = listOf("", "thousand", "million", "billion", "trillion")
    private val ordinal = Regex("^(st|nd|rd|th)(?![a-z])", RegexOption.IGNORE_CASE)

    private fun below1000(n: Int): String {
        val parts = ArrayList<String>()
        if (n >= 100) parts += "${units[n / 100]} hundred"
        val r = n % 100
        if (r in 1..19) parts += units[r]
        else if (r >= 20) parts += if (r % 10 == 0) tens[r / 10] else "${tens[r / 10]}-${units[r % 10]}"
        return parts.joinToString(" ")
    }

    override fun cardinal(n: Long): String {
        if (n == 0L) return units[0]
        return groups(n).joinToString(" ") { (v, scale) ->
            if (scale == 0) below1000(v) else "${below1000(v)} ${scales[scale]}"
        }
    }

    override fun isOrdinal(text: String, end: Int) = ordinal.containsMatchIn(text.substring(end))
}

object Spanish : Words("es") {
    override val minus = "menos"
    override val point = "coma"
    override val percent = "por ciento"
    override val degree = "grado"
    override val degrees = "grados"

    private val units = ("cero uno dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince " +
        "dieciséis diecisiete dieciocho diecinueve veinte veintiuno veintidós veintitrés veinticuatro veinticinco " +
        "veintiséis veintisiete veintiocho veintinueve").split(' ')
    private val tens = " _ _ treinta cuarenta cincuenta sesenta setenta ochenta noventa".split(' ')
    private val hundreds = " ciento doscientos trescientos cuatrocientos quinientos seiscientos setecientos ochocientos novecientos".split(' ')

    /** [short]: "un" and "veintiún" before a noun such as "mil" or "millones". */
    private fun below1000(n: Int, short: Boolean): String {
        if (n == 100) return "cien"
        val parts = ArrayList<String>()
        if (n >= 100) parts += hundreds[n / 100]
        val r = n % 100
        if (r in 1..29) parts += units[r]
        else if (r >= 30) parts += if (r % 10 == 0) tens[r / 10] else "${tens[r / 10]} y ${units[r % 10]}"
        val said = parts.joinToString(" ")
        return when {
            !short -> said
            said.endsWith("veintiuno") -> said.dropLast(3) + "ún"
            said.endsWith("uno") -> said.dropLast(1)
            else -> said
        }
    }

    private fun below1000000(n: Int, short: Boolean): String {
        val t = n / 1000
        val r = n % 1000
        val parts = ArrayList<String>()
        if (t == 1) parts += "mil" else if (t > 1) parts += "${below1000(t, true)} mil"
        if (r > 0) parts += below1000(r, short)
        return parts.joinToString(" ")
    }

    override fun cardinal(n: Long): String {
        if (n == 0L) return units[0]
        val billions = (n / 1_000_000_000_000L).toInt()
        val millions = ((n / 1_000_000L) % 1_000_000L).toInt()
        val rest = (n % 1_000_000L).toInt()
        val parts = ArrayList<String>()
        if (billions == 1) parts += "un billón" else if (billions > 1) parts += "${below1000000(billions, true)} billones"
        if (millions == 1) parts += "un millón" else if (millions > 1) parts += "${below1000000(millions, true)} millones"
        if (rest > 0) parts += below1000000(rest, false)
        return parts.joinToString(" ")
    }
}

object French : Words("fr") {
    override val minus = "moins"
    override val point = "virgule"
    override val percent = "pour cent"
    override val degree = "degré"
    override val degrees = "degrés"

    private val units = "zéro un deux trois quatre cinq six sept huit neuf dix onze douze treize quatorze quinze seize".split(' ')
    private val tens = " _ vingt trente quarante cinquante soixante".split(' ')
    private val scales = listOf("", "mille", "million", "milliard", "billion")
    private val ordinal = Regex("^(er|re|e|ème|eme)(?![a-zà-ÿ])", RegexOption.IGNORE_CASE)

    /** [last]: nothing follows, so "quatre-vingts" and "deux cents" take their s. */
    private fun below100(n: Int, last: Boolean): String = when {
        n < 17 -> units[n]
        n < 20 -> "dix-${units[n - 10]}"
        n < 70 -> {
            val u = n % 10
            when (u) {
                0 -> tens[n / 10]
                1 -> "${tens[n / 10]} et un"
                else -> "${tens[n / 10]}-${units[u]}"
            }
        }
        n == 71 -> "soixante et onze"
        n < 80 -> "soixante-${below100(n - 60, last)}"
        n == 80 -> if (last) "quatre-vingts" else "quatre-vingt"
        else -> "quatre-vingt-${below100(n - 80, last)}"
    }

    private fun below1000(n: Int, last: Boolean): String {
        val h = n / 100
        val r = n % 100
        val parts = ArrayList<String>()
        if (h == 1) parts += "cent" else if (h > 1) parts += "${units[h]} cent" + if (r == 0 && last) "s" else ""
        if (r > 0) parts += below100(r, last)
        return parts.joinToString(" ")
    }

    override fun cardinal(n: Long): String {
        if (n == 0L) return units[0]
        return groups(n).joinToString(" ") { (v, scale) ->
            when (scale) {
                0 -> below1000(v, true)
                1 -> if (v == 1) "mille" else "${below1000(v, false)} mille"
                else -> "${below1000(v, true)} ${scales[scale]}${if (v > 1) "s" else ""}"
            }
        }
    }

    override fun isOrdinal(text: String, end: Int) = ordinal.containsMatchIn(text.substring(end))
}

object German : Words("de") {
    override val minus = "minus"
    override val point = "Komma"
    override val percent = "Prozent"
    override val degree = "Grad"
    override val degrees = "Grad"

    private val units = ("null eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf dreizehn vierzehn " +
        "fünfzehn sechzehn siebzehn achtzehn neunzehn").split(' ')
    private val tens = " _ zwanzig dreißig vierzig fünfzig sechzig siebzig achtzig neunzig".split(' ')
    private val scales = listOf("" to "", "" to "", "Million" to "Millionen", "Milliarde" to "Milliarden", "Billion" to "Billionen")

    /** [last]: a final one is "eins"; before "tausend" or "und" it is "ein". */
    private fun below100(n: Int, last: Boolean): String = when {
        n == 1 -> if (last) "eins" else "ein"
        n < 20 -> units[n]
        n % 10 == 0 -> tens[n / 10]
        else -> (if (n % 10 == 1) "ein" else units[n % 10]) + "und" + tens[n / 10]
    }

    private fun below1000(n: Int, last: Boolean): String {
        val h = n / 100
        val r = n % 100
        val hundred = if (h == 0) "" else (if (h == 1) "ein" else units[h]) + "hundert"
        return hundred + if (r > 0) below100(r, last) else ""
    }

    override fun cardinal(n: Long): String {
        if (n == 0L) return units[0]
        val big = ArrayList<String>()
        var small = ""
        for ((v, scale) in groups(n)) {
            when (scale) {
                0 -> small += below1000(v, true)
                1 -> small += (if (v == 1) "ein" else below1000(v, false)) + "tausend"
                else -> big += (if (v == 1) "eine" else below1000(v, true)) + " " +
                    if (v == 1) scales[scale].first else scales[scale].second
            }
        }
        if (small.isNotEmpty()) big += small
        return big.joinToString(" ")
    }
}

/**
 * The number words of Android's own ICU for [locale], which has them for every language. Used for
 * the downloaded languages; the five bundled ones have theirs written out above. Android makes ICU's
 * spellout rules public through MessageFormat's "spellout" argument. Tests set [engine] to ICU4J's,
 * the same rules, since a computer has no android.icu.
 */
object Spellout {
    private val formats = HashMap<Locale, android.icu.text.MessageFormat>()

    @Volatile var engine: (Locale, Long) -> String = { locale, n ->
        synchronized(formats) {
            formats.getOrPut(locale) { android.icu.text.MessageFormat("{0,spellout}", locale) }.format(arrayOf<Any>(n))
        }
    }

    // ICU marks where long words may break with soft hyphens ("tjugo\u00ADtre"), which a voice must not see.
    fun cardinal(locale: Locale, n: Long): String = engine(locale, n).replace("\u00AD", "")
}

/** A downloaded language's number words, from [Spellout], and the few words around numbers. */
class SpelledOut(
    lang: String,
    private val locale: Locale,
    override val minus: String,
    override val point: String,
    override val percent: String,
    override val degree: String,
    override val degrees: String,
    override val thousands: String,
    override val decimal: String,
    override val fractionAsNumber: Boolean,
    private val ordinal: Regex? = null,
) : Words(lang) {
    override fun cardinal(n: Long): String = Spellout.cardinal(locale, n)

    override fun isOrdinal(text: String, end: Int): Boolean =
        super.isOrdinal(text, end) || ordinal?.containsMatchIn(text.substring(end)) == true

    companion object {
        // A thousands separator of a space never matches inside a word, which is all these see.
        private const val SPACE = " "

        val ALL: Map<String, Words> = listOf(
            SpelledOut("ar", Locale("ar"), "سالب", "فاصلة", "بالمائة", "درجة", "درجات", ",", ".", true),
            SpelledOut("fi", Locale("fi"), "miinus", "pilkku", "prosenttia", "aste", "astetta", SPACE, ",", true),
            SpelledOut("hi", Locale("hi"), "ऋण", "दशमलव", "प्रतिशत", "डिग्री", "डिग्री", ",", ".", false),
            SpelledOut("it", Locale("it"), "meno", "virgola", "per cento", "grado", "gradi", ".", ",", true),
            SpelledOut("ja", Locale("ja"), "マイナス", "点", "パーセント", "度", "度", ",", ".", false),
            SpelledOut("ko", Locale("ko"), "마이너스", "점", "퍼센트", "도", "도", ",", ".", false),
            SpelledOut("nl", Locale("nl"), "min", "komma", "procent", "graad", "graden", ".", ",", true,
                Regex("^(e|ste|de)(?![a-z])", RegexOption.IGNORE_CASE)),
            SpelledOut("no", Locale("nb"), "minus", "komma", "prosent", "grad", "grader", SPACE, ",", true),
            SpelledOut("pl", Locale("pl"), "minus", "przecinek", "procent", "stopień", "stopni", SPACE, ",", true),
            SpelledOut("sv", Locale("sv"), "minus", "komma", "procent", "grad", "grader", SPACE, ",", true,
                Regex("^:(a|e)(?![a-zåäö])", RegexOption.IGNORE_CASE)),
        ).associateBy { it.lang }
    }
}
