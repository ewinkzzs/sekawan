package com.museai.container

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Hides everything until the phone's owner confirms with a fingerprint, face, or the phone's own PIN.
 * Android does the checking; the app only learns whether it succeeded.
 */
internal class AppLock(private val activity: ComponentActivity) {
    var isEnabled by mutableStateOf(AppPrefs.of(activity).getBoolean(AppPrefs.APP_LOCK, false))
        private set
    var isLocked by mutableStateOf(isEnabled)
        private set

    private var promptWanted = isLocked
    private var leftAtMs = 0L
    private var onConfirmed: (() -> Unit)? = null

    /** Android 10 and older: the phone's own confirmation screen. Must be registered before the activity starts. */
    private val confirmScreen = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finish(it.resultCode == android.app.Activity.RESULT_OK)
    }

    private val keyguard get() = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    val hasScreenLock: Boolean get() = keyguard.isDeviceSecure

    fun onStop() {
        leftAtMs = SystemClock.elapsedRealtime()
    }

    fun onStart() {
        if (isEnabled && !isLocked && leftAtMs > 0L && SystemClock.elapsedRealtime() - leftAtMs >= GRACE_MS) {
            isLocked = true
            promptWanted = true
        }
    }

    /** Asks by itself once per lock. After a cancel, only the button asks again. */
    fun onResume() {
        if (isLocked && promptWanted) unlock()
    }

    fun unlock() {
        promptWanted = false
        // The screen lock was removed after this was switched on: nothing is left to confirm with.
        if (!hasScreenLock) {
            isLocked = false
            return
        }
        confirm { isLocked = false }
    }

    /** Both directions need confirmation, so a borrowed phone cannot switch the lock off. */
    fun changeEnabled(enabled: Boolean) = confirm {
        isEnabled = enabled
        AppPrefs.of(activity).edit().putBoolean(AppPrefs.APP_LOCK, enabled).apply()
        applyPrivacy()
    }

    /** Keeps account contents out of the recent-apps preview while the lock is on. */
    fun applyPrivacy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(!isEnabled)
        }
    }

    private fun confirm(action: () -> Unit) {
        if (onConfirmed != null) return
        onConfirmed = action
        val title = tr("Buka kunci Sekawan", "Unlock Sekawan")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = finish(true)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = finish(false)
            }
            BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(CancellationSignal(), activity.mainExecutor, callback)
        } else {
            @Suppress("DEPRECATION")
            val intent: Intent? = keyguard.createConfirmDeviceCredentialIntent(title, null)
            if (intent == null) finish(false) else confirmScreen.launch(intent)
        }
    }

    private fun finish(confirmed: Boolean) {
        val action = onConfirmed
        onConfirmed = null
        if (confirmed) action?.invoke()
    }

    companion object {
        /** Long enough to pick a file or copy a code from another app without being asked again. */
        const val GRACE_MS = 30_000L
    }
}
