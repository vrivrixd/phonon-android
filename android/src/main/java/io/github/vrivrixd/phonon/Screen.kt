package io.github.vrivrixd.phonon

import android.os.Build
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatSpinner
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox

/**
 * The frame every screen shares, as in Mic Monitor: the bar at the top, with Navigate up first on
 * screens below the main one, then the screen's own content.
 */
fun AppCompatActivity.screen(content: View, up: Boolean) {
    val root = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        fitsSystemWindows = true
    }
    val bar = layoutInflater.inflate(R.layout.toolbar, root, false)
    root.addView(bar)
    root.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
    setContentView(root)
    val toolbar = bar.findViewById<MaterialToolbar>(R.id.toolbar)
    setSupportActionBar(toolbar)
    if (up) {
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }
    }
}

/** Builds a column of controls, each a single stop for the screen reader. */
class Column(private val activity: AppCompatActivity) {
    val pad = (16 * activity.resources.displayMetrics.density).toInt()
    val view = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(pad, pad / 2, pad, pad)
    }

    fun heading(label: Int) = TextView(activity).apply {
        setText(label)
        textSize = 20f
        setPadding(0, pad, 0, pad / 2)
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        view.addView(this, MATCH_PARENT, WRAP_CONTENT)
    }

    fun text(label: String) = TextView(activity).apply {
        text = label
        setPadding(0, 0, 0, pad / 2)
        view.addView(this, MATCH_PARENT, WRAP_CONTENT)
    }

    fun button(label: String, action: () -> Unit) = MaterialButton(activity).apply {
        text = label
        setOnClickListener { action() }
        view.addView(this, MATCH_PARENT, WRAP_CONTENT)
    }

    fun check(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) = MaterialCheckBox(activity).apply {
        setText(label)
        isChecked = checked
        minHeight = pad * 3
        setOnCheckedChangeListener { _, on -> onChange(on) }
        view.addView(this, MATCH_PARENT, WRAP_CONTENT)
    }

    /**
     * A choice: the visible label stays out of the screen reader's way, and the control says the
     * name and the chosen value in one announcement, as Mic Monitor's settings do.
     */
    fun choice(label: String, options: List<String>, selected: Int, onChange: (Int) -> Unit): AppCompatSpinner {
        val title = TextView(activity).apply {
            text = label
            setPadding(0, pad / 2, 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val spinner = AppCompatSpinner(activity)
        spinner.adapter = adapter(options)
        spinner.setSelection(selected, false)
        spinner.minimumHeight = pad * 3
        describe(spinner, label)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                describe(spinner, label)
                onChange(position)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        view.addView(title, MATCH_PARENT, WRAP_CONTENT)
        view.addView(spinner, MATCH_PARENT, WRAP_CONTENT)
        return spinner
    }

    fun adapter(options: List<String>) =
        ArrayAdapter(activity, android.R.layout.simple_spinner_item, options).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    fun describe(spinner: AppCompatSpinner, label: String) {
        val value = spinner.selectedItem as? String ?: return
        spinner.contentDescription = "$label, $value"
    }
}

fun AppCompatActivity.toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
