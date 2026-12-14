package com.sonson.zettaiexplorer.ui.vault

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.widget.Toast
import com.sonson.zettaiexplorer.R

/**
 * Asks the system to check who is there (fingerprint, or the screen lock's code) and calls [onOpen] when it is satisfied. The
 * app sees nothing of the fingerprint or the code. A phone with no screen lock cannot open the vault.
 */
fun Activity.unlockVault(onOpen: () -> Unit) {
    if (getSystemService(KeyguardManager::class.java)?.isDeviceSecure != true) {
        Toast.makeText(this, R.string.vault_needs_lock, Toast.LENGTH_LONG).show()
        return
    }
    BiometricPrompt.Builder(this)
        .setTitle(getString(R.string.vault_title))
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(
            CancellationSignal(),
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOpen()
            },
        )
}
