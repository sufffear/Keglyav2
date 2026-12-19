package com.example.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.data.BackupCreationOptions
import com.example.data.BackupPreviewInfo
import com.example.data.BenchSignalSettings
import com.example.data.DataCategory
import com.example.data.anyVibrationEnabled
import com.example.data.isSoundCueEnabled
import com.example.data.isVibrationEventEnabled
import com.example.domain.AppBuildInfo
import com.example.domain.MetronomeTickStyle
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.SignalType
import com.example.domain.SoundCueEvent
import com.example.domain.SoundPack
import com.example.domain.VibrationEvent
import com.example.domain.VibrationProfile
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderStore
import com.example.security.AppSecuritySettings
import com.example.ui.OporaReminder
import com.example.ui.theme.VelarisThemeId

enum class SettingsPage(val titleRu: String) {
    MAIN("Настройки"),
    APPEARANCE("Оформление"),
    WORKOUT("Параметры тренировок"),
    POCKET("Карманный режим"),
    SOUND("Звук"),
    SOUND_PROFILE("Звуковой профиль"),
    SOUND_CHECK("Проверка сигналов"),
    VIBRATION("Вибрация"),
    REMINDERS("Напоминания"),
    BACKUP("Резервное копирование"),
    PRIVACY("Конфиденциальность"),
    DATA_MANAGEMENT("Управление данными"),
    WEAR("Часы Wear OS"),
    ABOUT("О приложении"),
}

