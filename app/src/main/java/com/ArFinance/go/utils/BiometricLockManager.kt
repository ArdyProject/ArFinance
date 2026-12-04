package com.ArFinance.go.utils

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

object BiometricLockManager {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    sealed class Availability {
        data object Available : Availability()
        data class Unavailable(val reason: String) : Availability()
    }

    fun checkAvailability(context: Context): Availability {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Availability.Available
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                Availability.Unavailable("Perangkat belum memiliki PIN, Pola, Sandi, atau Biometrik layar yang aktif.")
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                Availability.Unavailable("Perangkat tidak mendukung autentikasi keamanan layar.")
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                Availability.Unavailable("Sensor autentikasi sedang tidak tersedia.")
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                Availability.Unavailable("Diperlukan pembaruan keamanan sistem untuk menggunakan kunci aplikasi.")
            else ->
                Availability.Unavailable("Autentikasi layar tidak tersedia pada perangkat ini.")
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Kunci Keamanan ArFinance",
        subtitle: String = "Gunakan biometrik atau kunci layar perangkat untuk melanjutkan",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val availability = checkAvailability(activity)
        if (availability is Availability.Unavailable) {
            onError(availability.reason)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onError(errString.toString())
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // System prompt remains open for retry
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        prompt.authenticate(promptInfo)
    }
}
