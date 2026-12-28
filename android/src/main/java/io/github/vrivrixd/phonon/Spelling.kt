package io.github.vrivrixd.phonon

/**
 * Names for a letter or digit read on its own, as screen readers ask when moving by character or
 * typing. The model was made for sentences and is unclear on a lone "b"; it reads "bê" well.
 */
object Spelling {
    private const val LETTERS = "abcdefghijklmnopqrstuvwxyz"

    private val letters = mapOf(
        "pt" to "á bê cê dê é efe gê agá i jota cá ele eme ene ó pê quê erre esse tê u vê dáblio xis ípsilon zê",
        "en" to "ay bee see dee ee eff jee aitch eye jay kay el em en oh pee cue ar ess tee you vee double-you ex why zee",
        "es" to "a be ce de e efe ge hache i jota ka ele eme ene o pe cu erre ese te u uve uve_doble equis ye zeta",
        "fr" to "a bé cé dé e effe gé ache i ji ka elle emme enne o pé ku erre esse té u vé double_vé ixe i_grec zède",
        "de" to "ah beh zeh deh eh eff geh hah ih jott kah ell emm enn oh peh kuh err ess teh uh fau weh iks ypsilon zett",
    ).mapValues { (_, names) -> names.split(' ').map { it.replace('_', ' ') } }

    private val digits = mapOf(
        "pt" to "zero um dois três quatro cinco seis sete oito nove",
        "en" to "zero one two three four five six seven eight nine",
        "es" to "cero uno dos tres cuatro cinco seis siete ocho nueve",
        "fr" to "zéro un deux trois quatre cinq six sept huit neuf",
        "de" to "null eins zwei drei vier fünf sechs sieben acht neun",
    ).mapValues { (_, names) -> names.split(' ') }

    private val accented = mapOf(
        "pt" to mapOf(
            'á' to "a agudo", 'à' to "a crase", 'â' to "a circunflexo", 'ã' to "a til", 'é' to "é agudo",
            'ê' to "é circunflexo", 'í' to "i agudo", 'ó' to "ó agudo", 'ô' to "ó circunflexo", 'õ' to "ó til",
            'ú' to "u agudo", 'ü' to "u trema", 'ç' to "cê cedilha", 'ñ' to "ene til",
        ),
        "es" to mapOf(
            'á' to "a con acento", 'é' to "e con acento", 'í' to "i con acento", 'ó' to "o con acento",
            'ú' to "u con acento", 'ü' to "u con diéresis", 'ñ' to "eñe", 'ç' to "ce cedilla",
        ),
        "fr" to mapOf(
            'é' to "e accent aigu", 'è' to "e accent grave", 'ê' to "e accent circonflexe", 'ë' to "e tréma",
            'à' to "a accent grave", 'â' to "a accent circonflexe", 'î' to "i accent circonflexe", 'ï' to "i tréma",
            'ô' to "o accent circonflexe", 'ù' to "u accent grave", 'û' to "u accent circonflexe", 'ü' to "u tréma",
            'ç' to "cé cédille", 'œ' to "e dans l'o", 'æ' to "e dans l'a",
        ),
        "de" to mapOf('ä' to "a Umlaut", 'ö' to "o Umlaut", 'ü' to "u Umlaut", 'ß' to "Eszett"),
    )

    /** The name of [text] in [lang] if it is one letter, digit or symbol and nothing else, or null. */
    fun name(text: String, lang: String, country: String = ""): String? {
        val single = text.trim().singleOrNull() ?: return null
        val c = single.lowercaseChar()
        Punctuation.name(single.toString(), lang)?.let { return it }
        if (c == 'z' && lang == "en" && country == "GB") return "zed"
        val letter = LETTERS.indexOf(c)
        return when {
            letter >= 0 -> letters[lang]?.get(letter)
            c in '0'..'9' -> digits[lang]?.get(c - '0')
            else -> accented[lang]?.get(c)
        }
    }
}
