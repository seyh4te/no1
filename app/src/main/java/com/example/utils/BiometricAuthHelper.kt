package com.example.utils

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricCapability {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

object BiometricAuthHelper {

    private data class AuthenticatorConfig(
        val authenticators: Int,
        val includesDeviceCredential: Boolean
    )

    private fun resolveConfig(context: Context): AuthenticatorConfig? {
        val manager = BiometricManager.from(context)
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(AuthenticatorConfig(BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL, true))
                add(AuthenticatorConfig(BIOMETRIC_WEAK or DEVICE_CREDENTIAL, true))
                add(AuthenticatorConfig(BIOMETRIC_STRONG or DEVICE_CREDENTIAL, true))
            }
            add(AuthenticatorConfig(BIOMETRIC_WEAK, false))
            add(AuthenticatorConfig(BIOMETRIC_STRONG, false))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(AuthenticatorConfig(DEVICE_CREDENTIAL, true))
            }
        }
        for (candidate in candidates) {
            val status = manager.canAuthenticate(candidate.authenticators)
            if (status == BiometricManager.BIOMETRIC_SUCCESS ||
                status == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
            ) {
                return candidate
            }
        }
        return null
    }

    fun getCapability(context: Context): BiometricCapability {
        val manager = BiometricManager.from(context)
        val config = resolveConfig(context) ?: return BiometricCapability.UNAVAILABLE
        return when (manager.canAuthenticate(config.authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NONE_ENROLLED
            else -> BiometricCapability.UNAVAILABLE
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String?) -> Unit
    ) {
        val config = resolveConfig(activity)
        if (config == null ||
            BiometricManager.from(activity).canAuthenticate(config.authenticators) != BiometricManager.BIOMETRIC_SUCCESS
        ) {
            onError(null)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }
            }
        )

        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setConfirmationRequired(false)
            .setAllowedAuthenticators(config.authenticators)

        // BiometricPrompt forbids negativeButtonText when DEVICE_CREDENTIAL is included
        if (!config.includesDeviceCredential) {
            builder.setNegativeButtonText(negativeButtonText)
        }

        prompt.authenticate(builder.build())
    }
}
