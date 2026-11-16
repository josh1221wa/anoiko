// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLockStateTest {
    private var enabled = true
    private val lock = AppLockState(isEnabled = { enabled })

    @Test
    fun theAppStartsLockedOnlyWhenTheLockIsOn() {
        assertTrue(AppLockState(isEnabled = { true }).locked.value)
        assertFalse(AppLockState(isEnabled = { false }).locked.value)
    }

    @Test
    fun unlockingOpensTheApp() {
        lock.unlock()
        assertFalse(lock.locked.value)
    }

    @Test
    fun goingToTheBackgroundLocksAgain() {
        lock.unlock()
        lock.onBackground()
        assertTrue(lock.locked.value)
    }

    @Test
    fun withoutALockNothingEverLocks() {
        enabled = false
        val unlocked = AppLockState(isEnabled = { enabled })
        unlocked.onBackground()
        assertFalse(unlocked.locked.value)
    }

    @Test
    fun aFilePickerWeOpenedDoesNotLockOnTheWayOut() {
        lock.unlock()
        lock.skipNextBackground()
        lock.onBackground() // the picker takes the screen
        assertFalse(lock.locked.value)

        lock.onBackground() // a later, real departure locks as usual
        assertTrue(lock.locked.value)
    }

    @Test
    fun aCancelledPickerClearsTheSkip() {
        lock.unlock()
        lock.skipNextBackground()
        lock.clearSkip() // the picker came back without the app ever stopping
        lock.onBackground()
        assertTrue(lock.locked.value)
    }

    @Test
    fun turningTheLockOffUnlocksAtOnce() {
        assertTrue(lock.locked.value)
        enabled = false
        lock.onSettingChanged()
        assertFalse(lock.locked.value)
    }

    @Test
    fun turningTheLockOnDoesNotLockTheScreenTheUserIsLookingAt() {
        enabled = false
        val unlocked = AppLockState(isEnabled = { enabled })
        enabled = true
        unlocked.onSettingChanged()
        assertFalse(unlocked.locked.value)

        unlocked.onBackground() // it locks the next time the app goes away
        assertTrue(unlocked.locked.value)
    }
}
