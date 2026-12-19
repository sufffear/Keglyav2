package com.example.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.R

/** Доступные на устройстве системные способы подтверждения личности. */
data class SystemAuthInfo(
    val hasDeviceCredential: Boolean,
    val hasBiometric: Boolean,
    val available: Boolean,
    val descriptionRu: String,
) {
    val biometricAndCredential: Boolean get() = hasBiometric && hasDeviceCredential
}

fun describeSystemAuth(context: Context): SystemAuthInfo {
    val keyguard = context.getSystemService(KeyguardManager::class.java)
    val hasCredential = keyguard?.isDeviceSecure == true
    val biometricOk = runCatching {
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)
    val description = when {
        hasCredential && biometricOk ->
            "Можно разблокировать отпечатком пальца, поддерживаемой биометрией или PIN-кодом, графическим ключом либо паролем устройства."
        hasCredential ->
            "Используется PIN-код, графический ключ или пароль устройства."
        biometricOk ->
            "Доступна системная биометрия устройства."
        else ->
            "На устройстве не настроен экран блокировки. Настройте PIN-код, графический ключ, пароль или биометрию в системных настройках."
    }
    return SystemAuthInfo(
        hasDeviceCredential = hasCredential,
        hasBiometric = biometricOk,
        available = hasCredential || biometricOk,
        descriptionRu = description,
    )
}

/**
 * Единая обёртка системного подтверждения личности без хранения биометрии или PIN-кодов.
 *
 * Владение запросом привязано к жизненному циклу Activity. При пересоздании окна или
 * уничтожении Activity ожидающий запрос безопасно отменяется: ссылки на старые callback
 * очищаются, системный диалог биометрии отменяется, authDialogActive сбрасывается.
 * AndroidX ActivityResult для Keyguard восстанавливает доставку результата, но без
 * подтверждённого активного запроса устаревший результат игнорируется.
 */
class SystemAuthController(private val activity: FragmentActivity) {
    private var pendingSuccess: (() -> Unit)? = null
    private var pendingFailure: ((String) -> Unit)? = null
    private var pendingForceCredential = false
    private var biometricPromptActive = false
    private var keyguardPending = false
    private var activeBiometricPrompt: BiometricPrompt? = null

