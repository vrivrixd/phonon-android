package io.github.vrivrixd.phonon

import android.content.Context
import android.os.UserManager

/**
 * Where things are kept, so the engine can speak before the first unlock after a restart, when
 * Android opens only "device protected" storage. The model and the settings live there. The voices
 * a person added stay in the private storage, which opens at the first unlock.
 */
object Storage {
    @Volatile private var unlocked = false

    fun device(context: Context): Context = context.createDeviceProtectedStorageContext()

    /** Whether the phone was unlocked since it started. Once true it stays true. */
    fun unlocked(context: Context): Boolean {
        if (!unlocked) unlocked = (context.getSystemService(Context.USER_SERVICE) as UserManager).isUserUnlocked
        return unlocked
    }
}
