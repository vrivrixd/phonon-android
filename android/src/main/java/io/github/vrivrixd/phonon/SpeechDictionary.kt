package io.github.vrivrixd.phonon

import android.content.Context
import android.os.Process
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * Where an entry's original text may match: the types of NVDA's speech dictionaries, with the
 * number each has in NVDA's .dic files.
 */
enum class EntryType(val nvda: Int) {
    WORD(2), ANYWHERE(0), REGEX(1), PART_OF_WORD(3), START_OF_WORD(4), END_OF_WORD(5), WILDCARDS(6),
}

/**
 * One line of the speech dictionary: [original] is read as [replacement]. A regular expression's
 * replacement may bring back what a group matched with \1, \2 and so on, and a backslash with \\.
 */
class DictionaryEntry(
    val original: String,
    val replacement: String,
    val caseSensitive: Boolean = false,
    val type: EntryType = EntryType.WORD,
    val comment: String = "",
) {
    /** Null if a regular expression does not compile. */
    private val pattern: Regex? = try {
        val flags = if (caseSensitive) 0 else Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
        val q = Pattern.quote(original)
        // Word edges spelled out rather than \b, which on a computer knows only ASCII letters.
        val source = when (type) {
            EntryType.REGEX -> fromPython(original)
            EntryType.ANYWHERE -> q
            EntryType.WORD -> "(?<![$WORD_CHAR])$q(?![$WORD_CHAR])"
            EntryType.PART_OF_WORD -> "(?<=[$WORD_CHAR])$q|$q(?=[$WORD_CHAR])"
            EntryType.START_OF_WORD -> "(?<![$WORD_CHAR])$q(?=[$WORD_CHAR])"
            EntryType.END_OF_WORD -> "(?<=[$WORD_CHAR])$q(?![$WORD_CHAR])"
            EntryType.WILDCARDS -> wildcards(original)
        }
        if (original.isEmpty()) null else Pattern.compile(source, flags).toRegex()
    } catch (e: PatternSyntaxException) {
        null
    }

    val valid: Boolean get() = pattern != null

    fun apply(text: String): String {
        val regex = pattern ?: return text
        return try {
            if (type == EntryType.REGEX) regex.replace(text) { expand(it) } else regex.replace(text) { replacement }
        } catch (e: RuntimeException) {
            text
        }
    }

    private fun expand(match: MatchResult): String {
        val out = StringBuilder()
        var i = 0
        while (i < replacement.length) {
            val c = replacement[i]
            val next = replacement.getOrNull(i + 1)
            when {
                c == '\\' && next == '\\' -> { out.append('\\'); i += 2 }
                c == '\\' && next == 'g' && replacement.getOrNull(i + 2) == '<' -> {
                    // Python's \g<1>, as NVDA's dictionaries may have it.
                    val close = replacement.indexOf('>', i + 3)
                    val group = if (close < 0) null else replacement.substring(i + 3, close).toIntOrNull()
                    if (group == null) { out.append(c); i++ } else {
                        if (group < match.groupValues.size) out.append(match.groups[group]?.value.orEmpty())
                        i = close + 1
                    }
                }
                c == '\\' && next != null && next.isDigit() -> {
                    val group = next - '0'
                    if (group < match.groupValues.size) out.append(match.groups[group]?.value.orEmpty())
                    i += 2
                }
                else -> { out.append(c); i++ }
            }
        }
        return out.toString()
    }

    fun copy(
        original: String = this.original,
        replacement: String = this.replacement,
        caseSensitive: Boolean = this.caseSensitive,
        type: EntryType = this.type,
        comment: String = this.comment,
    ) = DictionaryEntry(original, replacement, caseSensitive, type, comment)

    private companion object {
        const val WORD_CHAR = "\\p{L}\\p{N}\\p{M}_"

        /** Python's named groups, which NVDA's expressions may use, in Java's spelling. */
        fun fromPython(pattern: String) =
            pattern.replace("(?P<", "(?<").replace(Regex("""\(\?P=(\w+)\)"""), "\\\\k<$1>")

        /** Shell wildcards as NVDA reads them: * any text, ? one character, [abc] and [!abc] sets. */
        fun wildcards(pattern: String): String {
            val out = StringBuilder()
            var i = 0
            while (i < pattern.length) {
                val c = pattern[i]
                when {
                    c == '*' -> out.append(".*")
                    c == '?' -> out.append('.')
                    c == '[' && pattern.indexOf(']', i + 2) > 0 -> {
                        val close = pattern.indexOf(']', i + 2)
                        var set = pattern.substring(i + 1, close).replace("\\", "\\\\")
                        if (set.startsWith("!")) set = "^" + set.substring(1) else if (set.startsWith("^")) set = "\\" + set
                        out.append('[').append(set).append(']')
                        i = close
                    }
                    else -> out.append(Pattern.quote(c.toString()))
                }
                i++
            }
            return out.toString()
        }
    }
}

