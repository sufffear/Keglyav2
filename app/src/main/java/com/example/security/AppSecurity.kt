package com.example.security

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Варианты автоматической блокировки приложения. 0 секунд — сразу после выхода. */
enum class AppLockTimeout(val seconds: Int, val titleRu: String) {
    IMMEDIATELY(0, "Сразу после выхода"),
    SECONDS_30(30, "Через 30 секунд"),
    MINUTE_1(60, "Через 1 минуту"),
    MINUTES_5(300, "Через 5 минут"),
    MINUTES_15(900, "Через 15 минут");

    companion object {
        const val DEFAULT_SECONDS = 60
        fun fromSeconds(seconds: Int): AppLockTimeout =
            entries.firstOrNull { it.seconds == seconds } ?: MINUTE_1
    }
}

/** Настройки защиты доступа и видимости. Не входят в резервные копии и не удаляются при очистке данных. */
data class AppSecuritySettings(
    val lockEnabled: Boolean = false,
    val autoLockTimeoutSeconds: Int = AppLockTimeout.DEFAULT_SECONDS,
    val hideRecentApps: Boolean = false,
    val blockScreenshots: Boolean = false,
) {
    val timeout: AppLockTimeout get() = AppLockTimeout.fromSeconds(autoLockTimeoutSeconds)
}

data class VisibilityProtection(
    val secureWindow: Boolean,
    val hideRecents: Boolean,
)

/**
 * Единое правило видимости для окна приложения.
 * На Android до 13 скрытие в недавних и запрет снимков используют общий FLAG_SECURE,
 * а включённая блокировка приложения всегда скрывает содержимое в списке недавних.
 */
fun computeVisibilityProtection(
    settings: AppSecuritySettings,
    sdkInt: Int = android.os.Build.VERSION.SDK_INT,
): VisibilityProtection {
    val hideRecents = settings.hideRecentApps || settings.lockEnabled
    val secureWindow = settings.blockScreenshots || (sdkInt < 33 && hideRecents)
    return VisibilityProtection(secureWindow = secureWindow, hideRecents = hideRecents)
}

/**
 * Синхронное локальное хранилище защитных настроек.
 * Отделено от пользовательских настроек DataStore: должно быть доступно до первого кадра и
 * намеренно не переносится между устройствами и не сбрасывается вместе с данными.
 */
object AppSecurityStore {
    const val PREFS_NAME = "velaris_security"
    private const val KEY_LOCK_ENABLED = "lock_enabled"
    private const val KEY_AUTO_LOCK_TIMEOUT = "auto_lock_timeout_seconds"
    private const val KEY_HIDE_RECENTS = "hide_recent_apps"
    private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"

    @Volatile
    private var appContext: Context? = null
    private val lock = Any()
    private val _settings = MutableStateFlow(AppSecuritySettings())
    val settings: StateFlow<AppSecuritySettings> = _settings.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext
        synchronized(lock) {
            if (appContext === app) return
            appContext = app
            _settings.value = read(app)
        }
    }

    /** Значение доступно синхронно сразу после [init]. */
    fun current(): AppSecuritySettings = _settings.value

    fun setLockEnabled(enabled: Boolean) = update { prefs, old ->
        prefs.edit(commit = true) { putBoolean(KEY_LOCK_ENABLED, enabled) }
        old.copy(lockEnabled = enabled)
    }

    fun setAutoLockTimeoutSeconds(seconds: Int) {
        val normalized = AppLockTimeout.fromSeconds(seconds).seconds
        update { prefs, old ->
            prefs.edit(commit = true) { putInt(KEY_AUTO_LOCK_TIMEOUT, normalized) }
            old.copy(autoLockTimeoutSeconds = normalized)
        }
    }

    fun setHideRecentApps(enabled: Boolean) {
        update { prefs, old ->
            prefs.edit(commit = true) { putBoolean(KEY_HIDE_RECENTS, enabled) }
            old.copy(hideRecentApps = enabled)
        }
    }

    fun setBlockScreenshots(enabled: Boolean) {
        update { prefs, old ->
            prefs.edit(commit = true) { putBoolean(KEY_BLOCK_SCREENSHOTS, enabled) }
            old.copy(blockScreenshots = enabled)
        }
    }

    private inline fun update(transform: (android.content.SharedPreferences, AppSecuritySettings) -> AppSecuritySettings) {
        val app = appContext ?: return
        synchronized(lock) {
            val old = _settings.value
            val updated = transform(app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), old)
            _settings.value = updated
            AppLockSession.onSettingsChanged(old, updated)
        }
    }

    private fun read(context: Context): AppSecuritySettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val timeout = AppLockTimeout.fromSeconds(
            prefs.getInt(KEY_AUTO_LOCK_TIMEOUT, AppLockTimeout.DEFAULT_SECONDS)
        )
        return AppSecuritySettings(
            lockEnabled = prefs.getBoolean(KEY_LOCK_ENABLED, false),
            autoLockTimeoutSeconds = timeout.seconds,
            hideRecentApps = prefs.getBoolean(KEY_HIDE_RECENTS, false),
            blockScreenshots = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, false),
        )
    }

    internal fun resetInMemoryForTests() {
        appContext = null
        _settings.value = AppSecuritySettings()
    }
}

