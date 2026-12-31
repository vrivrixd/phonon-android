package io.github.vrivrixd.phonon

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatSpinner
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

/**
 * The main screen: each language's default voice and a button to try it, the five that come with
 * the app first, then the downloaded ones. Everything else is under More options: managing voices,
 * extra languages, settings and about.
 */
class MainActivity : AppCompatActivity() {
    private lateinit var column: Column
    private lateinit var updates: UpdateManager
    private val voiceRows = ArrayList<VoiceRow>()
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        column = Column(this)
        screen(ScrollView(this).apply { addView(column.view) }, up = false)

        for (lang in Voices.languagesFor(Locale.getDefault().language)) voiceRows += VoiceRow(lang)
        // The downloaded languages go below, in rows of their own, rebuilt when that list changes.
        extraStart = column.view.childCount
        showExtras()

        // Binding to the engine also starts it, and with it the model's loading.
        tts = TextToSpeech(this, { ttsReady = it == TextToSpeech.SUCCESS }, packageName)
        updates = UpdateManager(this)
        updates.checkOnStart()
    }

    override fun onResume() {
        super.onResume()
        updates.onResume()
        if (Voices.extraLanguages(this) != shownExtras) showExtras()
        // Voices may have been added, renamed or removed on the extra voices screen.
        voiceRows.forEach { it.reload() }
    }

    private var extraStart = 0
    private var shownExtras: List<String> = emptyList()

    private fun showExtras() {
        val view = column.view
        while (view.childCount > extraStart) view.removeViewAt(extraStart)
        voiceRows.removeAll { it.extra }
        shownExtras = Voices.extraLanguages(this)
        for (lang in shownExtras) voiceRows += VoiceRow(lang, extra = true)
    }

    override fun onDestroy() {
        updates.release()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.menu_voices -> {
            startActivity(Intent(this, VoiceManagerActivity::class.java))
            true
        }
        R.id.menu_languages -> {
            startActivity(Intent(this, LanguagesActivity::class.java))
            true
        }
        R.id.menu_settings -> {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        }
        R.id.menu_about -> {
            showAbout()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    /** Version, credits and licenses, and the way to the source, which opens in the browser. */
    private fun showAbout() {
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        var lines = getString(R.string.about_text, version).split('\n')
        if (Voices.hasContributed(this)) lines = lines + getString(R.string.about_contributed)
        // One text view a sentence, so TalkBack reads each as its own item.
        val pad = (24 * resources.displayMetrics.density).toInt()
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 3, pad, 0)
            for (line in lines.filter { it.isNotBlank() }) {
                addView(TextView(this@MainActivity).apply {
                    text = line
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                    setPadding(0, pad / 6, 0, pad / 6)
                    focusable = View.FOCUSABLE
                })
            }
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.about)
            .setView(ScrollView(this).apply { addView(list) })
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.about_source) { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)))
                } catch (e: ActivityNotFoundException) {
                    toast(R.string.no_browser)
                }
            }
            .show()
    }

    /** One language's default voice, with a button to try it. Reloads when voices are added or removed. */
    private inner class VoiceRow(private val lang: String, val extra: Boolean = false) {
        private var voices = Voices.forLanguage(this@MainActivity, lang)
        private val langName: String
        private val spinner: AppCompatSpinner

        init {
            langName = Languages.byCode(lang)?.name(resources.configuration.locales[0]) ?: lang
            spinner = column.choice(langName, labels(), selected()) { position ->
                voices.getOrNull(position)?.let { Prefs.setDefaultVoice(this@MainActivity, lang, it.id) }
            }
            column.button(getString(R.string.test)) {
                Voices.defaultFor(this@MainActivity, lang, "")?.let { speakVoice(it) }
            }.contentDescription = getString(R.string.test_voice, langName)
        }

        fun reload() {
            voices = Voices.forLanguage(this@MainActivity, lang)
            spinner.adapter = column.adapter(labels())
            spinner.setSelection(selected(), false)
            column.describe(spinner, langName)
        }

        private fun selected() = voices.indexOf(Voices.defaultFor(this@MainActivity, lang, "")).coerceAtLeast(0)

        private fun labels() = voices.map { v ->
            val region = if (v.character) getString(R.string.character_voice) else v.locale.getDisplayCountry(Locale.getDefault())
            if (v.imported) "${v.name} ($region, ${getString(R.string.added_voice)})" else "${v.name} ($region)"
        }
    }

    /** Speak the sample sentence of [voice]'s language in that voice. */
    private fun speakVoice(voice: CatalogVoice) {
        val engine = tts
        if (engine == null || !ttsReady) {
            toast(R.string.engine_starting)
            return
        }
        val sample = DataActivity.SAMPLES[voice.lang] ?: return
        engine.voices?.firstOrNull { it.name == voice.androidName }?.let { engine.voice = it }
        engine.speak(sample, TextToSpeech.QUEUE_FLUSH, null, "sample")
    }

    private companion object {
        const val SOURCE_URL = "https://github.com/vrivrixd/phonon-android"
    }
}
