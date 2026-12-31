package io.github.vrivrixd.phonon

import java.io.ByteArrayOutputStream

/**
 * The audio of short utterances said lately, as a screen reader repeats them ("botão", "lista",
 * a letter while typing): said again with the same voice and settings, they play at once, with no
 * wait for the model. Kept in memory only, at most [BUDGET] bytes, the least recently used going first.
 */
object AudioCache {
    /** Longer texts are seldom said twice alike. */
    const val MAX_TEXT = 60
    private const val MAX_ENTRY = 512 * 1024
    private const val BUDGET = 6 * 1024 * 1024

    private val entries = LinkedHashMap<String, ByteArray>(64, 0.75f, true)
    private var size = 0

    fun key(text: String, vararg settings: Any): String? =
        if (text.length > MAX_TEXT) null else settings.joinToString("\u0001", postfix = "\u0002$text")

    @Synchronized
    fun get(key: String): ByteArray? = entries[key]

    @Synchronized
    fun put(key: String, audio: ByteArray) {
        if (audio.isEmpty() || audio.size > MAX_ENTRY) return
        entries.put(key, audio)?.let { size -= it.size }
        size += audio.size
        val oldest = entries.entries.iterator()
        while (size > BUDGET && oldest.hasNext()) {
            size -= oldest.next().value.size
            oldest.remove()
        }
    }

    /** Forget everything, as when a voice changes on disk. */
    @Synchronized
    fun clear() {
        entries.clear()
        size = 0
    }

    /** Gathers an utterance's audio while it plays, up to what [put] would keep. */
    class Recorder {
        private val out = ByteArrayOutputStream()
        private var full = false

        fun add(bytes: ByteArray) {
            if (full) return
            if (out.size() + bytes.size > MAX_ENTRY) {
                full = true
                out.reset()
            } else {
                out.write(bytes)
            }
        }

        fun audio(): ByteArray? = if (full) null else out.toByteArray()
    }
}
