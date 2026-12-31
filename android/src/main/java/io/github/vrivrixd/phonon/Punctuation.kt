package io.github.vrivrixd.phonon

/** How many symbols are read by name, as NVDA's symbol levels: each level adds to the one before. */
enum class PunctuationLevel { NONE, SOME, MOST, ALL }

/**
 * Symbols read by name, the way NVDA's symbol processing works: each symbol has the level from
 * which it is spoken, and below that level it is either kept for the voice to pause on (sentence
 * punctuation, brackets, dashes) or dropped. A run of four or more of the same symbol is read as
 * a count ("4 hífen"), and three dots as an ellipsis.
 *
 * Numbers, amounts, dates, times, codes, e-mail addresses and links are left as written: the
 * runtime reads those in context ("R$ 10,50", "27/12", "50%"), better than symbol names would.
 * The names of the five bundled languages were written for this app; the downloaded languages'
 * come from Unicode CLDR (SymbolNames.kt).
 */
object Punctuation {
    private enum class Keep { NEVER, ALWAYS, NOREP }

    private class Symbol(val level: PunctuationLevel, val keep: Keep, val names: List<String>)

    private val LANGS = listOf("pt", "en", "es", "fr", "de")
    private val symbols = HashMap<Char, Symbol>()

    private fun s(c: Char, level: PunctuationLevel, keep: Keep, pt: String, en: String, es: String, fr: String, de: String) {
        symbols[c] = Symbol(level, keep, listOf(pt, en, es, fr, de))
    }

    private const val ELLIPSIS = '…'

    /** From how many of the same symbol in a row they are read as a count, as in NVDA. */
    private const val REPEAT = 4

