package io.github.vrivrixd.phonon

import android.content.Context
import android.os.Process
import java.io.File
import java.util.Properties

/**
 * The engine's settings. The settings screen writes them and the engine, in another process, reads
 * them for every utterance. SharedPreferences does not see another process's changes, so they live
 * in a small file, replaced atomically. It is in the storage that opens before the first unlock.
 */
object Prefs {
    private const val OLD_PREFS = "phonon"

    private const val FILE = "settings.properties"

    private fun file(context: Context) = File(Storage.device(context).filesDir, FILE)

    private fun read(context: Context): Properties {
        val file = file(context)
        if (!file.exists()) {
            // Before the first unlock the older settings cannot be read yet: defaults, for now.
            if (!Storage.unlocked(context)) return Properties()
            write(context, fromOlderVersion(context))
        }
        return Properties().apply { file.inputStream().use { load(it) } }
    }

    private fun write(context: Context, values: Properties) {
        val temp = File(Storage.device(context).filesDir, "settings.${Process.myPid()}.tmp")
        temp.outputStream().use { values.store(it, null) }
        check(temp.renameTo(file(context))) { "could not save the settings" }
    }

    // Keeps what was chosen in 1.1 and 1.2, which kept this file in the private storage, or before,
    // when it was SharedPreferences.
    private fun fromOlderVersion(context: Context) = Properties().apply {
        val older = File(context.filesDir, FILE)
        if (older.exists()) {
            older.inputStream().use { load(it) }
            return@apply
        }
        val old = context.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE).all
        for ((key, value) in old) setProperty(key, value.toString())
    }

    private fun set(context: Context, key: String, value: Any) {
        val values = read(context)
        values.setProperty(key, value.toString())
        write(context, values)
    }

    private fun get(context: Context, key: String): String? = read(context).getProperty(key)

    fun defaultVoice(context: Context, lang: String): String? = get(context, "voice_$lang")?.let { RENAMED[it] ?: it }

    /** Voices replaced by a new recording of the same person, so a choice of the old one carries over. */
    private val RENAMED = mapOf("Mário André" to "Mário")
    fun setDefaultVoice(context: Context, lang: String, voice: String) = set(context, "voice_$lang", voice)

    /** Sampling temperature; negative means the model's own default. */
    fun temperature(context: Context): Float = get(context, "temperature")?.toFloatOrNull() ?: -1f
    fun setTemperature(context: Context, value: Float) = set(context, "temperature", value)

    /** How long the quiet gaps inside speech last. */
    fun pauseLength(context: Context): PauseLength =
        PauseLength.entries.firstOrNull { it.name == get(context, "pause_length") } ?: PauseLength.DEFAULT
    fun setPauseLength(context: Context, value: PauseLength) = set(context, "pause_length", value.name)

    /** Which symbols are read by name. NVDA's default, "some", unless chosen. */
    fun punctuation(context: Context): PunctuationLevel =
        PunctuationLevel.entries.firstOrNull { it.name == get(context, "punctuation") } ?: PunctuationLevel.SOME
    fun setPunctuation(context: Context, value: PunctuationLevel) = set(context, "punctuation", value.name)

    /** How digits are split before reading. The model's own way unless chosen. */
    fun numberGrouping(context: Context): NumberGrouping =
        NumberGrouping.entries.firstOrNull { it.name == get(context, "number_grouping") } ?: NumberGrouping.NONE
    fun setNumberGrouping(context: Context, value: NumberGrouping) = set(context, "number_grouping", value.name)

    /** Numbers written out in words before the model sees them, for when it reads them wrong. */
    fun numbersAsWords(context: Context): Boolean = get(context, "numbers_as_words") == "true"
    fun setNumbersAsWords(context: Context, value: Boolean) = set(context, "numbers_as_words", value)

    /** How times with minutes are read. "12 e 2" unless chosen. */
    fun timeStyle(context: Context): TimeStyle =
        TimeStyle.entries.firstOrNull { it.name == get(context, "time_style") } ?: TimeStyle.SHORT
    fun setTimeStyle(context: Context, value: TimeStyle) = set(context, "time_style", value.name)

    /** Speed, pitch and volume, in percent, used instead of what apps and the system ask for. */
    fun forceSpeed(context: Context): Boolean = get(context, "force_speed") == "true"
    fun setForceSpeed(context: Context, value: Boolean) = set(context, "force_speed", value)
    fun forcedSpeed(context: Context): Int = get(context, "forced_speed")?.toIntOrNull() ?: 100
    fun setForcedSpeed(context: Context, value: Int) = set(context, "forced_speed", value)
    fun forcePitch(context: Context): Boolean = get(context, "force_pitch") == "true"
    fun setForcePitch(context: Context, value: Boolean) = set(context, "force_pitch", value)
    fun forcedPitch(context: Context): Int = get(context, "forced_pitch")?.toIntOrNull() ?: 100
    fun setForcedPitch(context: Context, value: Int) = set(context, "forced_pitch", value)
    fun forceVolume(context: Context): Boolean = get(context, "force_volume") == "true"
    fun setForceVolume(context: Context, value: Boolean) = set(context, "force_volume", value)
    fun forcedVolume(context: Context): Int = get(context, "forced_volume")?.toIntOrNull() ?: 100
    fun setForcedVolume(context: Context, value: Int) = set(context, "forced_volume", value)

    /** Whether the speech dictionary applies. On unless turned off. */
    fun dictionaryEnabled(context: Context): Boolean = get(context, "dictionary_enabled") != "false"
    fun setDictionaryEnabled(context: Context, value: Boolean) = set(context, "dictionary_enabled", value)

    /** CPU threads the runtime uses. Read once, when the engine's process loads the model. */
    fun threads(context: Context): Int = get(context, "threads")?.toIntOrNull() ?: defaultThreads()
    fun setThreads(context: Context, value: Int) = set(context, "threads", value)

    // The runtime's worker pool gains little past three threads, and phones' extra cores are the slow ones.
    fun defaultThreads(): Int = minOf(3, Runtime.getRuntime().availableProcessors())
}
