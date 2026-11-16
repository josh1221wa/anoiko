// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import android.app.Application
import android.content.Context
import app.anoiko.core.EventStore
import app.anoiko.core.FileEventStore
import app.anoiko.core.Uuids
import java.io.File

class AnoikoApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/** App-wide singletons. Everything lives in app-private storage; nothing is sent anywhere. */
class AppContainer(context: Context) {
    val store: EventStore = FileEventStore(File(context.filesDir, "events.jsonl"))

    /** A random id for this install (never a hardware id), stored in device-only settings. */
    val deviceId: String = context.getSharedPreferences("device", Context.MODE_PRIVATE).let { prefs ->
        prefs.getString(KEY_DEVICE_ID, null) ?: Uuids.v4().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }
    }

    private companion object {
        const val KEY_DEVICE_ID = "deviceId"
    }
}
