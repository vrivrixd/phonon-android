package io.github.vrivrixd.phonon

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * "Extra voices": a screen of its own, with Navigate up in the action bar as on other Android
 * screens, then the voices the person added (a tap plays one, a long press offers rename and
 * delete), then a button to add one from a file.
 */
class VoiceManagerActivity : AppCompatActivity() {
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var empty: TextView
    private var voices: List<CatalogVoice> = emptyList()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastReason: ImportedVoices.Reason? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ImportedVoices.discardDrafts(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        empty = TextView(this).apply {
            setText(R.string.no_extra_voices)
            setPadding(0, pad / 2, 0, pad / 2)
        }
        val list = ListView(this)
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> voices.getOrNull(position)?.let { speak(it) } }
        list.setOnItemLongClickListener { _, _, position, _ ->
            voices.getOrNull(position)?.let { options(it) }
            true
        }
        val add = MaterialButton(this).apply {
            setText(R.string.add_voice)
            setOnClickListener { pickFile() }
        }
        screen(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
            addView(empty, MATCH_PARENT, WRAP_CONTENT)
            addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(add, MATCH_PARENT, WRAP_CONTENT)
        }, up = true)
        tts = TextToSpeech(this, { ttsReady = it == TextToSpeech.SUCCESS }, packageName)
        refresh()
        // A voice file opened from a file manager or shared from another app.
        if (savedInstanceState == null) intent?.data?.let { added(it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { added(it) }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_FILE || resultCode != RESULT_OK) return
        data?.data?.let { added(it) }
    }

    private fun added(uri: Uri) {
        var draft: ImportedVoices.Draft? = null
        val ok = attempt {
            val input = contentResolver.openInputStream(uri) ?: throw ImportedVoices.ImportException(ImportedVoices.Reason.NOT_A_VOICE)
            draft = input.use { ImportedVoices.stage(this, it) }
        }
        val staged = draft ?: return
        if (!ok) return
        addDraft(staged.id, fileName(uri))
    }

    private fun refresh() {
        voices = ImportedVoices.list(this).sortedBy { it.name.lowercase(Locale.getDefault()) }
        val display = Locale.getDefault()
        adapter.clear()
        adapter.addAll(voices.map { "${it.name}, ${it.locale.getDisplayName(display)}" })
        empty.visibility = if (voices.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun speak(voice: CatalogVoice) = preview(voice.id, voice.locale)

    private fun say(text: String, params: Bundle) {
        val engine = tts
        if (engine == null || !ttsReady) {
            Toast.makeText(this, R.string.engine_starting, Toast.LENGTH_SHORT).show()
            return
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "sample")
    }

    private fun pickFile() {
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try {
            startActivityForResult(pick, REQUEST_FILE)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.invalid_voice, Toast.LENGTH_LONG).show()
        }
    }

    private fun options(voice: CatalogVoice) {
        MaterialAlertDialogBuilder(this)
            .setTitle(voice.name)
            .setItems(arrayOf(getString(R.string.rename), getString(R.string.change_language), getString(R.string.delete))) { _, which ->
                when (which) {
                    0 -> rename(voice)
                    1 -> askLocale(voice.id, voice.locale) { locale ->
                        ImportedVoices.setLocale(this, voice.id, locale)
                        refresh()
                    }
                    else -> delete(voice)
                }
            }
            .show()
    }

    private fun rename(voice: CatalogVoice) {
        askName(voice.name) { name ->
            if (attempt { ImportedVoices.rename(this, voice.id, name) }) refresh() else rename(voice)
        }
    }

    private fun delete(voice: CatalogVoice) {
        MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.delete_confirm, voice.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                ImportedVoices.remove(this, voice.id)
                refresh()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * One window for a new voice: its name, its language, and Listen, Cancel and Add, so it can be
     * heard in the language chosen before it is kept.
     */
    private fun addDraft(draft: String, suggested: String, suggestedLocale: Locale? = null) {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val display = Locale.getDefault()
        val locales = Voices.catalogLocales(this)
        val field = EditText(this).apply {
            setText(suggested)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            hint = getString(R.string.voice_name)
            contentDescription = getString(R.string.voice_name)
        }
        val languageLabel = TextView(this).apply {
            setText(R.string.voice_language)
            setPadding(0, pad, 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val spinner = androidx.appcompat.widget.AppCompatSpinner(this)
        val names = locales.map { it.getDisplayName(display) }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        val start = locales.indexOf(suggestedLocale).takeIf { it >= 0 }
            ?: locales.indexOf(Locale(display.language, display.country)).takeIf { it >= 0 }
            ?: locales.indexOfFirst { it.language == display.language }.coerceAtLeast(0)
        spinner.setSelection(start)
        fun describe() {
            spinner.contentDescription = "${getString(R.string.voice_language)}, ${names.getOrNull(spinner.selectedItemPosition).orEmpty()}"
        }
        describe()
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) = describe()
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(field, MATCH_PARENT, WRAP_CONTENT)
            addView(languageLabel, MATCH_PARENT, WRAP_CONTENT)
            addView(spinner, MATCH_PARENT, WRAP_CONTENT)
        }
        // Android puts the neutral button first, then the negative one: Listen, Cancel, Add.
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_voice)
            .setView(box)
            .setPositiveButton(R.string.add, null)
            .setNeutralButton(R.string.listen, null)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        // Set here rather than in the builder, whose buttons always close the dialog.
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            locales.getOrNull(spinner.selectedItemPosition)?.let { preview(draft, it) }
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val locale = locales.getOrNull(spinner.selectedItemPosition) ?: return@setOnClickListener
            if (attempt { ImportedVoices.add(this, draft, field.text.toString(), locale) }) {
                dialog.dismiss()
                refresh()
            } else if (lastReason != ImportedVoices.Reason.NAME_TAKEN && lastReason != ImportedVoices.Reason.NAME_INVALID) {
                dialog.dismiss()
            } else {
                // Only the name was wrong: it stays open to fix it.
                field.requestFocus()
            }
        }
        field.requestFocus()
    }

    /** Runs [action], explaining a refusal. True if it went through. */
    private fun attempt(action: () -> Unit): Boolean {
        lastReason = null
        return try {
            action()
            true
        } catch (e: ImportedVoices.ImportException) {
            lastReason = e.reason
            val message = when (e.reason) {
                ImportedVoices.Reason.NOT_A_VOICE -> R.string.invalid_voice
                ImportedVoices.Reason.NAME_INVALID -> R.string.name_invalid
                ImportedVoices.Reason.NAME_TAKEN -> R.string.name_taken
                ImportedVoices.Reason.TOO_MANY -> R.string.too_many_voices
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            false
        } catch (e: Exception) {
            lastReason = ImportedVoices.Reason.NOT_A_VOICE
            Toast.makeText(this, R.string.invalid_voice, Toast.LENGTH_LONG).show()
            false
        }
    }

    private fun askName(initial: String, then: (String) -> Unit) {
        val field = EditText(this).apply {
            setText(initial)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            contentDescription = getString(R.string.voice_name)
        }
        val pad = (16 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(this).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(field, MATCH_PARENT, WRAP_CONTENT)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.voice_name)
            .setView(box)
            .setPositiveButton(android.R.string.ok) { _, _ -> then(field.text.toString()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        field.requestFocus()
    }

    /** Choose the language the voice [id] speaks, listening to it in each one if wished. */
    private fun askLocale(id: String, current: Locale?, then: (Locale) -> Unit) {
        val display = Locale.getDefault()
        val locales = Voices.catalogLocales(this)
        var chosen = locales.indexOf(current).takeIf { it >= 0 }
            ?: locales.indexOf(Locale(display.language, display.country)).takeIf { it >= 0 }
            ?: locales.indexOfFirst { it.language == display.language }.coerceAtLeast(0)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.voice_language)
            .setSingleChoiceItems(locales.map { it.getDisplayName(display) }.toTypedArray(), chosen) { _, which -> chosen = which }
            .setPositiveButton(android.R.string.ok) { _, _ -> then(locales[chosen]) }
            .setNeutralButton(R.string.listen, null)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        // Set here rather than in the builder, whose buttons always close the dialog.
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { preview(id, locales[chosen]) }
    }

    private fun preview(id: String, locale: Locale) {
        val sample = DataActivity.SAMPLES[Voices.code(locale.language)] ?: return
        say(sample, Bundle().apply {
            putString(ImportedVoices.PREVIEW_VOICE, id)
            putString(ImportedVoices.PREVIEW_LOCALE, locale.toLanguageTag())
        })
    }

    private fun fileName(uri: Uri): String {
        val name = try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        } ?: ""
        return name.substringBeforeLast('.').take(ImportedVoices.MAX_NAME)
    }

    private companion object {
        const val REQUEST_FILE = 41
    }
}
