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

    fun defaultVoice(context: Context, lang: String): String? = get(context, "voice_$lang")
    fun setDefaultVoice(context: Context, lang: String, voice: String) = set(context, "voice_$lang", voice)

    /** Extra speed on top of the system rate, as Sonic speed. */
    fun speedBoost(context: Context): Float = get(context, "speed_boost")?.toFloatOrNull() ?: 1.0f
    fun setSpeedBoost(context: Context, value: Float) = set(context, "speed_boost", value)

    /** Sampling temperature; negative means the model's own default. */
    fun temperature(context: Context): Float = get(context, "temperature")?.toFloatOrNull() ?: -1f
    fun setTemperature(context: Context, value: Float) = set(context, "temperature", value)

    /** How long the quiet gaps inside speech last. */
    fun pauseLength(context: Context): PauseLength =
        PauseLength.entries.firstOrNull { it.name == get(context, "pause_length") } ?: PauseLength.DEFAULT
    fun setPauseLength(context: Context, value: PauseLength) = set(context, "pause_length", value.name)

    /** Louder speech, with the loudest peaks softened. */
    fun volumeBoost(context: Context): Boolean = get(context, "volume_boost") == "true"
    fun setVolumeBoost(context: Context, value: Boolean) = set(context, "volume_boost", value)

    /** CPU threads the runtime uses. Read once, when the engine's process loads the model. */
    fun threads(context: Context): Int = get(context, "threads")?.toIntOrNull() ?: defaultThreads()
    fun setThreads(context: Context, value: Int) = set(context, "threads", value)

    // The runtime's worker pool gains little past three threads, and phones' extra cores are the slow ones.
    fun defaultThreads(): Int = minOf(3, Runtime.getRuntime().availableProcessors())
}
