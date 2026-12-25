// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Why the lock screen is still up after an attempt to open the app. */
enum class LockNotice {
    /** The prompt was cancelled or failed, or the phone has paused attempts. Asking again can work. */
    TRY_AGAIN,

    /** The phone's own screen lock was removed after app lock was turned on, so there is nothing to ask for. */
    NO_SCREEN_LOCK,
}

/**
 * When the app is locked. With app lock on, the app starts locked and locks again each time it
 * goes to the background, so it asks "each time the app opens". Pure logic: the Activity feeds it
 * lifecycle events and the biometric prompt feeds it unlocks. A phone without a screen lock
 * ([hasScreenLock]) never opens the app: it stays locked until the user sets one up.
 */
class AppLockState(private val isEnabled: () -> Boolean, private val hasScreenLock: () -> Boolean) {
    private val lockedFlow = MutableStateFlow(isEnabled())
    private val noticeFlow = MutableStateFlow<LockNotice?>(null)
    private var skipNextBackground = false

    val locked: StateFlow<Boolean> get() = lockedFlow
    val notice: StateFlow<LockNotice?> get() = noticeFlow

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
        noticeFlow.value = null
        lockedFlow.value = false
    }

    /** The prompt ended without letting the user in. */
    fun onUnlockFailed() {
        noticeFlow.value = if (hasScreenLock()) LockNotice.TRY_AGAIN else LockNotice.NO_SCREEN_LOCK
    }

    /**
     * Checks the phone's screen lock again each time the locked app comes to the front. Returns true
     * only when a missing screen lock has been set up since the last check, so the app can ask right
     * away.
     */
    fun recheckScreenLock(): Boolean {
        val wasMissing = noticeFlow.value == LockNotice.NO_SCREEN_LOCK
        if (!hasScreenLock()) {
            noticeFlow.value = LockNotice.NO_SCREEN_LOCK
            return false
        }
        if (wasMissing) noticeFlow.value = null
        return wasMissing
    }

    /** Turning the lock off unlocks at once; turning it on takes effect the next time the app goes away. */
    fun onSettingChanged() {
        if (!isEnabled()) lockedFlow.value = false
    }
}
