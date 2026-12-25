// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.android

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * App lock uses the phone's own fingerprint, face or screen lock (PIN, pattern, password), so
 * Anoiko stores no PIN or secret of its own. The prompt's wording never mentions the habit.
 */
class Authenticator(private val activity: FragmentActivity) {
    private val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
    private var prompting = false

    /** False when the phone has no fingerprint or screen lock set up, so a lock would have nothing to ask. */
    fun isAvailable(): Boolean =
        BiometricManager.from(activity).canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS

    /** Shows the system prompt. [onResult] is true only if the user got through. */
    fun authenticate(title: String, onResult: (Boolean) -> Unit) {
        if (prompting) return
        prompting = true
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    prompting = false
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompting = false
                    onResult(false)
                }
            },
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setAllowedAuthenticators(allowed)
                .build(),
        )
    }
}

/** Opens Android's own screen lock setup, or the closest settings screen this phone has. */
fun openScreenLockSetup(activity: Activity) {
    val screens = listOf(
        DevicePolicyManager.ACTION_SET_NEW_PASSWORD,
        Settings.ACTION_SECURITY_SETTINGS,
        Settings.ACTION_SETTINGS,
    )
    for (action in screens) {
        try {
            activity.startActivity(Intent(action))
            return
        } catch (_: ActivityNotFoundException) {
            // This phone doesn't have that screen; try the next one.
        }
    }
}

/** With app lock on, the recent-apps preview is hidden (spec: "also hides the recent-apps preview"). */
object RecentsPrivacy {
    fun apply(activity: Activity, hidden: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Hides only the preview in recents; screenshots still work.
            activity.setRecentsScreenshotEnabled(!hidden)
        } else if (hidden) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
