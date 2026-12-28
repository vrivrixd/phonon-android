package io.github.vrivrixd.phonon

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.radiobutton.MaterialRadioButton
import android.os.Bundle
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
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * The speech dictionary: Navigate up, then the entries (a tap edits one, a long press offers edit
 * and delete), then a button to add one. Entries apply in the order shown, as in NVDA.
 */
class DictionaryActivity : AppCompatActivity() {
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var empty: TextView
    private var entries: List<DictionaryEntry> = emptyList()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pad = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pad = (16 * resources.displayMetrics.density).toInt()
        empty = TextView(this).apply {
            setText(R.string.dictionary_empty)
            setPadding(0, pad / 2, 0, pad / 2)
        }
        val list = ListView(this)
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> edit(position) }
        list.setOnItemLongClickListener { _, _, position, _ ->
            options(position)
            true
        }
        val add = MaterialButton(this).apply {
            setText(R.string.add_entry)
            setOnClickListener { edit(-1) }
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

    private fun refresh() {
        entries = SpeechDictionary.entries(this)
        adapter.clear()
        adapter.addAll(entries.map { label(it) })
        empty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun label(entry: DictionaryEntry) =
        if (entry.replacement.isBlank()) getString(R.string.entry_row_silent, entry.original)
        else getString(R.string.entry_row, entry.original, entry.replacement)

    private fun save(list: List<DictionaryEntry>) {
        try {
            SpeechDictionary.save(this, list)
        } catch (e: Exception) {
            Toast.makeText(this, e.toString(), Toast.LENGTH_LONG).show()
        }
        refresh()
    }

    private fun options(position: Int) {
        val entry = entries.getOrNull(position) ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle(entry.original)
            .setItems(arrayOf(getString(R.string.edit), getString(R.string.delete), getString(R.string.delete_all_entries))) { _, which ->
                when (which) {
                    0 -> edit(position)
                    1 -> delete(position)
                    else -> if (entries.size == 1) delete(position) else deleteAll()
                }
            }
            .show()
    }

    private fun delete(position: Int) {
        val entry = entries.getOrNull(position) ?: return
        MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.entry_delete_confirm, entry.original))
            .setPositiveButton(R.string.delete) { _, _ -> save(entries.filterIndexed { i, _ -> i != position }) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // Cancel is the negative button, which Android places before the positive one.
    private fun deleteAll() {
        MaterialAlertDialogBuilder(this)
            .setMessage(getString(R.string.delete_all_confirm, entries.size))
            .setPositiveButton(R.string.delete_all) { _, _ -> save(emptyList()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** Edit the entry at [position], or add one when it is -1. */
    private fun edit(position: Int) {
        val current = entries.getOrNull(position)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }
        fun field(label: Int, value: String): EditText {
            val title = TextView(this).apply { setText(label) }
            val input = EditText(this).apply {
                id = View.generateViewId()
                setText(value)
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            }
            title.labelFor = input.id
            box.addView(title, MATCH_PARENT, WRAP_CONTENT)
            box.addView(input, MATCH_PARENT, WRAP_CONTENT)
            return input
        }
        val original = field(R.string.entry_original, current?.original.orEmpty())
        val replacement = field(R.string.entry_replacement, current?.replacement.orEmpty())
        val comment = field(R.string.entry_comment, current?.comment.orEmpty())
        val caseSensitive = MaterialCheckBox(this).apply {
            setText(R.string.entry_case)
            isChecked = current?.caseSensitive ?: false
        }
        box.addView(caseSensitive, MATCH_PARENT, WRAP_CONTENT)
        box.addView(TextView(this).apply {
            setText(R.string.entry_type)
            setPadding(0, pad / 2, 0, 0)
        }, MATCH_PARENT, WRAP_CONTENT)
        val types = EntryType.entries
        val typeLabels = listOf(
            R.string.type_word, R.string.type_anywhere, R.string.type_regex, R.string.type_part,
            R.string.type_start, R.string.type_end, R.string.type_wildcards,
        )
        val group = RadioGroup(this)
        val buttons = types.indices.map { i ->
            MaterialRadioButton(this).apply {
                id = View.generateViewId()
                setText(typeLabels[i])
                group.addView(this, MATCH_PARENT, WRAP_CONTENT)
            }
        }
        group.check(buttons[types.indexOf(current?.type ?: EntryType.WORD)].id)
        box.addView(group, MATCH_PARENT, WRAP_CONTENT)

        fun read() = DictionaryEntry(
            original.text.toString(),
            replacement.text.toString(),
            caseSensitive.isChecked,
            types[buttons.indexOfFirst { it.id == group.checkedRadioButtonId }.coerceAtLeast(0)],
            comment.text.toString().trim(),
        )

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (position < 0) R.string.add_entry else R.string.edit_entry)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.listen, null)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        // Set here rather than in the builder, whose buttons always close the dialog.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val entry = read()
            val problem = problem(entry)
            if (problem != null) {
                Toast.makeText(this, problem, Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            dialog.dismiss()
            save(if (position in entries.indices) entries.mapIndexed { i, e -> if (i == position) entry else e } else entries + entry)
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val entry = read()
            val problem = problem(entry)
            if (problem != null) Toast.makeText(this, problem, Toast.LENGTH_LONG).show()
            // A regular expression's original is a pattern, not something to read.
            else say(if (entry.type == EntryType.REGEX) entry.replacement else entry.apply(entry.original))
        }
        original.requestFocus()
    }

    private fun problem(entry: DictionaryEntry): Int? = when {
        entry.original.isEmpty() -> R.string.entry_needs_original
        !entry.valid -> R.string.entry_bad_regex
        else -> null
    }

    private fun say(text: String) {
        val engine = tts
        if (engine == null || !ttsReady) {
            Toast.makeText(this, R.string.engine_starting, Toast.LENGTH_SHORT).show()
            return
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sample")
    }
}
