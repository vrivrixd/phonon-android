package io.github.vrivrixd.phonon

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import java.util.Locale

/**
 * Where a file opened from a file manager or shared from another app arrives. A voice
 * (.safetensors) goes to the extra voices screen, a speech dictionary (.dic) to the settings,
 * which then ask what to do with it as their own buttons do. It shows nothing itself.
 */
class OpenFileActivity : Activity() {
    @Suppress("DEPRECATION") // getParcelableExtra(name, class) needs Android 13.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            else -> intent?.data
        }
        val target = uri?.let { kind(it) }
        if (uri == null || target == null) {
            Toast.makeText(this, R.string.open_unknown, Toast.LENGTH_LONG).show()
        } else {
            startActivity(
                Intent(this, target).setData(uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
        finish()
    }

    /** By the file's name, else by its first bytes: a voice starts with its header's length, then "{". */
    private fun kind(uri: Uri): Class<*>? {
        val name = try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        } ?: uri.lastPathSegment.orEmpty()
        when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "safetensors" -> return VoiceManagerActivity::class.java
            "dic" -> return SettingsActivity::class.java
        }
        val head = try {
            contentResolver.openInputStream(uri)?.use { input -> ByteArray(9).also { if (input.read(it) < 9) return null } }
        } catch (e: Exception) {
            null
        } ?: return null
        return if (head[8] == '{'.code.toByte()) VoiceManagerActivity::class.java else null
    }
}