    init {
        val some = PunctuationLevel.SOME
        val most = PunctuationLevel.MOST
        val all = PunctuationLevel.ALL
        val never = Keep.NEVER
        val always = Keep.ALWAYS
        val norep = Keep.NOREP
        s('.', all, norep, "ponto", "dot", "punto", "point", "Punkt")
        s(',', all, norep, "vírgula", "comma", "coma", "virgule", "Komma")
        s(';', most, norep, "ponto e vírgula", "semicolon", "punto y coma", "point-virgule", "Semikolon")
        s(':', most, norep, "dois pontos", "colon", "dos puntos", "deux-points", "Doppelpunkt")
        s('?', all, norep, "interrogação", "question mark", "interrogación", "point d'interrogation", "Fragezeichen")
        s('!', all, norep, "exclamação", "exclamation mark", "exclamación", "point d'exclamation", "Ausrufezeichen")
        s('¿', all, norep, "abre interrogação", "inverted question mark", "abre interrogación", "point d'interrogation inversé", "umgekehrtes Fragezeichen")
        s('¡', all, norep, "abre exclamação", "inverted exclamation mark", "abre exclamación", "point d'exclamation inversé", "umgekehrtes Ausrufezeichen")
        s(ELLIPSIS, all, norep, "reticências", "ellipsis", "puntos suspensivos", "points de suspension", "Auslassungspunkte")
        s('(', most, always, "abre parênteses", "left paren", "abre paréntesis", "parenthèse ouvrante", "Klammer auf")
        s(')', most, always, "fecha parênteses", "right paren", "cierra paréntesis", "parenthèse fermante", "Klammer zu")
        s('[', most, always, "abre colchetes", "left bracket", "abre corchete", "crochet ouvrant", "eckige Klammer auf")
        s(']', most, always, "fecha colchetes", "right bracket", "cierra corchete", "crochet fermant", "eckige Klammer zu")
        s('{', most, always, "abre chaves", "left brace", "abre llave", "accolade ouvrante", "geschweifte Klammer auf")
        s('}', most, always, "fecha chaves", "right brace", "cierra llave", "accolade fermante", "geschweifte Klammer zu")
        s('"', most, norep, "aspas", "quote", "comillas", "guillemets", "Anführungszeichen")
        s('“', most, norep, "abre aspas", "left quote", "abre comillas", "guillemet ouvrant", "Anführungszeichen auf")
        s('”', most, norep, "fecha aspas", "right quote", "cierra comillas", "guillemet fermant", "Anführungszeichen zu")
        s('«', most, norep, "abre aspas", "left quote", "abre comillas", "guillemet ouvrant", "Anführungszeichen auf")
        s('»', most, norep, "fecha aspas", "right quote", "cierra comillas", "guillemet fermant", "Anführungszeichen zu")
        s('\'', all, norep, "apóstrofo", "apostrophe", "apóstrofo", "apostrophe", "Apostroph")
        s('‘', all, norep, "abre aspas simples", "left single quote", "abre comilla simple", "guillemet simple ouvrant", "einfaches Anführungszeichen auf")
        s('’', all, norep, "apóstrofo", "apostrophe", "apóstrofo", "apostrophe", "Apostroph")
        s('-', most, norep, "hífen", "dash", "guion", "tiret", "Bindestrich")
        s('–', most, norep, "traço", "en dash", "semirraya", "tiret demi-cadratin", "Halbgeviertstrich")
        s('—', most, norep, "travessão", "em dash", "raya", "tiret cadratin", "Gedankenstrich")
        s('_', most, never, "sublinhado", "underline", "guion bajo", "soulignement", "Unterstrich")
        s('/', some, never, "barra", "slash", "barra", "barre oblique", "Schrägstrich")
        s('\\', most, never, "barra invertida", "backslash", "barra invertida", "barre oblique inversée", "umgekehrter Schrägstrich")
        s('|', most, never, "barra vertical", "bar", "barra vertical", "barre verticale", "senkrechter Strich")
        s('@', some, never, "arroba", "at", "arroba", "arobase", "at")
        s('#', some, never, "cerquilha", "number sign", "almohadilla", "dièse", "Raute")
        s('$', all, norep, "cifrão", "dollar", "dólar", "dollar", "Dollar")
        s('€', all, norep, "euro", "euro", "euro", "euro", "Euro")
        s('£', all, norep, "libra", "pound", "libra", "livre", "Pfund")
        s('%', some, never, "por cento", "percent", "por ciento", "pour cent", "Prozent")
        s('&', some, never, "e comercial", "and", "y comercial", "et commercial", "und-Zeichen")
        s('*', some, never, "asterisco", "star", "asterisco", "astérisque", "Stern")
        s('+', some, never, "mais", "plus", "más", "plus", "plus")
        s('=', some, never, "igual", "equals", "igual", "égal", "gleich")
        s('<', some, never, "menor que", "less than", "menor que", "inférieur à", "kleiner als")
        s('>', some, never, "maior que", "greater than", "mayor que", "supérieur à", "größer als")
        s('^', most, never, "circunflexo", "caret", "circunflejo", "accent circonflexe", "Zirkumflex")
        s('~', most, never, "til", "tilde", "tilde", "tilde", "Tilde")
        s('`', most, never, "acento grave", "grave accent", "acento grave", "accent grave", "Gravis")
        s('§', some, never, "parágrafo", "section", "sección", "paragraphe", "Paragraf")
        s('¶', some, never, "marca de parágrafo", "pilcrow", "calderón", "pied-de-mouche", "Absatzzeichen")
        s('°', some, never, "graus", "degrees", "grados", "degrés", "Grad")
        s('•', some, never, "marcador", "bullet", "viñeta", "puce", "Aufzählungszeichen")
        s('·', most, never, "ponto médio", "middle dot", "punto medio", "point médian", "Mittelpunkt")
        s('×', some, never, "vezes", "times", "por", "fois", "mal")
        s('÷', some, never, "dividido por", "divided by", "dividido entre", "divisé par", "geteilt durch")
        s('±', some, never, "mais ou menos", "plus or minus", "más o menos", "plus ou moins", "plus minus")
        s('→', some, never, "seta para a direita", "right arrow", "flecha derecha", "flèche droite", "Pfeil nach rechts")
        s('←', some, never, "seta para a esquerda", "left arrow", "flecha izquierda", "flèche gauche", "Pfeil nach links")
        s('↑', some, never, "seta para cima", "up arrow", "flecha arriba", "flèche haut", "Pfeil nach oben")
        s('↓', some, never, "seta para baixo", "down arrow", "flecha abajo", "flèche bas", "Pfeil nach unten")
    }

