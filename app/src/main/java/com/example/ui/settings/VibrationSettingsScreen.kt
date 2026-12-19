package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.SignalType
import com.example.domain.VibrationEvent
import com.example.domain.VibrationProfile

private val CUSTOM_PULSE_OPTIONS = listOf(1, 2, 3, 4)
private val CUSTOM_DURATION_OPTIONS = listOf(40, 60, 80, 100, 140, 180, 200)
private val CUSTOM_GAP_OPTIONS = listOf(40, 60, 80, 100)
private val CUSTOM_AMPLITUDE_OPTIONS = listOf(30, 45, 60, 75, 90, 100)

@Composable
internal fun VibrationSettingsScreen(
    masterEnabled: Boolean = true,
    profile: VibrationProfile = VibrationProfile.STANDARD,
    eventStates: Map<VibrationEvent, Boolean> = VibrationEvent.entries.associateWith { true },
    customPulses: Int = 2,
    customPulseMs: Int = 100,
    customGapMs: Int = 60,
    customAmplitudePercent: Int = 65,
    isSessionActive: Boolean = false,
    onMasterChange: (Boolean) -> Unit = {},
    onProfileChange: (VibrationProfile) -> Unit = {},
    onEventChange: (VibrationEvent, Boolean) -> Unit = { _, _ -> },
    onCustomChange: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onTestVibration: (SignalType) -> Unit = {},
    onTestSequence: () -> Unit = {},
    onStopPreview: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedEvent by rememberSaveable { mutableStateOf(VibrationEvent.CONTRACTION) }
    var showProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showEventDialog by rememberSaveable { mutableStateOf(false) }
    var showPulsesDialog by rememberSaveable { mutableStateOf(false) }
    var showDurationDialog by rememberSaveable { mutableStateOf(false) }
    var showGapDialog by rememberSaveable { mutableStateOf(false) }
    var showAmplitudeDialog by rememberSaveable { mutableStateOf(false) }

    val selectedEnabled = eventStates[selectedEvent] ?: true
    val anyEventEnabled = VibrationEvent.entries.any { eventStates[it] ?: true }
    val canTestSelected = masterEnabled && !isSessionActive && selectedEnabled
    val canTestSequence = masterEnabled && !isSessionActive && anyEventEnabled

    StopSampleOnLeave(onStopPreview)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vibration_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Вибрация",
            onBack = onBack,
        )

        SettingsGroup(title = "Вибрация тренировок") {
            SettingsSwitchRow(
                icon = Icons.Default.Vibration,
                title = "Общий переключатель",
                summary = "Отключает все вибрационные сигналы тренировки",
                checked = masterEnabled,
                onCheckedChange = onMasterChange,
                testTag = "switch_vibration_master_enabled",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Vibration,
                title = "Профиль вибрации",
                summary = "Мягкая, стандартная, выраженная или индивидуальная",
                value = profile.titleRu,
                onClick = { showProfileDialog = true },
                testTag = "settings_row_vibration_profile",
            )
        }

        SettingsGroup(title = "События") {
            VibrationEvent.entries.forEachIndexed { index, event ->
                SettingsSwitchRow(
                    title = event.titleRu,
                    checked = eventStates[event] ?: true,
                    onCheckedChange = { enabled -> onEventChange(event, enabled) },
                    testTag = "switch_vibration_event_${event.id}",
                )
                if (index != VibrationEvent.entries.lastIndex) SettingsDivider()
            }
        }

        if (profile == VibrationProfile.CUSTOM) {
            SettingsGroup(title = "Индивидуальный профиль") {
                SettingsRow(
                    icon = Icons.Default.Vibration,
                    title = "Количество импульсов",
                    value = "$customPulses",
                    onClick = { showPulsesDialog = true },
                    testTag = "settings_row_vibration_custom_pulses",
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.Vibration,
                    title = "Длительность импульса",
                    value = "$customPulseMs мс",
                    onClick = { showDurationDialog = true },
                    testTag = "settings_row_vibration_custom_duration",
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.Vibration,
                    title = "Интервал между импульсами",
                    value = "$customGapMs мс",
                    onClick = { showGapDialog = true },
                    testTag = "settings_row_vibration_custom_gap",
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.Vibration,
                    title = "Амплитуда",
                    summary = "На устройствах без управления амплитудой используется фиксированная сила",
                    value = "$customAmplitudePercent%",
                    onClick = { showAmplitudeDialog = true },
                    testTag = "settings_row_vibration_custom_amplitude",
                )
            }
        }

        SettingsGroup(title = "Проверка") {
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Событие для проверки",
                value = selectedEvent.titleRu,
                onClick = { showEventDialog = true },
                testTag = "settings_row_vibration_test_event",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Проверить выбранное событие",
                summary = when {
                    isSessionActive -> "Недоступно во время активной или приостановленной тренировки"
                    !masterEnabled -> "Сначала включите вибрацию"
                    !selectedEnabled -> "Выбранное событие выключено"
                    else -> "Короткий рисунок «${selectedEvent.titleRu}»"
                },
                onClick = { onTestVibration(selectedEvent.signal) },
                enabled = canTestSelected,
                showChevron = false,
                testTag = "btn_test_vibration",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Проверить всю последовательность",
                summary = if (isSessionActive) {
                    "Недоступно во время тренировки"
                } else {
                    "Подготовка → сжатие → расслабление → переход → завершение"
                },
                onClick = onTestSequence,
                enabled = canTestSequence,
                showChevron = false,
                testTag = "btn_test_vibration_sequence",
            )
        }

        SettingsNote(
            text = when {
                isSessionActive -> "Проверка вибрации заблокирована, пока идёт или стоит на паузе тренировка."
                !masterEnabled -> "Вибрация тренировок выключена."
                else -> "Вибрация зависит от системных настроек и устройства: в беззвучном режиме и «Не беспокоить» она может не срабатывать."
            },
            modifier = Modifier.testTag("vibration_preview_note"),
        )
    }

    if (showProfileDialog) {
        SettingsChoiceDialog(
            title = "Профиль вибрации",
            options = VibrationProfile.entries.map { SettingsChoice(id = it.id, title = it.titleRu) },
            selectedId = profile.id,
            onSelect = { id -> onProfileChange(VibrationProfile.fromId(id)) },
            onDismiss = { showProfileDialog = false },
            optionTestTag = { id -> "vibration_profile_$id" },
            testTag = "vibration_profile_dialog",
        )
    }
    if (showEventDialog) {
        SettingsChoiceDialog(
            title = "Событие для проверки",
            options = VibrationEvent.entries.map { SettingsChoice(id = it.id, title = it.titleRu) },
            selectedId = selectedEvent.id,
            onSelect = { id -> VibrationEvent.fromId(id)?.let { selectedEvent = it } },
            onDismiss = { showEventDialog = false },
            optionTestTag = { id -> "vibration_test_event_$id" },
            testTag = "vibration_test_event_dialog",
        )
    }
    if (showPulsesDialog) {
        SettingsChoiceDialog(
            title = "Количество импульсов",
            options = CUSTOM_PULSE_OPTIONS.map { SettingsChoice(it.toString(), "$it") },
            selectedId = customPulses.toString(),
            onSelect = { id -> onCustomChange(id.toInt(), customPulseMs, customGapMs, customAmplitudePercent) },
            onDismiss = { showPulsesDialog = false },
            optionTestTag = { id -> "vibration_custom_pulses_$id" },
            testTag = "vibration_custom_pulses_dialog",
        )
    }
    if (showDurationDialog) {
        SettingsChoiceDialog(
            title = "Длительность импульса",
            options = CUSTOM_DURATION_OPTIONS.map { SettingsChoice(it.toString(), "$it мс") },
            selectedId = customPulseMs.toString(),
            onSelect = { id -> onCustomChange(customPulses, id.toInt(), customGapMs, customAmplitudePercent) },
            onDismiss = { showDurationDialog = false },
            optionTestTag = { id -> "vibration_custom_duration_$id" },
            testTag = "vibration_custom_duration_dialog",
        )
    }
    if (showGapDialog) {
        SettingsChoiceDialog(
            title = "Интервал между импульсами",
            options = CUSTOM_GAP_OPTIONS.map { SettingsChoice(it.toString(), "$it мс") },
            selectedId = customGapMs.toString(),
            onSelect = { id -> onCustomChange(customPulses, customPulseMs, id.toInt(), customAmplitudePercent) },
            onDismiss = { showGapDialog = false },
            optionTestTag = { id -> "vibration_custom_gap_$id" },
            testTag = "vibration_custom_gap_dialog",
        )
    }
    if (showAmplitudeDialog) {
        SettingsChoiceDialog(
            title = "Амплитуда",
            options = CUSTOM_AMPLITUDE_OPTIONS.map { SettingsChoice(it.toString(), "$it%") },
            selectedId = customAmplitudePercent.toString(),
            onSelect = { id -> onCustomChange(customPulses, customPulseMs, customGapMs, id.toInt()) },
            onDismiss = { showAmplitudeDialog = false },
            optionTestTag = { id -> "vibration_custom_amplitude_$id" },
            testTag = "vibration_custom_amplitude_dialog",
        )
    }
}
