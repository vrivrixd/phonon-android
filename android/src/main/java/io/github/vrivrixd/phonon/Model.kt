package io.github.vrivrixd.phonon

import android.content.Context
import android.system.Os
import android.util.Log
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * The bundled model: copied out of the APK's assets on first run (the runtime loads a folder),
 * then loaded once, off the main thread. All of this lives in the engine's process (":engine").
 */
object Model {
    private const val TAG = "PhononModel"
    private const val ASSET_DIR = "model"
    private const val STAMP = "PACK_VERSION"

    sealed class State {
        object Idle : State()
        class Extracting(val file: String) : State()
        object Loading : State()
        class Ready(val tts: PhononTTS, val seconds: Double) : State()
        class Failed(val message: String) : State()
    }

    @Volatile var state: State = State.Idle
        private set

    private val loader = Executors.newSingleThreadExecutor { Thread(it, "Phonon loader") }
    private var pending: Future<*>? = null

    private fun dir(context: Context) = File(Storage.device(context).filesDir, "model")

    /** Start extracting and loading, unless that is done or under way. */
    @Synchronized
    fun load(context: Context): Future<*>? {
        if (state is State.Ready || pending?.isDone == false) return pending
        val app = context.applicationContext
        state = State.Loading
        pending = loader.submit {
            val start = System.nanoTime()
            state = try {
                discardOld(app)
                extract(app)
                state = State.Loading
                // Read once by the runtime's thread pool, before the first load.
                Os.setenv("RAYON_NUM_THREADS", Prefs.threads(app).toString(), true)
                val tts = PhononTTS(dir(app).path, "pt")
                ContributedVoices.load(app, tts)
                // One short utterance, thrown away: the weights are read from storage on first use,
                // and the first real speech would otherwise be slow enough to stutter.
                try {
                    tts.speak("A") { true }
                } catch (e: Exception) {
                    Log.w(TAG, "warm-up failed", e)
                }
                State.Ready(tts, (System.nanoTime() - start) / 1e9)
            } catch (t: Throwable) {
                Log.e(TAG, "loading the model failed", t)
                State.Failed(t.message ?: t.toString())
            }
        }
        return pending
    }

    /**
     * Free the loaded model (its memory; the runtime's worker threads are already asleep when
     * nothing is spoken). Runs on the loader thread after any load in progress, and waits for an
     * utterance using the model to finish. The next [load] or [await] loads it again.
     */
    @Synchronized
    fun unload() {
        val ready = state as? State.Ready
        state = State.Idle
        pending = null
        if (ready != null) loader.execute { synchronized(ready.tts) { ready.tts.close() } }
        synchronized(extras) {
            for (code in extras.keys.toList()) release(code)
        }
    }

    /**
     * The model that speaks [lang]: the bundled one for its five languages, else the language's
     * own, loaded from its downloaded pack the first time and kept while it is the latest one used.
     * Null if that language is not installed or does not load.
     */
    fun await(context: Context, lang: String): PhononTTS? {
        val language = Languages.byCode(lang)
        if (language == null || language.bundled) return await(context)
        synchronized(extras) {
            extras[lang]?.let { return it }
            val dir = LanguagePacks.installed(context, lang) ?: return null
            // Each model takes about as much memory as the bundled one: keep one extra at a time.
            while (extras.size >= MAX_EXTRA) release(extras.keys.first())
            // The bundled model's load sets the runtime's thread count, read once by its pool.
            await(context)
            return try {
                val tts = PhononTTS(dir.path, lang)
                try {
                    tts.speak("A") { true }
                } catch (e: Exception) {
                    Log.w(TAG, "warm-up failed for $lang", e)
                }
                extras[lang] = tts
                tts
            } catch (t: Throwable) {
                Log.e(TAG, "loading the $lang model failed", t)
                null
            }
        }
    }

    /** Let go of [code]'s model, once the utterance using it ends. For a language being removed. */
    fun release(code: String) {
        val tts = synchronized(extras) { extras.remove(code) } ?: return
        synchronized(tts) { tts.close() }
    }

    // In order of last use, the oldest first.
    private val extras = LinkedHashMap<String, PhononTTS>(4, 0.75f, true)
    private const val MAX_EXTRA = 1

    /** The bundled model, waiting up to [timeoutS] for a load in progress. */
    fun await(context: Context, timeoutS: Long = 90): PhononTTS? {
        try {
            load(context)?.get(timeoutS, TimeUnit.SECONDS)
        } catch (e: Exception) {
            Log.w(TAG, "waiting for the model failed", e)
        }
        return (state as? State.Ready)?.tts
    }

    /** Remove the model that versions before 1.3 kept in the private storage. */
    private fun discardOld(context: Context) {
        if (!Storage.unlocked(context)) return
        for (name in listOf("model", "model.staging")) File(context.filesDir, name).deleteRecursively()
        // Links left by a test build, removed one by one: deleting recursively would follow them.
        File(context.filesDir, "model-run").let { run -> run.listFiles()?.forEach { it.delete() }; run.delete() }
    }

    /** Copy the bundled model out of the APK, unless this version is already there. */
    private fun extract(context: Context) {
        val assets = context.assets
        val wanted = assets.open("$ASSET_DIR/$STAMP").use { it.readBytes().toString(Charsets.UTF_8) }.trim()
        val target = dir(context)
        val stamp = File(target, STAMP)
        if (stamp.isFile && stamp.readText().trim() == wanted) return

        val staging = File(Storage.device(context).filesDir, "model.staging")
        staging.deleteRecursively()
        fun copyTree(assetPath: String, into: File) {
            val children = assets.list(assetPath).orEmpty()
            if (children.isEmpty()) {
                state = State.Extracting(into.name)
                into.parentFile?.mkdirs()
                assets.open(assetPath).use { input -> into.outputStream().use { input.copyTo(it, 1 shl 20) } }
                return
            }
            for (child in children) copyTree("$assetPath/$child", File(into, child))
        }
        copyTree(ASSET_DIR, staging)
        target.deleteRecursively()
        check(staging.renameTo(target)) { "could not move the model into place" }
    }

}
