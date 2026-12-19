package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private val AUTO_ADVANCE_DELAY_OPTIONS = listOf(5, 10, 12, 15, 20, 30)
private val PREPARATION_DURATION_OPTIONS = listOf(3, 5, 10, 15)

@Composable
internal fun WorkoutSettingsScreen(
    autoAdvanceEnabled: Boolean,
    delaySeconds: Int,
    preparationDurationSeconds: Int = 3,
    showCountdown: Boolean = true,
    keepScreenOn: Boolean = false,
    showBreathHints: Boolean = true,
    showNextPhase: Boolean = true,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onDelaySecondsChange: (Int) -> Unit,
    onPreparationDurationChange: (Int) -> Unit = {},
    onShowCountdownChange: (Boolean) -> Unit = {},
    onKeepScreenOnChange: (Boolean) -> Unit = {},
    onShowBreathHintsChange: (Boolean) -> Unit = {},
    onShowNextPhaseChange: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDelayDialog by rememberSaveable { mutableStateOf(false) }
    var showPreparationDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("workout_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Параметры тренировок",
            onBack = onBack,
        )

        SettingsGroup(title = "Серии упражнений") {
            SettingsSwitchRow(
                icon = Icons.Default.PlayArrow,
                title = "Автоматический переход",
                summary = "Запускать следующее упражнение серии автоматически",
                checked = autoAdvanceEnabled,
                onCheckedChange = onAutoAdvanceChange,
                testTag = "switch_auto_advance_period_workouts",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Timer,
                title = "Перерыв между упражнениями",
                summary = "Пауза перед следующим упражнением серии",
                value = "$delaySeconds с",
                onClick = { showDelayDialog = true },
                testTag = "settings_row_auto_advance_delay",
            )
        }

        SettingsNote(
            text = "Автопереход действует только на серию, запущенную кнопкой «Начать серию». Одиночная тренировка остаётся ручной.",
        )

        SettingsGroup(title = "Подготовка к старту") {
            SettingsRow(
                icon = Icons.Default.Timer,
                title = "Длительность подготовки",
                summary = "Применяется к следующему запуску; текущая фаза не меняется",
                value = "$preparationDurationSeconds с",
                onClick = { showPreparationDialog = true },
                testTag = "settings_row_preparation_duration",
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = "Показывать обратный отсчёт",
                summary = "Секунды на кольце таймера; время подготовки от этого не меняется",
                checked = showCountdown,
                onCheckedChange = onShowCountdownChange,
                testTag = "switch_show_countdown",
            )
        }

        SettingsGroup(title = "Во время тренировки") {
            SettingsSwitchRow(
                title = "Не выключать экран",
                summary = "Удерживать экран включённым только во время активной фазы",
                checked = keepScreenOn,
                onCheckedChange = onKeepScreenOnChange,
                testTag = "switch_keep_screen_on",
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = "Подсказки дыхания",
                summary = "Короткие фразы в центре кольца",
                checked = showBreathHints,
                onCheckedChange = onShowBreathHintsChange,
                testTag = "switch_show_breath_hints",
            )
            SettingsDivider()
            SettingsSwitchRow(
                title = "Показывать следующую фазу",
                summary = "Строка «Далее» под кольцом",
                checked = showNextPhase,
                onCheckedChange = onShowNextPhaseChange,
                testTag = "switch_show_next_phase",
            )
        }

        SettingsGroup(title = "Завершение") {
            SettingsRow(
                icon = Icons.Default.CheckCircle,
                title = "Подтверждать досрочный выход",
                summary = "Всегда включено: случайное завершение требует подтверждения.",
                value = "Всегда",
                showChevron = false,
                testTag = "workout_early_exit_info",
            )
        }

        SettingsNote(
            text = "Изменение подготовки, подсказок и удержания экрана не прерывает уже начатую фазу.",
            modifier = Modifier.testTag("workout_settings_summary"),
        )
    }

    if (showDelayDialog) {
        SettingsChoiceDialog(
            title = "Перерыв между упражнениями",
            options = AUTO_ADVANCE_DELAY_OPTIONS.map { sec ->
                SettingsChoice(id = sec.toString(), title = "$sec секунд")
            },
            selectedId = delaySeconds.toString(),
            onSelect = { id -> id.toIntOrNull()?.let(onDelaySecondsChange) },
            onDismiss = { showDelayDialog = false },
            optionTestTag = { id -> "btn_auto_advance_delay_$id" },
            testTag = "auto_advance_delay_dialog",
        )
    }

    if (showPreparationDialog) {
        SettingsChoiceDialog(
            title = "Длительность подготовки",
            options = PREPARATION_DURATION_OPTIONS.map { sec ->
                SettingsChoice(
                    id = sec.toString(),
                    title = "$sec секунд",
                    summary = if (sec == 3) "Стандартная подготовка" else "Больше времени настроиться",
                )
            },
            selectedId = preparationDurationSeconds.toString(),
            onSelect = { id -> id.toIntOrNull()?.let(onPreparationDurationChange) },
            onDismiss = { showPreparationDialog = false },
            optionTestTag = { id -> "btn_preparation_duration_$id" },
            testTag = "preparation_duration_dialog",
        )
    }
}
