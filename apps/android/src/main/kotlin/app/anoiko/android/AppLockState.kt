// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * When the app is locked. With app lock on, the app starts locked and locks again each time it
 * goes to the background, so it asks "each time the app opens". Pure logic: the Activity feeds it
 * lifecycle events and the biometric prompt feeds it unlocks.
 */
class AppLockState(private val isEnabled: () -> Boolean) {
    private val lockedFlow = MutableStateFlow(isEnabled())
    private var skipNextBackground = false

    val locked: StateFlow<Boolean> get() = lockedFlow

    /** Call when the app goes to the background (not for a screen rotation). */
    fun onBackground() {
        if (skipNextBackground) {
            skipNextBackground = false
            return
        }
        if (isEnabled()) lockedFlow.value = true
    }

    /**
     * Call right before opening a system screen the app started itself (the file picker for a
     * backup), so coming back from it doesn't ask again. [clearSkip] must follow when it returns.
     */
    fun skipNextBackground() {
        skipNextBackground = true
    }

    fun clearSkip() {
        skipNextBackground = false
    }

    fun unlock() {
        lockedFlow.value = false
    }

    /** Turning the lock off unlocks at once; turning it on takes effect the next time the app goes away. */
    fun onSettingChanged() {
        if (!isEnabled()) lockedFlow.value = false
    }
}
