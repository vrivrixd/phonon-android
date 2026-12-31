package io.github.vrivrixd.phonon

import java.util.Locale

/**
 * The languages Phonon speaks: five in the bundled multilingual model, and ten more, each its own
 * model, downloaded from this repository's "language-packs" release ([LanguagePacks]).
 *
 * @param code the runtime's language code, which is also how the app knows the language.
 * @param locale what its downloaded voices speak; bundled voices carry their own locale.
 */
class Language(val code: String, val locale: Locale, val pack: PackInfo? = null) {
    val bundled: Boolean get() = pack == null

    /** The language's name in [display], capitalized: "Norueguês", rather than CLDR's "bokmål norueguês". */
    fun name(display: Locale = Locale.getDefault()): String =
        Locale(code).getDisplayLanguage(display).replaceFirstChar { it.titlecase(display) }
}

/** A downloadable pack: its file in the release, its SHA-256 and size, and its voices' names. */
class PackInfo(val sha256: String, val size: Long, val voices: List<String>) {
    fun fileName(code: String) = "phonon-$code.zip"
}

object Languages {
    val BUNDLED = listOf("pt", "en", "es", "fr", "de").map { Language(it, Locale(it)) }

    /** Pinned by scripts/verify-language-packs.py, which checked every file against Gradium's. */
    val EXTRA: List<Language> = PACKS.map { (code, tag, info) -> Language(code, Locale.forLanguageTag(tag), info) }

    val ALL: List<Language> = BUNDLED + EXTRA

    fun byCode(code: String?): Language? = ALL.firstOrNull { it.code == code }

    /** The language as Android names it: Norwegian is "nb" there, "no" in the runtime. */
    fun androidLocale(code: String): Locale = Locale(byCode(code)?.locale?.language ?: code)

    /**
     * A language as Android names it (two or three letters, as "nb", "nob" or "no" for
     * Norwegian) to one of [ALL], or null.
     */
    fun code(language: String?): String? {
        if (language.isNullOrEmpty()) return null
        val iso3 = when (val lower = language.lowercase(Locale.ROOT)) {
            "fre" -> "fra"
            "ger" -> "deu"
            "nb", "nob", "no", "nor", "nn", "nno" -> return "no"
            else -> try {
                Locale.forLanguageTag(lower).isO3Language
            } catch (e: Exception) {
                return null
            }
        }
        return ALL.firstOrNull { Locale(it.code).isO3Language == iso3 }?.code
    }
}