    private const val OPENING = "([{\"'“‘«¿¡"
    private const val CLOSING = ".,;:!?)]}\"'”’»…"
    private val TOKEN = Regex("\\S+|\\s+")
    private val SPACES = Regex("[ \\t]{2,}")
    private val EMAIL = Regex("[\\p{L}\\p{N}._%+-]+@[\\p{L}\\p{N}-]+(\\.[\\p{L}\\p{N}-]+)+")
    private val LINK = Regex("^(https?://|www\\.)", RegexOption.IGNORE_CASE)

    /** A currency or unit sign standing apart from its number, as in "R$ 10" or "50 %". */
    private val SIGN = Regex("[A-Z]{0,3}[$€£¥₹₩]|[%‰°]")

    /** The name of the symbol [text], when it is a single symbol, as when moving by character. */
    fun name(text: String, lang: String): String? {
        val c = text.singleOrNull() ?: return null
        return symbols[c]?.let { nameOf(it, c, lang) }
    }

    private fun nameOf(symbol: Symbol, c: Char, lang: String): String {
        val i = LANGS.indexOf(lang)
        if (i >= 0) return symbol.names[i]
        // The downloaded languages' names come from CLDR, in SymbolNames.kt.
        return SYMBOL_NAMES[lang]?.get(c) ?: symbol.names[1]
    }

    /** [text] with its symbols read as [level] asks, in [lang]. */
    fun process(text: String, lang: String, level: PunctuationLevel): String {
        if (text.none { it in symbols }) return text
        val tokens = TOKEN.findAll(text).map { it.value }.toList()
        val out = StringBuilder(text.length + 32)
        for ((i, token) in tokens.withIndex()) {
            if (token[0].isWhitespace()) {
                out.append(token)
                continue
            }
            var start = 0
            var end = token.length
            while (start < end && token[start] in OPENING) start++
            while (end > start && token[end - 1] in CLOSING) end--
            val core = token.substring(start, end)
            if (core.isNotEmpty() && leftAsWritten(core, tokens, i)) {
                read(token.substring(0, start), lang, level, out)
                out.append(core)
                read(token.substring(end), lang, level, out)
            } else {
                read(token, lang, level, out)
            }
        }
        return SPACES.replace(out, " ").trim()
    }

    private fun leftAsWritten(core: String, tokens: List<String>, i: Int): Boolean {
        if (core.any { it.isDigit() } || LINK.containsMatchIn(core) || EMAIL.matches(core)) return true
        if (!SIGN.matches(core)) return false
        fun word(at: Int) = tokens.getOrNull(at)?.takeIf { !it[0].isWhitespace() }
        return listOfNotNull(word(i - 2), word(i + 2)).any { neighbour -> neighbour.any { it.isDigit() } }
    }

    private fun read(part: String, lang: String, level: PunctuationLevel, out: StringBuilder) {
        var i = 0
        while (i < part.length) {
            val c = part[i]
            val symbol = symbols[c]
            // "#️⃣" and "*️⃣" are emoji, read by their names later.
            if (symbol == null || part.getOrNull(i + 1).let { it == '\uFE0F' || it == '\u20E3' }) {
                out.append(c)
                i++
                continue
            }
            var run = 1
            while (i + run < part.length && part[i + run] == c) run++
            when {
                run >= REPEAT -> {
                    val text = part.substring(i, i + run)
                    when {
                        level >= symbol.level -> out.append(' ').append(run).append(' ').append(nameOf(symbol, c, lang)).append(' ')
                        symbol.keep != Keep.NEVER -> out.append(text)
                        else -> out.append(' ')
                    }
                    i += run
                }
                c == '.' && run == 3 -> {
                    one(symbols.getValue(ELLIPSIS), ELLIPSIS, "...", lang, level, out)
                    i += 3
                }
                else -> {
                    one(symbol, c, c.toString(), lang, level, out)
                    i++
                }
            }
        }
    }

    private fun one(symbol: Symbol, c: Char, text: String, lang: String, level: PunctuationLevel, out: StringBuilder) {
        val spoken = level >= symbol.level
        val suffix = if (symbol.keep == Keep.ALWAYS || (symbol.keep == Keep.NOREP && !spoken)) text else " "
        if (spoken) out.append(' ').append(nameOf(symbol, c, lang))
        out.append(suffix)
    }
}
