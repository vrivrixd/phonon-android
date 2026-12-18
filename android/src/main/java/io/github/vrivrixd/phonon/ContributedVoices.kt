package io.github.vrivrixd.phonon

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import java.io.IOException

/**
 * The voices contributed for this app only. They ship as one encrypted file that the native
 * library opens in memory, so no usable voice file is ever in the APK or on the phone's storage.
 * The file opens only in an app signed with this app's certificate. Builds without it lack these
 * voices and nothing else.
 */
object ContributedVoices {
    private const val ASSET = "voices.dat"

    /** Add them to a model that has just loaded. A failure leaves the other voices working. */
    fun load(context: Context, tts: PhononTTS) {
        val pack = try {
            context.assets.open(ASSET).use { it.readBytes() }
        } catch (e: IOException) {
            return
        }
        try {
            tts.addVoicePack(pack, certificate(context))
        } catch (e: Exception) {
            Log.e("PhononVoices", "the contributed voices did not open", e)
        }
    }

    @Suppress("DEPRECATION")
    private fun certificate(context: Context): ByteArray {
        val packages = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packages.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners
        } else {
            packages.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        return checkNotNull(signatures?.firstOrNull()) { "the app has no signature" }.toByteArray()
    }
}