    @Volatile
    private var released = false

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
            release()
        }
    }

    private val credentialLauncher: ActivityResultLauncher<Intent> =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            handleKeyguardResult(result.resultCode)
        }

    internal fun handleKeyguardResultForTests(resultCode: Int) {
        handleKeyguardResult(resultCode)
    }

    private fun handleKeyguardResult(resultCode: Int) {
        if (released) return
        if (!keyguardPending) {
            // Результат отменённого пересозданием запроса не должен считаться успехом.
            AppLockSession.setAuthDialogActive(false)
            return
        }
        keyguardPending = false
        if (resultCode == Activity.RESULT_OK) {
            finishSuccess()
        } else {
            finishFailure("Подтверждение отменено. Повторите попытку.")
        }
    }

    init {
        activity.lifecycle.addObserver(lifecycleObserver)
    }

    fun hasPendingRequest(): Boolean =
        pendingSuccess != null || pendingFailure != null || biometricPromptActive || keyguardPending

    internal fun isBiometricPromptActiveForTests(): Boolean = biometricPromptActive

    /** Тестовый хук для подмены системного Intent подтверждения в Robolectric. */
    @Volatile
    internal var credentialIntentFactoryForTests: (() -> Intent?)? = null

    /** Тестовый хук запуска Intent подтверждения (обходит ограничение requestCode Robolectric). */
    @Volatile
    internal var credentialLaunchOverrideForTests: ((Intent) -> Unit)? = null

    fun request(
        forceDeviceCredential: Boolean = false,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        if (released || activity.isFinishing || activity.isDestroyed) {
            onFailure("Системное подтверждение недоступно: экран приложения пересоздаётся. Повторите попытку.")
            return
        }
        if (biometricPromptActive || keyguardPending) {
            onFailure("Системное подтверждение уже запрошено.")
            return
        }
        val info = describeSystemAuth(activity)
        if (!info.available) {
            onFailure("На устройстве не настроен экран блокировки или биометрия. Откройте системные настройки безопасности.")
            return
        }
        pendingSuccess = onSuccess
        pendingFailure = onFailure
        pendingForceCredential = forceDeviceCredential
        AppLockSession.setAuthDialogActive(true)

        when {
            forceDeviceCredential -> launchDeviceCredential(info)
            Build.VERSION.SDK_INT >= 28 && info.hasBiometric -> launchBiometricPrompt(
                useDeviceCredentialCombo = Build.VERSION.SDK_INT >= 30 && info.hasDeviceCredential,
            )
            else -> launchDeviceCredential(info)
        }
    }

    private fun launchBiometricPrompt(useDeviceCredentialCombo: Boolean) {
        if (released || activity.isFinishing || activity.isDestroyed) {
            finishFailure("Системное подтверждение отменено: экран приложения пересоздаётся. Повторите попытку.")
            return
        }
        try {
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        if (released || !biometricPromptActive) return
                        biometricPromptActive = false
                        activeBiometricPrompt = null
                        finishSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (released || !biometricPromptActive) return
                        biometricPromptActive = false
                        activeBiometricPrompt = null
                        if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                            val info = describeSystemAuth(activity)
                            if (info.hasDeviceCredential) {
                                launchDeviceCredential(info)
                            } else {
                                finishFailure(safeAuthError(errorCode))
                            }
                        } else {
                            finishFailure(safeAuthError(errorCode))
                        }
                    }

                    override fun onAuthenticationFailed() {
                        // Пользователь может повторить попытку в том же системном диалоге.
                    }
                },
            )
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.app_name))
                .setSubtitle("Подтвердите личность")
            if (useDeviceCredentialCombo) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                if (Build.VERSION.SDK_INT >= 28 && describeSystemAuth(activity).hasDeviceCredential) {
                    builder.setNegativeButtonText("Пароль устройства")
                } else {
                    builder.setNegativeButtonText("Отмена")
                }
            }
            activeBiometricPrompt = prompt
            biometricPromptActive = true
            prompt.authenticate(builder.build())
        } catch (e: Exception) {
            activeBiometricPrompt = null
            biometricPromptActive = false
            val info = describeSystemAuth(activity)
            if (!pendingForceCredential && info.hasDeviceCredential && !useDeviceCredentialCombo) {
                launchDeviceCredential(info)
            } else {
                finishFailure("Не удалось открыть системное подтверждение: ${e.message ?: "ошибка"}")
            }
        }
    }

    private fun launchDeviceCredential(info: SystemAuthInfo) {
        if (released || activity.isFinishing || activity.isDestroyed) {
            finishFailure("Системное подтверждение отменено: экран приложения пересоздаётся. Повторите попытку.")
            return
        }
        if (!info.hasDeviceCredential) {
            finishFailure("На устройстве не настроен PIN-код, графический ключ или пароль.")
            return
        }
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        val intent = credentialIntentFactoryForTests?.invoke() ?: runCatching {
            keyguard?.createConfirmDeviceCredentialIntent(
                activity.getString(R.string.app_name),
                "Подтвердите личность",
            )
        }.getOrNull()
        if (intent == null) {
            finishFailure("Системный экран подтверждения недоступен на этом устройстве.")
            return
        }
        keyguardPending = true
        try {
            val launchOverride = credentialLaunchOverrideForTests
            if (launchOverride != null) {
                launchOverride(intent)
            } else {
                credentialLauncher.launch(intent)
            }
        } catch (e: Exception) {
            keyguardPending = false
            val fallbackInfo = describeSystemAuth(activity)
            if (!pendingForceCredential && fallbackInfo.hasBiometric && Build.VERSION.SDK_INT >= 28) {
                pendingForceCredential = true
                launchBiometricPrompt(useDeviceCredentialCombo = false)
            } else {
                finishFailure("Не удалось открыть системный экран подтверждения: ${e.message ?: "ошибка"}")
            }
        }
    }

    private fun safeAuthError(code: Int): String = when (code) {
        BiometricPrompt.ERROR_LOCKOUT ->
            "Биометрия временно заблокирована. Введите пароль устройства или повторите позже."
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
            "Биометрия заблокирована системой. Используйте PIN-код, графический ключ или пароль устройства."
        BiometricPrompt.ERROR_NO_BIOMETRICS ->
            "На устройстве не зарегистрирована биометрия."
        BiometricPrompt.ERROR_HW_NOT_PRESENT,
        BiometricPrompt.ERROR_HW_UNAVAILABLE ->
            "Биометрический датчик сейчас недоступен."
        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ->
            "На устройстве не настроен PIN-код, графический ключ или пароль."
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_CANCELED ->
            "Подтверждение отменено."
        else -> "Системное подтверждение не выполнено. Попробуйте ещё раз."
    }

    private fun finishSuccess() {
        if (released) {
            clearPending()
            return
        }
        val callback = pendingSuccess
        clearPending()
        callback?.invoke()
    }

    private fun finishFailure(message: String) {
        if (released) {
            clearPending()
            return
        }
        val callback = pendingFailure
        clearPending()
        callback?.invoke(message)
    }

    private fun clearPending() {
        pendingSuccess = null
        pendingFailure = null
        pendingForceCredential = false
        biometricPromptActive = false
        keyguardPending = false
        activeBiometricPrompt = null
        AppLockSession.setAuthDialogActive(false)
    }

    private fun release() {
        if (released) return
        released = true
        val prompt = activeBiometricPrompt
        activeBiometricPrompt = null
        // Сначала очищаем состояние и authDialogActive, чтобы запоздавшие callback не
        // считались успехом и не оставляли блокировку автоблокировки зависшей.
        pendingSuccess = null
        pendingFailure = null
        pendingForceCredential = false
        biometricPromptActive = false
        keyguardPending = false
        AppLockSession.setAuthDialogActive(false)
        if (prompt != null) {
            runCatching { prompt.cancelAuthentication() }
        }
    }
}
