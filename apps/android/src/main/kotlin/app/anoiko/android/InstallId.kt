// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import app.anoiko.core.KeyValueStore
import app.anoiko.core.Uuids

/**
 * A random id for this install (never a hardware id), written into each event. It is made when it is
 * first needed. Delete everything erases it, so a fresh start can't be tied to the old data.
 */
class InstallId(private val store: KeyValueStore) {
    fun current(): String = store.getString(KEY) ?: Uuids.v4().also { store.putString(KEY, it) }

    fun clear() = store.clear()

    private companion object {
        const val KEY = "deviceId"
    }
}