/**
 * Состояние блокировки в рамках текущего процесса.
 * Использует монотонное время, переживает пересоздание Activity и поворот экрана,
 * но всегда требует разблокировки после запуска нового процесса.
 */
object AppLockSession {
    private val lock = Any()
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var initialized = false
    private var unlockedInProcess = false
    private var backgroundedAtElapsedMs: Long? = null
    private var authDialogActive = false

    fun initialize(settings: AppSecuritySettings) {
        synchronized(lock) {
            if (!initialized) {
                initialized = true
                unlockedInProcess = false
                backgroundedAtElapsedMs = null
                _locked.value = settings.lockEnabled
            } else if (!settings.lockEnabled) {
                unlockedInProcess = false
                backgroundedAtElapsedMs = null
                _locked.value = false
            }
        }
    }

    fun onSettingsChanged(old: AppSecuritySettings, updated: AppSecuritySettings) {
        synchronized(lock) {
            if (!initialized) {
                initialized = true
                _locked.value = updated.lockEnabled
                unlockedInProcess = !updated.lockEnabled
                return
            }
            when {
                !updated.lockEnabled -> {
                    unlockedInProcess = false
                    backgroundedAtElapsedMs = null
                    _locked.value = false
                }
                !old.lockEnabled && updated.lockEnabled -> {
                    // Включение защиты всегда выполняется после успешного системного подтверждения.
                    unlockedInProcess = true
                    backgroundedAtElapsedMs = null
                    _locked.value = false
                }
            }
        }
    }

    fun setAuthDialogActive(active: Boolean) {
        synchronized(lock) { authDialogActive = active }
    }

    fun isAuthDialogActive(): Boolean = synchronized(lock) { authDialogActive }

    fun onAppForegrounded(nowElapsedMs: Long, settings: AppSecuritySettings) {
        synchronized(lock) {
            if (!settings.lockEnabled) {
                _locked.value = false
                backgroundedAtElapsedMs = null
                return
            }
            if (!unlockedInProcess) {
                _locked.value = true
                backgroundedAtElapsedMs = null
                return
            }
            val backgroundedAt = backgroundedAtElapsedMs
            if (backgroundedAt != null) {
                val elapsed = nowElapsedMs - backgroundedAt
                val timeoutMs = settings.autoLockTimeoutSeconds.coerceAtLeast(0) * 1_000L
                if (elapsed < 0L || elapsed >= timeoutMs) {
                    unlockedInProcess = false
                    _locked.value = true
                }
            }
            backgroundedAtElapsedMs = null
        }
    }

    fun onAppBackgrounded(
        nowElapsedMs: Long,
        settings: AppSecuritySettings,
        isChangingConfigurations: Boolean,
        fromAuthDialog: Boolean = isAuthDialogActive(),
    ) {
        synchronized(lock) {
            if (isChangingConfigurations) return
            if (!settings.lockEnabled) return
            // Время в фоне учитывается и при открытом системном диалоге: сворачивание
            // приложения во время подтверждения не должно пропускать автоматическую блокировку.
            if (backgroundedAtElapsedMs == null) backgroundedAtElapsedMs = nowElapsedMs
        }
    }

    fun unlock() {
        synchronized(lock) {
            unlockedInProcess = true
            backgroundedAtElapsedMs = null
            _locked.value = false
        }
    }

    fun syncAfterDisable() {
        synchronized(lock) {
            unlockedInProcess = false
            backgroundedAtElapsedMs = null
            _locked.value = false
        }
    }

    fun lockNow() {
        val settings = AppSecurityStore.current()
        if (!settings.lockEnabled) return
        synchronized(lock) {
            unlockedInProcess = false
            backgroundedAtElapsedMs = null
            _locked.value = true
        }
    }

    internal fun resetProcessForTests() {
        synchronized(lock) {
            initialized = false
            unlockedInProcess = false
            backgroundedAtElapsedMs = null
            authDialogActive = false
            _locked.value = false
        }
    }

    internal fun resetForTests(settings: AppSecuritySettings = AppSecuritySettings()) {
        resetProcessForTests()
        initialize(settings)
    }
}
