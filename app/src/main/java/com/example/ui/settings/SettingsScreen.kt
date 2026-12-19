package com.example.ui.settings

import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BackupPreviewInfo
import com.example.data.BenchSignalSettings
import com.example.domain.AppBuildInfo
import com.example.domain.MetronomeTickStyle
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.SignalType
import com.example.domain.SoundPack
import com.example.ui.OporaReminder
import com.example.ui.theme.VelarisThemeId

enum class SettingsPage(val titleRu: String) {
    MAIN("Настройки"),
    APPEARANCE("Оформление"),
    WORKOUT("Параметры тренировок"),
    SOUND("Звук"),
    SOUND_PROFILE("Звуковой профиль"),
    SOUND_CHECK("Проверка сигналов"),
    VIBRATION("Вибрация"),
    REMINDERS("Напоминания"),
    BACKUP("Резервное копирование"),
    PRIVACY("Конфиденциальность"),
    WEAR("Часы Wear OS"),
    ABOUT("О приложении");

    val parent: SettingsPage?
        get() = when (this) {
            MAIN -> null
            SOUND_PROFILE, SOUND_CHECK -> SOUND
            else -> MAIN
        }
}

@Composable
fun SettingsScreen(
    page: SettingsPage,
    onNavigate: (SettingsPage) -> Unit,
    onBackToHome: () -> Unit,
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
    onPlaySample: (SignalType) -> Unit,
    onStopSamplePreview: () -> Unit,
    onVibrationEnabledChange: (Boolean) -> Unit,
    onTransitionVibrationEnabledChange: (Boolean) -> Unit,
    onTestVibration: () -> Unit,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onAutoAdvanceDelayChange: (Int) -> Unit,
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
) {
    val backToParent: () -> Unit = {
        onNavigate(page.parent ?: SettingsPage.MAIN)
    }
    Crossfade(
        targetState = page,
        animationSpec = tween(durationMillis = 160),
        label = "settings_page",
        modifier = modifier.fillMaxWidth(),
    ) { current ->
        when (current) {
            SettingsPage.MAIN -> SettingsHub(
                settings = settings,
                buildInfo = buildInfo,
                onNavigate = onNavigate,
                onBackToHome = onBackToHome,
            )

            SettingsPage.APPEARANCE -> AppearanceSettingsScreen(
                selectedTheme = settings.themeId,
                onThemeChange = onThemeChange,
                onBack = backToParent,
            )

            SettingsPage.WORKOUT -> WorkoutSettingsScreen(
                autoAdvanceEnabled = settings.autoAdvancePeriodWorkouts,
                delaySeconds = settings.autoAdvanceDelaySeconds.coerceIn(5, 30),
                onAutoAdvanceChange = onAutoAdvanceChange,
                onDelaySecondsChange = onAutoAdvanceDelayChange,
                onBack = backToParent,
            )

            SettingsPage.SOUND -> SoundSettingsScreen(
                soundEnabled = settings.soundEnabled,
                soundPack = settings.soundPack,
                signalVolume = settings.signalVolume,
                metronomeEnabled = settings.metronomeEnabled,
                metronomeTickStyle = settings.metronomeTickStyle,
                metronomeVolume = settings.metronomeVolume,
                duckOtherApps = settings.duckOtherApps,
                isPreviewBlocked = snapshot.isRunningOrPreparing,
                onSoundEnabledChange = onSoundEnabledChange,
                onSignalVolumeChange = onSignalVolumeChange,
                onMetronomeEnabledChange = onMetronomeEnabledChange,
                onMetronomeTickStyleChange = onMetronomeTickStyleChange,
                onMetronomeVolumeChange = onMetronomeVolumeChange,
                onDuckOtherAppsChange = onDuckOtherAppsChange,
                onPlaySample = onPlaySample,
                onOpenSoundProfile = { onNavigate(SettingsPage.SOUND_PROFILE) },
                onOpenSoundCheck = { onNavigate(SettingsPage.SOUND_CHECK) },
                onBack = backToParent,
            )

            SettingsPage.SOUND_PROFILE -> SoundProfileScreen(
                selectedPack = settings.soundPack,
                isPreviewBlocked = snapshot.isRunningOrPreparing,
                onSelectPack = onSoundPackChange,
                onPlaySample = onPlaySample,
                onStopSamplePreview = onStopSamplePreview,
                onBack = backToParent,
            )

            SettingsPage.SOUND_CHECK -> SoundCheckScreen(
                isPreviewBlocked = snapshot.isRunningOrPreparing,
                onPlaySample = onPlaySample,
                onStopSamplePreview = onStopSamplePreview,
                onBack = backToParent,
            )

            SettingsPage.VIBRATION -> VibrationSettingsScreen(
                phaseVibrationEnabled = settings.vibrationEnabled,
                transitionVibrationEnabled = settings.transitionVibrationEnabled,
                onPhaseVibrationChange = onVibrationEnabledChange,
                onTransitionVibrationChange = onTransitionVibrationEnabledChange,
                onTestVibration = onTestVibration,
                onBack = backToParent,
            )

            SettingsPage.REMINDERS -> ReminderSettingsScreen(
                onBack = backToParent,
            )

            SettingsPage.BACKUP -> BackupSettingsScreen(
                snapshot = snapshot,
                pendingRestorePreview = pendingRestorePreview,
                backupOperationBanner = backupOperationBanner,
                backupErrorMessage = backupErrorMessage,
                onCreateBackupUri = onCreateBackupUri,
                onInspectBackupUri = onInspectBackupUri,
                onConfirmRestore = onConfirmRestore,
                onCancelRestore = onCancelRestore,
                onDismissBackupBanners = onDismissBackupBanners,
                onBack = backToParent,
            )

            SettingsPage.PRIVACY -> PrivacySettingsScreen(
                onBack = backToParent,
            )

            SettingsPage.WEAR -> WearSettingsScreen(
                onBack = backToParent,
            )

            SettingsPage.ABOUT -> AboutScreen(
                buildInfo = buildInfo,
                onOpenPrivacy = { onNavigate(SettingsPage.PRIVACY) },
                onOpenDiagnostics = onOpenDiagnostics,
                onBack = backToParent,
            )
        }
    }
}

@Composable
private fun SettingsHub(
    settings: BenchSignalSettings,
    buildInfo: AppBuildInfo,
    onNavigate: (SettingsPage) -> Unit,
    onBackToHome: () -> Unit,
) {
    val context = LocalContext.current
    val reminderActive = remember(context) {
        OporaReminder.enabled(context) && OporaReminder.notificationsAllowed(context)
    }
    val vibrationActive = settings.vibrationEnabled || settings.transitionVibrationEnabled

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Настройки",
            onBack = onBackToHome,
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
        }

        SettingsGroup(title = "Уведомления") {
            SettingsRow(
                icon = Icons.Default.Notifications,
                title = "Напоминания",
                value = if (reminderActive) "20:00" else "Выкл",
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
            text = "Все изменения применяются сразу и сохраняются на устройстве. Настройки не сбрасываются при обновлении приложения.",
            modifier = Modifier.testTag("settings_persistence_note"),
        )
    }
}
