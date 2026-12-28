package io.github.vrivrixd.phonon

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.UUID

/**
 * Voices the person added from files. Each is copied into the app's own storage, which no other
 * app can see, so the original file can be deleted afterwards. A voice keeps an id for life, so
 * renaming it changes nothing that apps or the engine remember; only the name shown changes.
 *
 * The settings screen writes here and the engine, in another process, reads, so the list lives in
 * a file replaced atomically.
 */
object ImportedVoices {
    const val MAX_BYTES = 4 * 1024 * 1024
    const val MAX_VOICES = 64
    const val MAX_NAME = 80

    /** The encoder the bundled model takes voices from: "embeddings_ext" in its config.json. */
    private const val ENCODER = "ba7a5a45@300"

    /** Utterance parameters of a preview. The engine heeds them only from this app. */
    const val PREVIEW_VOICE = "io.github.vrivrixd.phonon.previewVoice"
    const val PREVIEW_LOCALE = "io.github.vrivrixd.phonon.previewLocale"

    private const val DRAFT = "draft-"
    private const val ADDED = "imported-"
    private val ID = Regex("(draft|imported)-[0-9a-f]{32}")

    class ImportException(val reason: Reason) : Exception(reason.name)

    enum class Reason { NOT_A_VOICE, NAME_INVALID, NAME_TAKEN, TOO_MANY }

    private data class Cache(val stamp: Long, val voices: List<CatalogVoice>)

    @Volatile private var cache: Cache? = null

    private fun dir(context: Context) = File(context.filesDir, "voices")
    private fun index(context: Context) = File(dir(context), "index.json")

    /** Where the engine loads a voice from. */
    fun file(context: Context, id: String) = File(dir(context), "$id.safetensors")

    fun list(context: Context): List<CatalogVoice> {
        // These are private, so they wait for the first unlock after a restart.
        if (!Storage.unlocked(context)) return emptyList()
        val index = index(context)
        val stamp = if (index.isFile) index.lastModified() * 31 + index.length() else 0L
        cache?.takeIf { it.stamp == stamp }?.let { return it.voices }
        val voices = try {
            if (stamp == 0L) emptyList() else parse(index.readText())
        } catch (e: Exception) {
            emptyList()
        }
        cache = Cache(stamp, voices)
        return voices
    }

    /** A voice file copied in as a draft, to hear before adding it. */
    class Draft(val id: String, val otherModel: Boolean)

    /**
     * Copy a voice file in as a draft. One made for another version of the model is taken too,
     * without the record the runtime would refuse it for: the person hears it before adding it.
     */
    @Synchronized
    fun stage(context: Context, input: InputStream): Draft {
        if (list(context).size >= MAX_VOICES) throw ImportException(Reason.TOO_MANY)
        val data = input.readBytesUpTo(MAX_BYTES + 1)
        if (data.size > MAX_BYTES || !isVoiceFile(data)) throw ImportException(Reason.NOT_A_VOICE)
        val otherModel = madeForAnotherModel(data)
        discardDrafts(context)
        dir(context).mkdirs()
        val id = DRAFT + UUID.randomUUID().toString().replace("-", "")
        file(context, id).writeBytes(if (otherModel) withoutEncoderRecord(data) else data)
        return Draft(id, otherModel)
    }

    fun discardDrafts(context: Context) {
        dir(context).listFiles()?.forEach { if (it.name.startsWith(DRAFT)) it.delete() }
    }

    /** Keep the draft [id] as a voice called [name] that speaks [locale]. */
    @Synchronized
    fun add(context: Context, id: String, name: String, locale: Locale): CatalogVoice {
        val clean = checkName(context, name, null)
        val voice = CatalogVoice(clean, locale, character = false, id = ADDED + id.removePrefix(DRAFT), imported = true)
        check(file(context, id).renameTo(file(context, voice.id))) { "could not store the voice" }
        write(context, list(context) + voice)
        return voice
    }

    /** Correct the language a voice speaks. */
    @Synchronized
    fun setLocale(context: Context, id: String, locale: Locale) =
        write(context, list(context).map { if (it.id == id) it.copy(locale = locale) else it })

    /** The voice a preview asks for by id, speaking [locale]: a draft, or an added voice. */
    fun forPreview(context: Context, id: String?, locale: String?): CatalogVoice? {
        if (id == null || locale == null || !ID.matches(id) || !file(context, id).isFile) return null
        return CatalogVoice(id, Locale.forLanguageTag(locale), character = false, id = id, imported = true)
    }

