package io.github.vrivrixd.phonon

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream

/**
 * The extra languages: downloaded from this repository's "language-packs" release, checked against
 * the SHA-256 this version pins, then unpacked into the storage that opens before the first unlock,
 * so they speak on the lock screen too. A download that stops resumes where it left off.
 *
 * Downloads run in the app's process; the engine, in its own, only reads the unpacked folders.
 */
object LanguagePacks {
    private const val TAG = "PhononPacks"
    private const val RELEASE = "https://github.com/vrivrixd/phonon-android/releases/download/language-packs/"
    private const val MARKER = ".sha256"
    private const val TIMEOUT_MS = 30_000

    /** The files a pack may hold. Anything else is refused. */
    private val MODEL_FILES = setOf("config.json", "tokenizer.json", "model.safetensors", "default-voice.safetensors")
    private val TEXT_FILES = setOf("NOTICE.txt", "LICENSE-model.txt", "LICENSE-voices.txt")

    /** What is happening to a language, for the screen that lists them. */
    sealed class Job {
        class Downloading(val bytes: Long, val total: Long) : Job()
        object Unpacking : Job()
        class Failed(val reason: Reason) : Job()
    }

    enum class Reason { NETWORK, SPACE, DAMAGED }

    private val jobs = ConcurrentHashMap<String, Job>()
    private val workers = ConcurrentHashMap<String, Thread>()
    private val main = Handler(Looper.getMainLooper())
    private val listeners = HashSet<() -> Unit>()

    fun root(context: Context) = File(Storage.device(context).filesDir, "packs")

    private fun folder(context: Context, code: String) = File(root(context), code)

    /** The unpacked folder of [code], or null when it is not installed (or not whole). */
    fun installed(context: Context, code: String): File? {
        val lang = Languages.byCode(code) ?: return null
        val pack = lang.pack ?: return null
        val dir = folder(context, code)
        val marker = File(dir, MARKER)
        if (!marker.isFile || marker.readText().trim() != pack.sha256) return null
        return dir
    }

    fun installedCodes(context: Context): List<String> =
        Languages.EXTRA.filter { installed(context, it.code) != null }.map { it.code }

    fun job(code: String): Job? = jobs[code]

    fun addListener(listener: () -> Unit) = synchronized(listeners) { listeners += listener }
    fun removeListener(listener: () -> Unit) = synchronized(listeners) { listeners -= listener }

    private fun changed() = main.post { synchronized(listeners) { listeners.toList() }.forEach { it() } }

    /** Start downloading [lang], unless it is under way. */
    fun download(context: Context, lang: Language) {
        val pack = lang.pack ?: return
        if (workers[lang.code]?.isAlive == true) return
        val app = context.applicationContext
        jobs[lang.code] = Job.Downloading(partFile(app, lang.code).length(), pack.size)
        changed()
        val worker = Thread({ work(app, lang, pack) }, "Phonon pack ${lang.code}")
        workers[lang.code] = worker
        worker.start()
    }

    /** Stop a download. What came is kept, so a new download resumes, unless [discard]. */
    fun cancel(context: Context, code: String, discard: Boolean = true) {
        workers.remove(code)?.interrupt()
        jobs.remove(code)
        if (discard) partFile(context, code).delete()
        changed()
    }

    /** Remove an installed language, after the engine lets go of its model. */
    fun remove(context: Context, code: String) {
        val app = context.applicationContext
        Thread({
            EngineProvider.call(app, EngineProvider.RELEASE_LANGUAGE, code)
            folder(app, code).deleteRecursively()
            partFile(app, code).delete()
            changed()
        }, "Phonon remove $code").start()
    }

    private fun partFile(context: Context, code: String) = File(root(context), "$code.zip.part")

    private fun work(context: Context, lang: Language, pack: PackInfo) {
        val code = lang.code
        val part = partFile(context, code)
        try {
            root(context).mkdirs()
            // The zip, then the files it unpacks to, which are a little bigger.
            val needed = (pack.size - part.length()) + pack.size * 6 / 5
            if (StatFs(root(context).path).availableBytes < needed) throw SpaceException()
            fetch(pack.fileName(code), part, pack.size) { bytes ->
                jobs[code] = Job.Downloading(bytes, pack.size)
                changed()
            }
            if (Thread.currentThread().isInterrupted) return
            jobs[code] = Job.Unpacking
            changed()
            if (sha256(part) != pack.sha256) {
                part.delete()
                throw DamagedException()
            }
            unpack(context, code, part, pack)
            part.delete()
            jobs.remove(code)
            // The engine lists voices from the folders: nothing more to tell it.
            EngineProvider.call(context, EngineProvider.RELEASE_LANGUAGE, code)
        } catch (e: InterruptedException) {
            return
        } catch (e: SpaceException) {
            jobs[code] = Job.Failed(Reason.SPACE)
        } catch (e: DamagedException) {
            jobs[code] = Job.Failed(Reason.DAMAGED)
        } catch (e: Exception) {
            if (Thread.currentThread().isInterrupted) return
            Log.w(TAG, "downloading $code failed", e)
            jobs[code] = Job.Failed(Reason.NETWORK)
        } finally {
            if (workers[code] == Thread.currentThread()) workers.remove(code)
            changed()
        }
    }

    private class SpaceException : IOException()
    private class DamagedException : IOException()

    /** Download [name] into [part], resuming from its length. */
    private fun fetch(name: String, part: File, size: Long, progress: (Long) -> Unit) {
        if (part.length() >= size) return
        val connection = URL(RELEASE + name).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.instanceFollowRedirects = true
        val from = part.length()
        if (from > 0) connection.setRequestProperty("Range", "bytes=$from-")
        try {
            val code = connection.responseCode
            val append = code == HttpURLConnection.HTTP_PARTIAL
            if (code != HttpURLConnection.HTTP_OK && !append) throw IOException("HTTP $code")
            var done = if (append) from else 0L
            var shown = 0L
            connection.inputStream.use { input ->
                FileOutputStream(part, append).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (Thread.currentThread().isInterrupted) throw InterruptedException()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        // A few times a second at most: each one redraws the screen.
                        if (done - shown >= 512 * 1024 || done == size) {
                            shown = done
                            progress(done)
                        }
                    }
                }
            }
            if (done != size) throw IOException("got $done of $size bytes")
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Unpack into a staging folder, then move it into place, so a half-unpacked pack never counts. */
    private fun unpack(context: Context, code: String, zip: File, pack: PackInfo) {
        val staging = File(root(context), "$code.staging")
        staging.deleteRecursively()
        staging.mkdirs()
        val voices = pack.voices.map { "voices/$it.safetensors" }.toSet()
        ZipInputStream(zip.inputStream().buffered()).use { input ->
            while (true) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                val entry = input.nextEntry ?: break
                val name = entry.name
                if (entry.isDirectory) continue
                if (name !in MODEL_FILES && name !in TEXT_FILES && name !in voices) throw DamagedException()
                val target = File(staging, name)
                target.parentFile?.mkdirs()
                target.outputStream().use { input.copyTo(it, 1 shl 20) }
            }
        }
        if ((MODEL_FILES + voices).any { !File(staging, it).isFile }) throw DamagedException()
        File(staging, MARKER).writeText(pack.sha256)
        val target = folder(context, code)
        target.deleteRecursively()
        if (!staging.renameTo(target)) throw IOException("could not move the language into place")
    }
}
