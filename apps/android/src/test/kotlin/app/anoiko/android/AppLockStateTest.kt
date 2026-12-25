// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppLockStateTest {
    private var enabled = true
    private var screenLock = true
    private val lock = AppLockState(isEnabled = { enabled }, hasScreenLock = { screenLock })

    @Test
    fun theAppStartsLockedOnlyWhenTheLockIsOn() {
        assertTrue(AppLockState(isEnabled = { true }, hasScreenLock = { true }).locked.value)
        assertFalse(AppLockState(isEnabled = { false }, hasScreenLock = { true }).locked.value)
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
        val unlocked = AppLockState(isEnabled = { enabled }, hasScreenLock = { true })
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
        val unlocked = AppLockState(isEnabled = { enabled }, hasScreenLock = { true })
        enabled = true
        unlocked.onSettingChanged()
        assertFalse(unlocked.locked.value)

        unlocked.onBackground() // it locks the next time the app goes away
        assertTrue(unlocked.locked.value)
    }

    @Test
    fun aCancelledOrFailedPromptOffersAnotherTry() {
        lock.onUnlockFailed()
        assertEquals(LockNotice.TRY_AGAIN, lock.notice.value)
        assertTrue(lock.locked.value)

        assertFalse(lock.recheckScreenLock()) // coming back must not open a prompt by itself
        assertEquals(LockNotice.TRY_AGAIN, lock.notice.value)

        lock.unlock()
        assertNull(lock.notice.value)
    }

    @Test
    fun aRemovedScreenLockKeepsTheAppLockedAndSaysWhy() {
        screenLock = false
        lock.onUnlockFailed()
        assertEquals(LockNotice.NO_SCREEN_LOCK, lock.notice.value)
        assertTrue(lock.locked.value)

        assertFalse(lock.recheckScreenLock())
        assertEquals(LockNotice.NO_SCREEN_LOCK, lock.notice.value)
        assertTrue(lock.locked.value)
    }

    @Test
    fun aScreenLockRemovedWhileTheAppWasAwayIsNoticedOnReturn() {
        lock.onUnlockFailed()
        screenLock = false
        assertFalse(lock.recheckScreenLock())
        assertEquals(LockNotice.NO_SCREEN_LOCK, lock.notice.value)
    }

    @Test
    fun settingUpAScreenLockAsksOnceAndStaysLockedUntilThen() {
        screenLock = false
        lock.recheckScreenLock()
        screenLock = true

        assertTrue(lock.recheckScreenLock())
        assertNull(lock.notice.value)
        assertTrue(lock.locked.value)
        assertFalse(lock.recheckScreenLock())
    }
}