    @Synchronized
    fun rename(context: Context, id: String, name: String) {
        val clean = checkName(context, name, id)
        write(context, list(context).map { if (it.id == id) it.copy(name = clean) else it })
    }

    @Synchronized
    fun remove(context: Context, id: String) {
        write(context, list(context).filter { it.id != id })
        file(context, id).delete()
    }

    private fun checkName(context: Context, name: String, self: String?): String {
        val clean = name.trim()
        if (!validName(clean)) throw ImportException(Reason.NAME_INVALID)
        if (Voices.all(context).any { it.id != self && it.name.equals(clean, ignoreCase = true) }) {
            throw ImportException(Reason.NAME_TAKEN)
        }
        return clean
    }

    private fun write(context: Context, voices: List<CatalogVoice>) {
        val array = JSONArray()
        for (v in voices) array.put(JSONObject().put("id", v.id).put("name", v.name).put("locale", v.locale.toLanguageTag()))
        val temp = File(dir(context), "index.tmp")
        temp.writeText(array.toString())
        check(temp.renameTo(index(context))) { "could not save the voice list" }
        cache = null
    }

    private fun parse(text: String): List<CatalogVoice> {
        val array = JSONArray(text)
        return (0 until array.length()).map {
            val o = array.getJSONObject(it)
            CatalogVoice(o.getString("name"), Locale.forLanguageTag(o.getString("locale")), false, o.getString("id"), true)
        }
    }

    private fun InputStream.readBytesUpTo(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (out.size() < limit) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    fun validName(name: String) = name.length in 1..MAX_NAME && name.none { it.isISOControl() }

    /**
     * Whether [data] is a Phonon voice: a safetensors file holding one F32 tensor
     * "speaker_wavs" of shape [1, 512, 125], like the catalog's voices, whatever model it was
     * made for.
     */
    fun isVoiceFile(data: ByteArray): Boolean {
        if (data.size < 8) return false
        var headerSize = 0L
        for (i in 7 downTo 0) headerSize = (headerSize shl 8) or (data[i].toLong() and 0xff)
        if (headerSize <= 0 || headerSize > 65536 || 8 + headerSize > data.size) return false
        val header = String(data, 8, headerSize.toInt(), Charsets.UTF_8).filterNot { it.isWhitespace() }
        val tensor = Regex("\"speaker_wavs\":\\{([^}]*)\\}").find(header)?.groupValues?.get(1) ?: return false
        if (!tensor.contains("\"dtype\":\"F32\"") || !tensor.contains("\"shape\":[1,512,125]")) return false
        return data.size.toLong() == 8 + headerSize + LATENT_BYTES
    }

    /**
     * Whether the voice [data] records an encoder other than the one the bundled model takes
     * ("sig@epoch", or "model_ext"). The runtime refuses such a file; older voices record none.
     */
    fun madeForAnotherModel(data: ByteArray): Boolean {
        val header = header(data)
        val ext = Regex("\"model_ext\":\"([^\"]*)\"").find(header)?.groupValues?.get(1)
        val sig = Regex("\"sig\":\"([^\"]*)\"").find(header)?.groupValues?.get(1)
        val epoch = Regex("\"epoch\":\"([^\"]*)\"").find(header)?.groupValues?.get(1)
        val recorded = ext ?: if (sig != null && epoch != null) "$sig@$epoch" else return false
        return recorded != ENCODER
    }

    /** The voice [data] with a plain header, recording no encoder. The latents are untouched. */
    fun withoutEncoderRecord(data: ByteArray): ByteArray {
        val plain = """{"speaker_wavs":{"dtype":"F32","shape":[1,512,125],"data_offsets":[0,$LATENT_BYTES]}}"""
        // Padded with spaces to a multiple of 8, as safetensors writers do.
        val header = plain.padEnd((plain.length + 7) / 8 * 8).toByteArray(Charsets.UTF_8)
        val size = ByteArray(8) { ((header.size.toLong() shr (8 * it)) and 0xff).toByte() }
        return size + header + data.copyOfRange(data.size - LATENT_BYTES, data.size)
    }

    private fun header(data: ByteArray): String {
        var headerSize = 0L
        for (i in 7 downTo 0) headerSize = (headerSize shl 8) or (data[i].toLong() and 0xff)
        return String(data, 8, headerSize.toInt(), Charsets.UTF_8).filterNot { it.isWhitespace() }
    }

    private const val LATENT_BYTES = 512 * 125 * 4
}