@Composable
fun SettingsScreen(
    page: SettingsPage,
    onNavigate: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    settings: BenchSignalSettings,
    buildInfo: AppBuildInfo,
    snapshot: PhaseEngineSnapshot,
    onThemeChange: (VelarisThemeId) -> Unit,
    onSoundPackChange: (SoundPack) -> Unit,
    onSoundEnabledChange: (Boolean) -> Unit,
    onMetronomeEnabledChange: (Boolean) -> Unit,
    onMetronomeTickStyleChange: (MetronomeTickStyle) -> Unit,
    onSignalVolumeChange: (Float) -> Unit,
    onMetronomeVolumeChange: (Float) -> Unit,
    onDuckOtherAppsChange: (Boolean) -> Unit,
    onPlaySample: (SignalType, SoundPack) -> Unit,
    onStopSamplePreview: () -> Unit,
    onSoundCueChange: (SoundCueEvent, Boolean) -> Unit = { _, _ -> },
    onVibrationEnabledChange: (Boolean) -> Unit,
    onTransitionVibrationEnabledChange: (Boolean) -> Unit,
    onVibrationMasterChange: (Boolean) -> Unit = {},
    onVibrationProfileChange: (VibrationProfile) -> Unit = {},
    onVibrationEventChange: (VibrationEvent, Boolean) -> Unit = { _, _ -> },
    onVibrationCustomChange: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onTestVibration: (SignalType) -> Unit = {},
    onTestVibrationSequence: () -> Unit = {},
    onStopVibrationPreview: () -> Unit = {},
    onAutoAdvanceChange: (Boolean) -> Unit,
    onAutoAdvanceDelayChange: (Int) -> Unit,
    onPreparationDurationChange: (Int) -> Unit = {},
    onShowCountdownChange: (Boolean) -> Unit = {},
    onKeepScreenOnChange: (Boolean) -> Unit = {},
    onShowBreathHintsChange: (Boolean) -> Unit = {},
    onShowNextPhaseChange: (Boolean) -> Unit = {},
    onPocketModeChange: (Boolean) -> Unit = {},
    onOpenDiagnostics: () -> Unit,
    pendingRestorePreview: BackupPreviewInfo?,
    backupOperationBanner: String?,
    backupErrorMessage: String?,
    onCreateBackupUri: (Uri) -> Unit,
    onInspectBackupUri: (Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onDismissBackupBanners: () -> Unit,
    modifier: Modifier = Modifier,
    securitySettings: AppSecuritySettings = AppSecuritySettings(),
    onRequestAuth: ((onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
    onAppLockEnabledChange: (Boolean) -> Unit = {},
    onAutoLockTimeoutChange: (Int) -> Unit = {},
    onHideRecentAppsChange: (Boolean) -> Unit = {},
    onBlockScreenshotsChange: (Boolean) -> Unit = {},
    dataOperationInProgress: Boolean = false,
    dataOperationMessage: String? = null,
    dataOperationError: String? = null,
    onDeleteData: (DataCategory, Boolean) -> Unit = { _, _ -> },
    onDismissDataBanners: () -> Unit = {},
    backupOperationInProgress: Boolean = false,
    pendingBackupPasswordRequest: Boolean = false,
    onCreateBackupWithOptions: ((Uri, BackupCreationOptions) -> Unit)? = null,
    onSubmitBackupPassword: (CharArray) -> Unit = {},
    onCancelBackupPassword: () -> Unit = {},
) {
    val pageStates = rememberSaveableStateHolder()
    Crossfade(
        targetState = page,
        animationSpec = tween(durationMillis = 160),
        label = "settings_page",
        modifier = modifier.fillMaxSize(),
    ) { current ->
        pageStates.SaveableStateProvider(current.name) {
            val pageScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(pageScroll)
                    .padding(bottom = 18.dp)
                    .testTag("settings_scroll_${current.name.lowercase()}"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (current) {
            SettingsPage.MAIN -> SettingsHub(
                settings = settings,
                buildInfo = buildInfo,
                onNavigate = onNavigate,
                onBack = onBack,
            )

            SettingsPage.APPEARANCE -> AppearanceSettingsScreen(
                selectedTheme = settings.themeId,
                onThemeChange = onThemeChange,
                onBack = onBack,
            )

            SettingsPage.WORKOUT -> WorkoutSettingsScreen(
                autoAdvanceEnabled = settings.autoAdvancePeriodWorkouts,
                delaySeconds = settings.autoAdvanceDelaySeconds.coerceIn(5, 30),
                preparationDurationSeconds = settings.preparationDurationSeconds,
                showCountdown = settings.showCountdown,
                keepScreenOn = settings.keepScreenOn,
                showBreathHints = settings.showBreathHints,
                showNextPhase = settings.showNextPhase,
                onAutoAdvanceChange = onAutoAdvanceChange,
                onDelaySecondsChange = onAutoAdvanceDelayChange,
                onPreparationDurationChange = onPreparationDurationChange,
                onShowCountdownChange = onShowCountdownChange,
                onKeepScreenOnChange = onKeepScreenOnChange,
                onShowBreathHintsChange = onShowBreathHintsChange,
                onShowNextPhaseChange = onShowNextPhaseChange,
                onBack = onBack,
            )

            SettingsPage.POCKET -> PocketModeSettingsScreen(
                pocketModeEnabled = settings.pocketModeEnabled,
                autoAdvanceEnabled = settings.autoAdvancePeriodWorkouts,
                delaySeconds = settings.autoAdvanceDelaySeconds.coerceIn(5, 30),
                soundActive = settings.soundEnabled && (
                    settings.metronomeEnabled || SoundCueEvent.entries.any { settings.isSoundCueEnabled(it) }
                    ),
                vibrationActive = settings.anyVibrationEnabled(),
                keepScreenOn = settings.keepScreenOn,
                isSessionActive = snapshot.isActiveOrPaused,
                onPocketModeChange = onPocketModeChange,
                onAutoAdvanceChange = onAutoAdvanceChange,
                onOpenSound = { onNavigate(SettingsPage.SOUND) },
                onOpenVibration = { onNavigate(SettingsPage.VIBRATION) },
                onOpenWorkoutSettings = { onNavigate(SettingsPage.WORKOUT) },
                onOpenSoundCheck = { onNavigate(SettingsPage.SOUND_CHECK) },
                onTestVibration = onTestVibration,
                onTestSequence = onTestVibrationSequence,
                onStopPreview = onStopVibrationPreview,
                onBack = onBack,
            )

            SettingsPage.SOUND -> SoundSettingsScreen(
                soundEnabled = settings.soundEnabled,
                soundPack = settings.soundPack,
                signalVolume = settings.signalVolume,
                metronomeEnabled = settings.metronomeEnabled,
                metronomeTickStyle = settings.metronomeTickStyle,
                metronomeVolume = settings.metronomeVolume,
                duckOtherApps = settings.duckOtherApps,
                isPreviewBlocked = snapshot.isActiveOrPaused,
                soundCueStates = SoundCueEvent.entries.associateWith { settings.isSoundCueEnabled(it) },
                onSoundEnabledChange = onSoundEnabledChange,
                onSignalVolumeChange = onSignalVolumeChange,
                onMetronomeEnabledChange = onMetronomeEnabledChange,
                onMetronomeTickStyleChange = onMetronomeTickStyleChange,
                onMetronomeVolumeChange = onMetronomeVolumeChange,
                onDuckOtherAppsChange = onDuckOtherAppsChange,
                onSoundCueChange = onSoundCueChange,
                onPlaySample = onPlaySample,
                onStopSamplePreview = onStopSamplePreview,
                onOpenSoundProfile = { onNavigate(SettingsPage.SOUND_PROFILE) },
                onOpenSoundCheck = { onNavigate(SettingsPage.SOUND_CHECK) },
                onBack = onBack,
            )

            SettingsPage.SOUND_PROFILE -> SoundProfileScreen(
                selectedPack = settings.soundPack,
                soundEnabled = settings.soundEnabled,
                isPreviewBlocked = snapshot.isActiveOrPaused,
                onSelectPack = onSoundPackChange,
                onPlaySample = onPlaySample,
                onStopSamplePreview = onStopSamplePreview,
                onBack = onBack,
            )

            SettingsPage.SOUND_CHECK -> SoundCheckScreen(
                selectedPack = settings.soundPack,
                soundEnabled = settings.soundEnabled,
                isPreviewBlocked = snapshot.isActiveOrPaused,
                onPlaySample = onPlaySample,
                onStopSamplePreview = onStopSamplePreview,
                onBack = onBack,
            )

            SettingsPage.VIBRATION -> VibrationSettingsScreen(
                masterEnabled = settings.vibrationMasterEnabled,
                profile = settings.vibrationProfile,
                eventStates = VibrationEvent.entries.associateWith { settings.isVibrationEventEnabled(it) },
                customPulses = settings.vibrationCustomPulses,
                customPulseMs = settings.vibrationCustomPulseMs,
                customGapMs = settings.vibrationCustomGapMs,
                customAmplitudePercent = settings.vibrationCustomAmplitudePercent,
                isSessionActive = snapshot.isActiveOrPaused,
                onMasterChange = onVibrationMasterChange,
                onProfileChange = onVibrationProfileChange,
                onEventChange = onVibrationEventChange,
                onCustomChange = onVibrationCustomChange,
                onTestVibration = onTestVibration,
                onTestSequence = onTestVibrationSequence,
                onStopPreview = onStopVibrationPreview,
                onBack = onBack,
            )

            SettingsPage.REMINDERS -> ReminderSettingsScreen(
                onBack = onBack,
            )

            SettingsPage.BACKUP -> BackupSettingsScreen(
                snapshot = snapshot,
                pendingRestorePreview = pendingRestorePreview,
                backupOperationBanner = backupOperationBanner,
                backupErrorMessage = backupErrorMessage,
                backupOperationInProgress = backupOperationInProgress,
                pendingBackupPasswordRequest = pendingBackupPasswordRequest,
                onCreateBackupUri = { uri, options ->
                    val withOptions = onCreateBackupWithOptions
                    if (withOptions != null) withOptions(uri, options) else onCreateBackupUri(uri)
                },
                onInspectBackupUri = onInspectBackupUri,
                onSubmitBackupPassword = onSubmitBackupPassword,
                onCancelBackupPassword = onCancelBackupPassword,
                onConfirmRestore = onConfirmRestore,
                onCancelRestore = onCancelRestore,
                onDismissBackupBanners = onDismissBackupBanners,
                onBack = onBack,
            )

            SettingsPage.PRIVACY -> PrivacySettingsScreen(
                onBack = onBack,
                security = securitySettings,
                onRequestAuth = onRequestAuth,
                onAppLockEnabledChange = onAppLockEnabledChange,
                onAutoLockTimeoutChange = onAutoLockTimeoutChange,
                onHideRecentAppsChange = onHideRecentAppsChange,
                onBlockScreenshotsChange = onBlockScreenshotsChange,
                onOpenDataManagement = { onNavigate(SettingsPage.DATA_MANAGEMENT) },
            )

            SettingsPage.DATA_MANAGEMENT -> DataManagementScreen(
                lockEnabled = securitySettings.lockEnabled,
                isWorkoutActiveOrPaused = snapshot.isActiveOrPaused,
                isBackupOperationInProgress = backupOperationInProgress,
                deletionInProgress = dataOperationInProgress,
                message = dataOperationMessage,
                errorMessage = dataOperationError,
                onRequestAuth = onRequestAuth,
                onDelete = onDeleteData,
                onDismissBanners = onDismissDataBanners,
                onOpenBackup = { onNavigate(SettingsPage.BACKUP) },
                onBack = onBack,
            )

            SettingsPage.WEAR -> WearSettingsScreen(
                onBack = onBack,
            )

            SettingsPage.ABOUT -> AboutScreen(
                buildInfo = buildInfo,
                onOpenPrivacy = { onNavigate(SettingsPage.PRIVACY) },
                onOpenDiagnostics = onOpenDiagnostics,
                onBack = onBack,
            )
                }
            }
        }
    }
}

@Composable
private fun SettingsHub(
    settings: BenchSignalSettings,
    buildInfo: AppBuildInfo,
    onNavigate: (SettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var reminderSummary by remember { mutableStateOf(reminderHubSummary(context)) }
    val refreshReminderState: () -> Unit = {
        reminderSummary = reminderHubSummary(context)
    }
    LifecycleResumeEffect(context) {
        refreshReminderState()
        onPauseOrDispose { }
    }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == ReminderStore.KEY_STATE) {
                refreshReminderState()
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    val vibrationActive = settings.anyVibrationEnabled()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Настройки",
            onBack = onBack,
        )

        SettingsGroup(title = "Персонализация") {
            SettingsRow(
                icon = Icons.Default.Palette,
                title = "Оформление",
                value = settings.themeId.titleRu.substringBefore(" ("),
                onClick = { onNavigate(SettingsPage.APPEARANCE) },
                testTag = "settings_row_appearance",
            )
        }

        SettingsGroup(title = "Тренировки") {
            SettingsRow(
                icon = Icons.Default.Timer,
                title = "Параметры тренировок",
                value = if (settings.autoAdvancePeriodWorkouts) {
                    "Авто · ${settings.autoAdvanceDelaySeconds} с"
                } else {
                    "Вручную"
                },
                onClick = { onNavigate(SettingsPage.WORKOUT) },
                testTag = "settings_row_workout",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = "Звук",
                value = if (settings.soundEnabled) "Включён" else "Выключен",
                onClick = { onNavigate(SettingsPage.SOUND) },
                testTag = "settings_row_sound",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Vibration,
                title = "Вибрация",
                value = if (vibrationActive) "Включена" else "Выключена",
                onClick = { onNavigate(SettingsPage.VIBRATION) },
                testTag = "settings_row_vibration",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Карманный режим",
                value = if (settings.pocketModeEnabled) "Включён" else "Выключен",
                onClick = { onNavigate(SettingsPage.POCKET) },
                testTag = "settings_row_pocket",
            )
        }

        SettingsGroup(title = "Уведомления") {
            SettingsRow(
                icon = Icons.Default.Notifications,
                title = "Напоминания",
                value = reminderSummary,
                onClick = { onNavigate(SettingsPage.REMINDERS) },
                testTag = "settings_row_reminders",
            )
        }

        SettingsGroup(title = "Данные") {
            SettingsRow(
                icon = Icons.Default.SettingsBackupRestore,
                title = "Резервное копирование",
                onClick = { onNavigate(SettingsPage.BACKUP) },
                testTag = "settings_row_backup",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Lock,
                title = "Конфиденциальность",
                onClick = { onNavigate(SettingsPage.PRIVACY) },
                testTag = "settings_row_privacy",
            )
        }

        SettingsGroup(title = "Приложение") {
            SettingsRow(
                icon = Icons.Default.Watch,
                title = "Часы Wear OS",
                value = "Отдельно",
                onClick = { onNavigate(SettingsPage.WEAR) },
                testTag = "settings_row_wear",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Info,
                title = "О приложении",
                value = buildInfo.versionName,
                onClick = { onNavigate(SettingsPage.ABOUT) },
                testTag = "settings_row_about",
            )
        }

        SettingsNote(
            text = "Изменения применяются сразу и сохраняются на устройстве.",
            modifier = Modifier.testTag("settings_persistence_note"),
        )
    }
}

private fun reminderHubSummary(context: Context): String {
    val state = ReminderStore.load(context)
    val enabled = state.configs.values.filter { it.enabled }
    return when {
        enabled.isEmpty() -> "Выкл"
        enabled.size == 1 && enabled[0].kind == ReminderKind.OPORA_READING &&
            enabled[0].hour == 20 && enabled[0].minute == 0 &&
            OporaReminder.notificationsAllowed(context) -> "20:00"
        else -> "${enabled.size} вкл."
    }
}