/**
 * The words the person wants read another way, applied to all speech in order, before symbols
 * are read. The settings screen writes it and the engine, in another process, reads it, so it is
 * a file replaced atomically, in the storage that opens before the first unlock.
 */
object SpeechDictionary {
    private const val FILE = "dictionary.json"

    private class Cache(val stamp: Long, val entries: List<DictionaryEntry>)

    @Volatile private var cache: Cache? = null

    private fun file(context: Context) = File(Storage.device(context).filesDir, FILE)

    fun entries(context: Context): List<DictionaryEntry> {
        val file = file(context)
        val stamp = if (file.isFile) file.lastModified() * 31 + file.length() else 0L
        cache?.takeIf { it.stamp == stamp }?.let { return it.entries }
        val entries = try {
            if (stamp == 0L) emptyList() else parse(file.readText())
        } catch (e: Exception) {
            Log.w("PhononDictionary", "could not read the dictionary", e)
            emptyList()
        }
        cache = Cache(stamp, entries)
        return entries
    }

    fun save(context: Context, entries: List<DictionaryEntry>) {
        val array = JSONArray()
        for (e in entries) {
            array.put(
                JSONObject()
                    .put("original", e.original)
                    .put("replacement", e.replacement)
                    .put("caseSensitive", e.caseSensitive)
                    .put("type", e.type.name)
                    .put("comment", e.comment),
            )
        }
        val dir = Storage.device(context).filesDir
        val temp = File(dir, "dictionary.${Process.myPid()}.tmp")
        temp.writeText(array.toString(1))
        check(temp.renameTo(file(context))) { "could not save the dictionary" }
        cache = null
    }

    fun apply(context: Context, text: String): String {
        val entries = entries(context)
        if (entries.isEmpty()) return text
        return entries.fold(text) { t, entry -> entry.apply(t) }
    }

    private fun parse(text: String): List<DictionaryEntry> {
        val array = JSONArray(text)
        return (0 until array.length()).map {
            val o = array.getJSONObject(it)
            DictionaryEntry(
                o.getString("original"),
                o.optString("replacement"),
                o.optBoolean("caseSensitive"),
                EntryType.entries.firstOrNull { t -> t.name == o.optString("type") } ?: EntryType.WORD,
                o.optString("comment"),
            )
        }
    }

    /**
     * Entries from an NVDA dictionary (.dic): UTF-8, one entry a line, its original, replacement,
     * case flag and type separated by tabs, a # escaped as \#, and comment lines starting with #
     * before the entry they describe. Lines that are not entries are skipped, as NVDA does.
     */
    fun fromDic(text: String): List<DictionaryEntry> {
        val out = ArrayList<DictionaryEntry>()
        var comment = ""
        for (raw in text.removePrefix("\uFEFF").split('\n')) {
            val line = raw.trimEnd('\r', '\n')
            if (line.isBlank()) {
                comment = ""
                continue
            }
            if (line.startsWith("#")) {
                comment = if (comment.isEmpty()) line.substring(1) else comment + " " + line.substring(1)
                continue
            }
            val fields = line.split('\t')
            if (fields.size != 4) continue
            val type = EntryType.entries.firstOrNull { it.nvda == fields[3].trim().toIntOrNull() }
            val case = fields[2].trim().toIntOrNull()
            if (type != null && case != null && fields[0].isNotEmpty()) {
                out += DictionaryEntry(fields[0].replace("\\#", "#"), fields[1].replace("\\#", "#"), case != 0, type, comment)
            }
            comment = ""
        }
        return out
    }

    /** [entries] as an NVDA dictionary, which NVDA can import as it is. */
    fun toDic(entries: List<DictionaryEntry>): String {
        val out = StringBuilder("\uFEFF")
        for (e in entries) {
            if (e.comment.isNotEmpty()) out.append('#').append(e.comment.replace('\n', ' ')).append("\r\n")
            out.append(e.original.replace("#", "\\#")).append('\t')
                .append(e.replacement.replace("#", "\\#")).append('\t')
                .append(if (e.caseSensitive) 1 else 0).append('\t')
                .append(e.type.nvda).append("\r\n")
        }
        return out.toString()
    }
}
