// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.SharedPreferences
import app.anoiko.core.EventStore
import app.anoiko.core.FileEventStore
import app.anoiko.core.KeyValueStore
import app.anoiko.core.SettingsStore
import app.anoiko.core.Uuids
import app.anoiko.core.backup.BackupService
import java.io.File

class AnoikoApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/** The settings store on top of Android's SharedPreferences (app-private, never backed up). */
class SharedPreferencesKeyValueStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) = prefs.edit().putString(key, value).apply()
    override fun remove(key: String) = prefs.edit().remove(key).apply()
    // commit() so "Delete everything" is on disk before the call returns.
    override fun clear() { prefs.edit().clear().commit() }
}

/** App-wide singletons. Everything lives in app-private storage; nothing is sent anywhere. */
class AppContainer(context: Context) {
    val store: EventStore = FileEventStore(File(context.filesDir, "events.jsonl"))

    val settings = SettingsStore(SharedPreferencesKeyValueStore(context.getSharedPreferences("settings", Context.MODE_PRIVATE)))

    /** Process-wide, so turning the phone doesn't lock the app again. Starts locked when app lock is on. */
    val appLock = AppLockState(
        isEnabled = { settings.appLockEnabled },
        hasScreenLock = { context.getSystemService(KeyguardManager::class.java).isDeviceSecure },
    )

    val versionName: String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "0.1.0"

    val backup = BackupService(appLabel = "android $versionName")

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
