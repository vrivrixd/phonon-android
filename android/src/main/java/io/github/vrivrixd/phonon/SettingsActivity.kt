package io.github.vrivrixd.phonon

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Button
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

/** The engine's settings, under More options on the main screen. Every change applies at once. */
class SettingsActivity : AppCompatActivity() {
    private lateinit var column: Column
    private lateinit var batteryButton: Button
    private var tts: TextToSpeech? = null
    private val reconnect = Runnable { connect() }

    private val importer = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importDictionary(uri)
    }
    private val exporter = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) exportDictionary(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        column = Column(this)
        screen(ScrollView(this).apply { addView(column.view) }, up = true)

        column.heading(R.string.speech)
        // Each a check box, then the value it holds the voice at, whatever apps and the system ask.
        forced(R.string.force_speed, R.string.forced_speed, (5..40).map { it * 10 },
            Prefs.forceSpeed(this), Prefs.forcedSpeed(this), { Prefs.setForceSpeed(this, it) }, { Prefs.setForcedSpeed(this, it) })
        forced(R.string.force_pitch, R.string.forced_pitch, (5..20).map { it * 10 },
            Prefs.forcePitch(this), Prefs.forcedPitch(this), { Prefs.setForcePitch(this, it) }, { Prefs.setForcedPitch(this, it) })
        forced(R.string.force_volume, R.string.forced_volume, (1..20).map { it * 10 },
            Prefs.forceVolume(this), Prefs.forcedVolume(this), { Prefs.setForceVolume(this, it) }, { Prefs.setForcedVolume(this, it) })

        // 0 to 3 in steps of 0.2, the least expressive first. -1 stands for the model's own default
        // (0.8), which is also the default here.
        val temps = (0..15).map { if (it == 4) -1f else it / 5f }
        val tempLabels = (0..15).map {
            val value = String.format(Locale.getDefault(), "%.1f", it / 5f)
            when (it) {
                4 -> getString(R.string.temp_default, value)
                5 -> getString(R.string.temp_recommended, value)
                else -> value
            }
        }
        val savedTemp = Prefs.temperature(this)
        column.choice(
            getString(R.string.expressiveness), tempLabels,
            temps.indexOfFirst { it == savedTemp }.takeIf { it >= 0 } ?: temps.indexOf(-1f),
        ) { Prefs.setTemperature(this, temps[it]) }

        val pauses = listOf(PauseLength.SHORTER, PauseLength.DEFAULT, PauseLength.LONGER)
        column.choice(
            getString(R.string.pause_length),
            listOf(R.string.pause_shorter, R.string.pause_default, R.string.pause_longer).map { getString(it) },
            pauses.indexOf(Prefs.pauseLength(this)),
        ) { Prefs.setPauseLength(this, pauses[it]) }

        val levels = PunctuationLevel.entries
        column.choice(
            getString(R.string.punctuation),
            listOf(R.string.punct_none, R.string.punct_some, R.string.punct_most, R.string.punct_all).map { getString(it) },
            levels.indexOf(Prefs.punctuation(this)),
        ) { Prefs.setPunctuation(this, levels[it]) }

        val groupings = NumberGrouping.entries
        column.choice(
            getString(R.string.numbers),
            listOf(R.string.numbers_none, R.string.numbers_digits, R.string.numbers_pairs, R.string.numbers_triples, R.string.numbers_quads)
                .map { getString(it) },
            groupings.indexOf(Prefs.numberGrouping(this)),
        ) { Prefs.setNumberGrouping(this, groupings[it]) }
        column.check(R.string.numbers_as_words, Prefs.numbersAsWords(this)) { Prefs.setNumbersAsWords(this, it) }

        // Each way shown with the phone's time now, read as the app's language would.
        val styles = TimeStyle.entries
        val now = java.util.Calendar.getInstance()
        val lang = Voices.code(resources.configuration.locales[0].language) ?: Voices.FALLBACK_LANGUAGE
        val hour = now.get(java.util.Calendar.HOUR_OF_DAY)
        // On the hour both ways read alike: the example takes a minute that shows the difference.
        val minute = now.get(java.util.Calendar.MINUTE).takeIf { it != 0 } ?: 2
        val clock = "%d:%02d".format(hour, minute)
        column.choice(
            getString(R.string.time_style),
            // In English, Japanese and Korean both ways read alike: their names stand in for an example.
            if (DateTime.hasStyles(lang)) styles.map { getString(R.string.time_example, clock, DateTime.time(hour, minute, lang, it)) }
            else listOf(getString(R.string.time_short), getString(R.string.time_long)),
            styles.indexOf(Prefs.timeStyle(this)),
        ) { Prefs.setTimeStyle(this, styles[it]) }

        column.heading(R.string.user_dictionary)
        column.check(R.string.dictionary_enabled, Prefs.dictionaryEnabled(this)) { Prefs.setDictionaryEnabled(this, it) }
        column.button(getString(R.string.dictionary_list)) { startActivity(Intent(this, DictionaryActivity::class.java)) }
        column.button(getString(R.string.dictionary_import)) {
            try {
                importer.launch(arrayOf("*/*"))
            } catch (e: ActivityNotFoundException) {
                toast(R.string.no_file_picker)
            }
        }
        column.button(getString(R.string.dictionary_export)) {
            try {
                exporter.launch(DICT_NAME)
            } catch (e: ActivityNotFoundException) {
                toast(R.string.no_file_picker)
            }
        }

        column.heading(R.string.performance)
        val cores = Runtime.getRuntime().availableProcessors()
        val threads = (1..minOf(8, cores)).toList()
        column.choice(
            getString(R.string.threads, cores), threads.map { it.toString() },
            threads.indexOf(Prefs.threads(this)).coerceAtLeast(0),
        ) { i ->
            if (threads[i] != Prefs.threads(this)) {
                Prefs.setThreads(this, threads[i])
                restartEngine()
            }
        }

        column.text(getString(R.string.battery_help))
        batteryButton = column.button("") { openBatterySettings() }

        column.heading(R.string.system)
        column.button(getString(R.string.open_tts_settings)) { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }

        connect()
        // A .dic file opened from a file manager or shared from another app.
        if (savedInstanceState == null) intent?.data?.let { importDictionary(it) }
    }

    // Binding to the engine also starts it, and with it the model's loading.
    private fun connect() {
        tts = TextToSpeech(this, {}, packageName)
    }

    override fun onResume() {
        super.onResume()
        batteryButton.setText(if (batteryExempt()) R.string.battery_exempt else R.string.battery_disable)
    }

    override fun onDestroy() {
        column.view.removeCallbacks(reconnect)
        tts?.shutdown()
        super.onDestroy()
    }

    /** A check box, then its value, which can only be changed while the box is checked. */
    private fun forced(
        check: Int, label: Int, values: List<Int>, on: Boolean, value: Int,
        setOn: (Boolean) -> Unit, setValue: (Int) -> Unit,
    ) {
        val box = column.check(check, on) {}
        val labels = values.map { if (it == 100) getString(R.string.percent_normal, it) else getString(R.string.percent, it) }
        val spinner = column.choice(getString(label), labels, values.indexOf(value).takeIf { it >= 0 } ?: values.indexOf(100)) {
            setValue(values[it])
        }
        spinner.isEnabled = on
        box.setOnCheckedChangeListener { _, checked ->
            setOn(checked)
            spinner.isEnabled = checked
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { importDictionary(it) }
    }

    private fun importDictionary(uri: Uri) {
        val found = try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            SpeechDictionary.fromDic(bytes.toString(Charsets.UTF_8))
        } catch (e: Exception) {
            Log.w(TAG, "could not read the dictionary file", e)
            emptyList()
        }
        if (found.isEmpty()) {
            toast(R.string.dictionary_import_none)
            return
        }
        val current = SpeechDictionary.entries(this)
        if (current.isEmpty()) {
            saveImported(found, found.size)
            return
        }
        // There is a list already: keep it and add to its end, or put the file's in its place.
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dictionary_import)
            .setMessage(getString(R.string.dictionary_import_ask, found.size, current.size))
            .setPositiveButton(R.string.dictionary_import_add) { _, _ -> saveImported(current + found, found.size) }
            .setNeutralButton(R.string.dictionary_import_replace) { _, _ -> saveImported(found, found.size) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun saveImported(entries: List<DictionaryEntry>, imported: Int) {
        try {
            SpeechDictionary.save(this, entries)
            Toast.makeText(this, getString(R.string.dictionary_imported, imported), Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Log.w(TAG, "could not save the imported dictionary", e)
            toast(R.string.dictionary_file_failed)
        }
    }

    private fun exportDictionary(uri: Uri) {
        try {
            val text = SpeechDictionary.toDic(SpeechDictionary.entries(this))
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("no output")
            toast(R.string.dictionary_exported)
        } catch (e: Exception) {
            Log.w(TAG, "could not write the dictionary file", e)
            toast(R.string.dictionary_file_failed)
        }
    }

    private fun batteryExempt() =
        (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)

    // The direct request is a yes or no from the system. Once exempt, only the system's list can undo it.
    private fun openBatterySettings() {
        val intent = if (batteryExempt()) Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        else Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun restartEngine() {
        tts?.shutdown()
        tts = null
        val app = applicationContext
        Thread { EngineProvider.call(app, EngineProvider.RESTART) }.start()
        column.view.removeCallbacks(reconnect)
        column.view.postDelayed(reconnect, 1000)
    }

    private companion object {
        const val TAG = "PhononSettings"
        const val DICT_NAME = "phonon.dic"
    }
}
