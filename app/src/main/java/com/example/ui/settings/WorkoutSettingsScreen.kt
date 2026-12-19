package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVelarisPalette

private val AUTO_ADVANCE_DELAY_OPTIONS = listOf(5, 10, 12, 15, 20, 30)

@Composable
internal fun WorkoutSettingsScreen(
    autoAdvanceEnabled: Boolean,
    delaySeconds: Int,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onDelaySecondsChange: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    var showDelayDialog by rememberSaveable { mutableStateOf(false) }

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
            text = "Автоматический переход действует только на серию, запущенную кнопкой «Начать серию». Одиночные тренировки и ручной запуск следующих упражнений остаются под вашим контролем.",
        )

        SettingsGroup(title = "Карманный режим") {
            SettingsRow(
                icon = Icons.Default.Info,
                title = "Тренировка без взгляда на экран",
                summary = "Звук и вибрация подсказывают фазы, а серия сама переходит к следующему упражнению. Телефон можно держать в кармане.",
                showChevron = false,
                testTag = "workout_pocket_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Задержка перед стартом",
                value = "$delaySeconds с",
                summary = "Столько же, сколько в разделе выше",
                showChevron = false,
                testTag = "workout_pocket_delay_summary",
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

        Text(
            text = if (autoAdvanceEnabled) {
                "Сейчас: следующее упражнение серии запускается через $delaySeconds с после завершения текущего."
            } else {
                "Сейчас: следующее упражнение серии запускается вручную."
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workout_settings_summary"),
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
}
