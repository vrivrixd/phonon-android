package io.github.vrivrixd.phonon

import android.os.Bundle
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * "Extra languages": Navigate up, then one row per downloadable language, its name with its size
 * (or how much has come while it downloads), and one button that says what it will do: download,
 * cancel the download, or remove. Everything happens in the row, with no window on top.
 */
class LanguagesActivity : AppCompatActivity() {
    private lateinit var column: Column
    private val rows = ArrayList<Row>()
    private val listener = { rows.forEach { it.refresh() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        column = Column(this)
        screen(ScrollView(this).apply { addView(column.view) }, up = true)
        column.text(getString(R.string.extra_languages_help))
        val display = resources.configuration.locales[0]
        for (lang in Languages.EXTRA.sortedBy { it.name(display).lowercase(display) }) rows += Row(lang)
    }

    override fun onStart() {
        super.onStart()
        LanguagePacks.addListener(listener)
        listener()
    }

    override fun onStop() {
        LanguagePacks.removeListener(listener)
        super.onStop()
    }

    private inner class Row(private val lang: Language) {
        private val label = TextView(this@LanguagesActivity).apply {
            setPadding(0, 0, column.pad, 0)
            textSize = 16f
        }
        private val button = MaterialButton(this@LanguagesActivity)
        private var wasBusy = false

        init {
            val row = LinearLayout(this@LanguagesActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, column.pad / 4, 0, column.pad / 4)
                addView(label, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                addView(button, WRAP_CONTENT, WRAP_CONTENT)
            }
            column.view.addView(row, MATCH_PARENT, WRAP_CONTENT)
            button.setOnClickListener { act() }
        }

        private val name get() = lang.name(resources.configuration.locales[0])
        private val size get() = Formatter.formatShortFileSize(this@LanguagesActivity, lang.pack?.size ?: 0)

        fun refresh() {
            val job = LanguagePacks.job(lang.code)
            val installed = LanguagePacks.installed(this@LanguagesActivity, lang.code) != null
            val busy = job is LanguagePacks.Job.Downloading || job is LanguagePacks.Job.Unpacking
            label.text = when (job) {
                is LanguagePacks.Job.Downloading -> getString(
                    R.string.language_downloading, name,
                    Formatter.formatShortFileSize(this@LanguagesActivity, job.bytes), size,
                )
                is LanguagePacks.Job.Unpacking -> getString(R.string.language_unpacking, name)
                is LanguagePacks.Job.Failed -> getString(
                    when (job.reason) {
                        LanguagePacks.Reason.NETWORK -> R.string.language_failed_network
                        LanguagePacks.Reason.SPACE -> R.string.language_failed_space
                        LanguagePacks.Reason.DAMAGED -> R.string.language_failed_damaged
                    }, name,
                )
                else -> if (installed) getString(R.string.language_installed, name, size) else getString(R.string.language_size, name, size)
            }
            button.setText(
                when {
                    busy -> R.string.language_cancel
                    installed -> R.string.language_remove
                    else -> R.string.language_download
                },
            )
            button.contentDescription = "${button.text}, $name"
            // Said once, when a download ends, so the person need not keep checking the row.
            if (wasBusy && !busy) {
                val done = if (installed) getString(R.string.language_ready, name) else label.text.toString()
                label.announceForAccessibility(done)
            }
            wasBusy = busy
        }

        private fun act() {
            val job = LanguagePacks.job(lang.code)
            when {
                job is LanguagePacks.Job.Downloading || job is LanguagePacks.Job.Unpacking ->
                    LanguagePacks.cancel(this@LanguagesActivity, lang.code)
                LanguagePacks.installed(this@LanguagesActivity, lang.code) != null -> confirmRemove()
                else -> LanguagePacks.download(this@LanguagesActivity, lang)
            }
        }

        // Cancel is the negative button, which Android places before the positive one.
        private fun confirmRemove() {
            MaterialAlertDialogBuilder(this@LanguagesActivity)
                .setMessage(getString(R.string.language_remove_confirm, name))
                .setPositiveButton(R.string.language_remove) { _, _ -> LanguagePacks.remove(this@LanguagesActivity, lang.code) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }
}
