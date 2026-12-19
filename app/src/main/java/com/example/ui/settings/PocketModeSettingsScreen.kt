package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.SignalType
import com.example.ui.theme.LocalVelarisPalette

@Composable
internal fun PocketModeSettingsScreen(
    pocketModeEnabled: Boolean,
    autoAdvanceEnabled: Boolean,
    delaySeconds: Int,
    soundActive: Boolean,
    vibrationActive: Boolean,
    keepScreenOn: Boolean,
    isSessionActive: Boolean,
    onPocketModeChange: (Boolean) -> Unit,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onOpenSound: () -> Unit,
    onOpenVibration: () -> Unit,
    onOpenWorkoutSettings: () -> Unit,
    onOpenSoundCheck: () -> Unit,
    onTestVibration: (SignalType) -> Unit,
    onTestSequence: () -> Unit,
    onStopPreview: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val behaviorText = if (autoAdvanceEnabled) {
        "В серии звук и вибрация подсказывают фазы, а следующее упражнение запустится автоматически через $delaySeconds с."
    } else {
        "В серии звук и вибрация подсказывают фазы. Автопереход выключен: следующее упражнение запускается вручную."
    }
    val anyVibrationTestable = vibrationActive && !isSessionActive

    StopSampleOnLeave(onStopPreview)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pocket_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Карманный режим",
            onBack = onBack,
        )

        SettingsGroup(title = "Режим") {
            SettingsSwitchRow(
                icon = Icons.Default.PlayArrow,
                title = "Карманный режим",
                summary = if (pocketModeEnabled) {
                    "Управление на экране тренировки защищено удержанием кнопки"
                } else {
                    "Выключен — обычное управление тренировкой"
                },
                checked = pocketModeEnabled,
                onCheckedChange = onPocketModeChange,
                testTag = "switch_pocket_mode_enabled",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Info,
                title = "Как это работает",
                summary = behaviorText,
                showChevron = false,
                testTag = "pocket_mode_behavior_note",
            )
        }

        if (!soundActive && !vibrationActive) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.warningAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pocket_no_cues_warning"),
            ) {
                Text(
                    text = "Звук и вибрация тренировки выключены — сигналы в кармане не сработают. Включите хотя бы один канал.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.warningAccent,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        SettingsGroup(title = "Быстрый доступ") {
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Звук",
                value = if (soundActive) "Включён" else "Выключен",
                onClick = onOpenSound,
                testTag = "pocket_open_sound",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Vibration,
                title = "Вибрация",
                value = if (vibrationActive) "Включена" else "Выключена",
                onClick = onOpenVibration,
                testTag = "pocket_open_vibration",
            )
        }

        SettingsGroup(title = "Серия упражнений") {
            SettingsSwitchRow(
                icon = Icons.Default.Timer,
                title = "Автоматический переход",
                summary = "Только внутри запущенной серии; одиночная тренировка остаётся ручной",
                checked = autoAdvanceEnabled,
                onCheckedChange = onAutoAdvanceChange,
                testTag = "switch_pocket_auto_advance",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Timer,
                title = "Перерыв между упражнениями",
                summary = "Общая настройка с параметрами тренировок",
                value = "$delaySeconds с",
                onClick = onOpenWorkoutSettings,
                testTag = "pocket_auto_advance_delay",
            )
            if (!autoAdvanceEnabled) {
                SettingsNote(
                    text = "Автопереход выключен: следующее упражнение серии не запустится само, даже в карманном режиме.",
                    modifier = Modifier.testTag("pocket_auto_advance_off_note"),
                )
            }
        }

        SettingsGroup(title = "Экран и защита") {
            SettingsRow(
                icon = Icons.Default.Info,
                title = "Удержание экрана",
                summary = "Экран можно выключить вручную: таймер и сигналы продолжат работу в фоновой службе",
                value = if (keepScreenOn) "Не гаснет" else "Можно выключить",
                onClick = onOpenWorkoutSettings,
                testTag = "pocket_screen_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Vibration,
                title = "Защита от случайных нажатий",
                summary = "На экране тренировки управление скрыто до удержания кнопки разблокировки. Пауза и экстренная остановка доступны из уведомления.",
                showChevron = false,
                testTag = "pocket_lock_info",
            )
        }

        SettingsGroup(title = "Проверка сигналов") {
            SettingsRow(
                icon = Icons.Default.Vibration,
                title = "Проверить выбранное событие вибрации",
                summary = when {
                    isSessionActive -> "Недоступно во время активной или приостановленной тренировки"
                    !vibrationActive -> "Сначала включите вибрацию"
                    else -> "Короткий рисунок события"
                },
                onClick = { onTestVibration(SignalType.CONTRACTION) },
                enabled = anyVibrationTestable,
                showChevron = false,
                testTag = "btn_pocket_test_vibration",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Vibration,
                title = "Проверить всю последовательность",
                summary = if (isSessionActive) "Недоступно во время тренировки" else "Подготовка → сжатие → расслабление → переход → завершение",
                onClick = onTestSequence,
                enabled = anyVibrationTestable,
                showChevron = false,
                testTag = "btn_pocket_test_sequence",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Проверить звуковые сигналы",
                summary = "Открыть проверку команд и метронома",
                onClick = onOpenSoundCheck,
                testTag = "pocket_open_sound_check",
            )
        }

        if (isSessionActive) {
            SettingsNote(text = "Проверка вибрации заблокирована во время активной или приостановленной тренировки.")
        }
    }
}
