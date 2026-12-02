package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailySlotWithCompletion
import com.example.data.FreeIntervalTemplateEntity
import com.example.domain.PlanGroup
import com.example.ui.theme.LocalVelarisPalette

@Composable
internal fun StatusPillBadge(
    text: String,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = 0.16f),
        modifier = Modifier.border(
            1.dp,
            accentColor.copy(alpha = 0.45f),
            RoundedCornerShape(999.dp)
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun WorkoutMetricMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface.copy(alpha = 0.82f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ExerciseFormulaSummaryCard(
    formulaText: String,
    setsCount: Int,
    contractionSec: Int,
    relaxationSec: Int,
    totalDurationSec: Int,
    totalHoldSec: Int,
    restBetweenSetsSec: Int
) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.primaryAccent.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Формула упражнения",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = formulaText,
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.primaryAccent,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WorkoutMetricMiniTile(
                    label = "Подходы",
                    value = "$setsCount",
                    accent = palette.primaryAccent,
                    modifier = Modifier.weight(0.8f)
                )
                WorkoutMetricMiniTile(
                    label = "Сжатие",
                    value = "${contractionSec} с",
                    accent = palette.primaryAccent,
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetricMiniTile(
                    label = "Отдых",
                    value = "${relaxationSec} с",
                    accent = palette.secondaryAccent,
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetricMiniTile(
                    label = "Время",
                    value = formatSecondsMinSec(totalDurationSec),
                    accent = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Суммарное время сжатия: $totalHoldSec сек." +
                    if (setsCount > 1) " (отдых между подходами: ${restBetweenSetsSec} с)" else "",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }
    }
}

@Composable
internal fun ExerciseParameterStepperSection(
    titleRu: String,
    inputLabelRu: String,
    valueText: String,
    onValueChange: (String) -> Unit,
    deltas: List<Int>,
    onAdjust: (Int) -> Unit,
    inputTestTag: String,
    buttonTagPrefix: String
) {
    val palette = LocalVelarisPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = titleRu,
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = valueText,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            label = { Text(inputLabelRu) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(inputTestTag)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            deltas.forEach { delta ->
                val label = if (delta > 0) "+$delta" else "$delta"
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surface,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .border(
                            1.dp,
                            if (delta > 0) palette.primaryAccent.copy(alpha = 0.45f) else palette.outline.copy(alpha = 0.35f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onAdjust(delta) }
                        .testTag("${buttonTagPrefix}_$label")
                ) {
                    Box(
                        modifier = Modifier.heightIn(min = 38.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (delta > 0) palette.primaryAccent else palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/**
 * Диалог настроек обязательного упражнения (открывается при нажатии на название/карточку упражнения).
 */
@Composable
internal fun MandatoryExerciseSettingsDialog(
    item: DailySlotWithCompletion,
    isSessionLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        newContractionMs: Long,
        newRelaxationMs: Long,
        newRepetitions: Int,
        newSetsCount: Int,
        newRestBetweenSetsMs: Long,
        scope: com.example.data.MandatoryRepetitionsSaveScope
    ) -> Unit,
    onStartNow: (
        newContractionMs: Long,
        newRelaxationMs: Long,
        newRepetitions: Int,
        newSetsCount: Int,
        newRestBetweenSetsMs: Long
    ) -> Unit
) {
    val palette = LocalVelarisPalette.current
    val slot = item.slot
    val group = PlanGroup.fromCode(slot.groupCode)
    val initialCSec = (slot.contractionMs / 1000L).toInt().coerceIn(1, 120)
    val initialRSec = (slot.relaxationMs / 1000L).toInt().coerceIn(1, 120)
    val initialSets = slot.setsCount.coerceIn(1, 20)
    val initialRestSetsSec = (slot.restBetweenSetsMs / 1000L).toInt().coerceIn(0, 180)

    var setsText by rememberSaveable(slot.id, initialSets) {
        mutableStateOf(initialSets.toString())
    }
    var restSetsText by rememberSaveable(slot.id, initialRestSetsSec) {
        mutableStateOf(initialRestSetsSec.toString())
    }
    var repsText by rememberSaveable(slot.id, slot.repetitions) {
        mutableStateOf(slot.repetitions.toString())
    }
    var contractionText by rememberSaveable(slot.id, initialCSec) {
        mutableStateOf(initialCSec.toString())
    }
    var relaxationText by rememberSaveable(slot.id, initialRSec) {
        mutableStateOf(initialRSec.toString())
    }

    val parsedSets = setsText.toIntOrNull()?.coerceIn(1, 20) ?: initialSets
    val parsedRestSetsSec = restSetsText.toIntOrNull()?.coerceIn(0, 180) ?: initialRestSetsSec
    val parsedReps = repsText.toIntOrNull()?.coerceIn(1, 500) ?: slot.repetitions
    val parsedCSec = contractionText.toIntOrNull()?.coerceIn(1, 120) ?: initialCSec
    val parsedRSec = relaxationText.toIntOrNull()?.coerceIn(1, 120) ?: initialRSec

    val singleSetSec = (parsedCSec + parsedRSec) * parsedReps
    val interSetRestTotalSec = (parsedSets - 1).coerceAtLeast(0) * parsedRestSetsSec
    val totalDurationSec = singleSetSec * parsedSets + interSetRestTotalSec
    val totalHoldSec = parsedCSec * parsedReps * parsedSets
    val formulaText = if (parsedSets > 1) {
        "$parsedSets подх. × $parsedReps × (${parsedCSec}с / ${parsedRSec}с)"
    } else {
        "$parsedReps × (${parsedCSec}с / ${parsedRSec}с)"
    }

    var showSaveScopeStep by rememberSaveable(slot.id) { mutableStateOf(false) }
    var selectedScope by rememberSaveable(slot.id) {
        mutableStateOf(com.example.data.MandatoryRepetitionsSaveScope.TODAY_ALL_PERIODS)
    }

    fun adjustSets(delta: Int) {
        setsText = (parsedSets + delta).coerceIn(1, 20).toString()
    }
    fun adjustRestSets(delta: Int) {
        restSetsText = (parsedRestSetsSec + delta).coerceIn(0, 180).toString()
    }
    fun adjustReps(delta: Int) {
        repsText = (parsedReps + delta).coerceIn(1, 500).toString()
    }
    fun adjustContraction(delta: Int) {
        contractionText = (parsedCSec + delta).coerceIn(1, 120).toString()
    }
    fun adjustRelaxation(delta: Int) {
        relaxationText = (parsedRSec + delta).coerceIn(1, 120).toString()
    }

    androidx.activity.compose.BackHandler {
        if (showSaveScopeStep) {
            showSaveScopeStep = false
        } else {
            onDismiss()
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, palette.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .testTag("mandatory_exercise_settings_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (showSaveScopeStep) "Как сохранить изменения?" else slot.titleRu,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${group.titleRu} · ${resolveWorkoutSubtitleRu(slot)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondaryAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!showSaveScopeStep) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExerciseFormulaSummaryCard(
                        formulaText = formulaText,
                        setsCount = parsedSets,
                        contractionSec = parsedCSec,
                        relaxationSec = parsedRSec,
                        totalDurationSec = totalDurationSec,
                        totalHoldSec = totalHoldSec,
                        restBetweenSetsSec = parsedRestSetsSec
                    )

                    ExerciseParameterStepperSection(
                        titleRu = "Количество подходов:",
                        inputLabelRu = "Подходов (1–20)",
                        valueText = setsText,
                        onValueChange = { raw -> setsText = raw.filter { it.isDigit() }.take(2) },
                        deltas = listOf(-5, -1, 1, 5),
                        onAdjust = ::adjustSets,
                        inputTestTag = "input_mandatory_sets",
                        buttonTagPrefix = "btn_adjust_sets"
                    )

                    if (parsedSets > 1) {
                        ExerciseParameterStepperSection(
                            titleRu = "Отдых между подходами (сек):",
                            inputLabelRu = "Отдых между подходами (0–180 с)",
                            valueText = restSetsText,
                            onValueChange = { raw -> restSetsText = raw.filter { it.isDigit() }.take(3) },
                            deltas = listOf(-10, -5, 5, 10),
                            onAdjust = ::adjustRestSets,
                            inputTestTag = "input_mandatory_rest_between_sets",
                            buttonTagPrefix = "btn_adjust_rest_sets"
                        )
                    }

                    ExerciseParameterStepperSection(
                        titleRu = "Количество повторов (сжиманий) в подходе:",
                        inputLabelRu = "Повторов (1–500)",
                        valueText = repsText,
                        onValueChange = { raw -> repsText = raw.filter { it.isDigit() }.take(3) },
                        deltas = listOf(-10, -5, -1, 1, 5, 10),
                        onAdjust = ::adjustReps,
                        inputTestTag = "input_mandatory_repetitions",
                        buttonTagPrefix = "btn_adjust_reps"
                    )

                    ExerciseParameterStepperSection(
                        titleRu = "Время сжатия / удержания (сек):",
                        inputLabelRu = "Сжатие (1–120 с)",
                        valueText = contractionText,
                        onValueChange = { raw -> contractionText = raw.filter { it.isDigit() }.take(3) },
                        deltas = listOf(-5, -1, 1, 5),
                        onAdjust = ::adjustContraction,
                        inputTestTag = "input_mandatory_contraction",
                        buttonTagPrefix = "btn_adjust_contraction"
                    )

                    ExerciseParameterStepperSection(
                        titleRu = "Время отдыха / расслабления (сек):",
                        inputLabelRu = "Отдых (1–120 с)",
                        valueText = relaxationText,
                        onValueChange = { raw -> relaxationText = raw.filter { it.isDigit() }.take(3) },
                        deltas = listOf(-5, -1, 1, 5),
                        onAdjust = ::adjustRelaxation,
                        inputTestTag = "input_mandatory_relaxation",
                        buttonTagPrefix = "btn_adjust_relaxation"
                    )

                    if (!item.isCompleted && !isSessionLocked) {
                        OutlinedButton(
                            onClick = {
                                onStartNow(
                                    parsedCSec * 1000L,
                                    parsedRSec * 1000L,
                                    parsedReps,
                                    parsedSets,
                                    parsedRestSetsSec * 1000L
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .testTag("btn_dialog_start_workout_now")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Запустить упражнение сейчас",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Новые параметры: $formulaText (${formatSecondsMinSec(totalDurationSec)}). Выберите, куда применить настройку для «${slot.titleRu}»:",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )

                    com.example.data.MandatoryRepetitionsSaveScope.entries.forEach { scopeOption ->
                        val isChosen = selectedScope == scopeOption
                        val optionTitle = when (scopeOption) {
                            com.example.data.MandatoryRepetitionsSaveScope.TODAY_THIS_PERIOD ->
                                "На сегодня: только «${group.titleRu}»"
                            com.example.data.MandatoryRepetitionsSaveScope.TODAY_ALL_PERIODS ->
                                "На сегодня: Утро, Обед и Вечер"
                            com.example.data.MandatoryRepetitionsSaveScope.PERMANENT_THIS_PERIOD ->
                                "Постоянно: только для периода «${group.titleRu}»"
                            com.example.data.MandatoryRepetitionsSaveScope.PERMANENT_ALL_PERIODS ->
                                "Постоянно: Утро, Обед и Вечер (каждый день)"
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isChosen) palette.primaryAccent.copy(alpha = 0.16f) else palette.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isChosen) 1.5.dp else 1.dp,
                                    color = if (isChosen) palette.primaryAccent else palette.outline.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedScope = scopeOption }
                                .testTag("save_scope_option_${scopeOption.name}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = optionTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isChosen) palette.primaryAccent else palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = scopeOption.subtitleRu,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSaveScopeStep) {
                    TextButton(
                        onClick = { showSaveScopeStep = false },
                        modifier = Modifier.testTag("btn_back_to_reps_editor")
                    ) {
                        Text("Назад", color = palette.textSecondary)
                    }
                } else {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_cancel_reps_editor")
                    ) {
                        Text("Закрыть", color = palette.textSecondary)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (!showSaveScopeStep) {
                    Button(
                        onClick = { showSaveScopeStep = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier.testTag("btn_proceed_to_save_scope")
                    ) {
                        Text("Сохранить…", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            onSave(
                                parsedCSec * 1000L,
                                parsedRSec * 1000L,
                                parsedReps,
                                parsedSets,
                                parsedRestSetsSec * 1000L,
                                selectedScope
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.successAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier.testTag("btn_confirm_save_repetitions")
                    ) {
                        Text("Применить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Три дополнительных упражнения («Быстрые сокращения», «Силовые сокращения», «Длительные удержания»).
 */
@Composable
internal fun ExtraWorkoutsSection(
    locked: Boolean,
    completedExtraPresetIds: Set<Int> = emptySet(),
    customExtraPresetCycles: Map<Int, Int> = emptyMap(),
    customExtraPresetConfigs: Map<Int, com.example.data.ExtraPresetConfig> = emptyMap(),
    onUpdateExtraPresetCycles: (slotIndex: Int, newRepetitions: Int) -> Unit = { _, _ -> },
    onUpdateExtraPresetConfig: (com.example.data.ExtraPresetConfig) -> Unit = {},
    onStartWithSets: ((FreeIntervalTemplateEntity, Int, Long) -> Unit)? = null,
    onStart: (FreeIntervalTemplateEntity) -> Unit
) {
    val palette = LocalVelarisPalette.current
    var localCustomCycles by remember(customExtraPresetCycles) {
        mutableStateOf(customExtraPresetCycles)
    }
    var localCustomConfigs by remember(customExtraPresetConfigs) {
        mutableStateOf(customExtraPresetConfigs)
    }
    var editingExtraSlotIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    val resolvedTemplates = remember(localCustomCycles, localCustomConfigs) {
        com.example.data.ExtraWorkoutPresets.resolveAllWithConfigs(
            customCycles = localCustomCycles,
            customConfigs = localCustomConfigs
        )
    }
    val editingTemplate = remember(editingExtraSlotIndex, resolvedTemplates) {
        editingExtraSlotIndex?.let { slotIdx ->
            resolvedTemplates.firstOrNull { it.slotIndex == slotIdx }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (editingTemplate != null) {
            val isCompletedInTriad = editingTemplate.slotIndex in completedExtraPresetIds
            val currentCfg = remember(editingTemplate.slotIndex, localCustomCycles, localCustomConfigs) {
                com.example.data.ExtraWorkoutPresets.resolveConfigFor(
                    slotIndex = editingTemplate.slotIndex,
                    customCycles = localCustomCycles,
                    customConfigs = localCustomConfigs
                )
            }
            ExtraExerciseSettingsDialog(
                template = editingTemplate,
                initialConfig = currentCfg,
                isCompletedInTriad = isCompletedInTriad,
                isSessionLocked = locked,
                onDismiss = { editingExtraSlotIndex = null },
                onSave = { updatedCfg ->
                    localCustomCycles = localCustomCycles + (updatedCfg.slotIndex to updatedCfg.repetitions)
                    localCustomConfigs = localCustomConfigs + (updatedCfg.slotIndex to updatedCfg)
                    onUpdateExtraPresetCycles(updatedCfg.slotIndex, updatedCfg.repetitions)
                    onUpdateExtraPresetConfig(updatedCfg)
                    editingExtraSlotIndex = null
                },
                onStartNow = { updatedCfg ->
                    val updatedTemplate = com.example.data.ExtraWorkoutPresets.withConfig(
                        template = editingTemplate,
                        contractionSec = updatedCfg.contractionSec,
                        relaxationSec = updatedCfg.relaxationSec,
                        repetitions = updatedCfg.repetitions
                    )
                    val normalizedCfg = updatedCfg.copy(
                        contractionSec = updatedTemplate.contractionSec,
                        relaxationSec = updatedTemplate.relaxationSec,
                        repetitions = updatedTemplate.calculatedCycles
                    )
                    localCustomCycles = localCustomCycles + (normalizedCfg.slotIndex to normalizedCfg.repetitions)
                    localCustomConfigs = localCustomConfigs + (normalizedCfg.slotIndex to normalizedCfg)
                    onUpdateExtraPresetCycles(normalizedCfg.slotIndex, normalizedCfg.repetitions)
                    onUpdateExtraPresetConfig(normalizedCfg)
                    editingExtraSlotIndex = null
                    if (onStartWithSets != null) {
                        onStartWithSets(
                            updatedTemplate,
                            normalizedCfg.setsCount,
                            normalizedCfg.restBetweenSetsSec * 1000L
                        )
                    } else {
                        onStart(updatedTemplate)
                    }
                }
            )
        }

        resolvedTemplates.forEach { template ->
            val cfg = com.example.data.ExtraWorkoutPresets.resolveConfigFor(
                slotIndex = template.slotIndex,
                customCycles = localCustomCycles,
                customConfigs = localCustomConfigs
            )
            val setsCount = cfg.setsCount.coerceIn(1, 20)
            val restBetweenSetsSec = cfg.restBetweenSetsSec.coerceIn(0, 180)
            val totalDurationWithSetsSec = template.actualDurationSec * setsCount +
                (setsCount - 1).coerceAtLeast(0) * restBetweenSetsSec
            val setsPrefix = if (setsCount > 1) "$setsCount подх. × " else ""

            val isCompletedInTriad = template.slotIndex in completedExtraPresetIds
            val iconSymbol = when {
                isCompletedInTriad -> "✓"
                template.slotIndex == 101 -> "⚡"
                template.slotIndex == 102 -> "🏋"
                else -> "∞"
            }

            val cardBg = if (isCompletedInTriad) {
                palette.successAccent.copy(alpha = 0.14f)
            } else {
                palette.surface
            }
            val cardBorder = if (isCompletedInTriad) {
                palette.successAccent.copy(alpha = 0.60f)
            } else {
                palette.secondaryAccent.copy(alpha = 0.38f)
            }
            val badgeBg = if (isCompletedInTriad) {
                palette.successAccent.copy(alpha = 0.22f)
            } else {
                palette.secondaryAccent.copy(alpha = 0.16f)
            }
            val badgeBorder = if (isCompletedInTriad) {
                palette.successAccent.copy(alpha = 0.65f)
            } else {
                palette.secondaryAccent.copy(alpha = 0.48f)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, cardBorder, RoundedCornerShape(18.dp))
                    .clickable(enabled = !locked) { editingExtraSlotIndex = template.slotIndex }
                    .testTag("extra_workout_${template.slotIndex}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(badgeBg)
                            .border(1.5.dp, badgeBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = iconSymbol,
                            fontSize = if (iconSymbol == "∞") 20.sp else 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isCompletedInTriad) palette.successAccent else palette.secondaryAccent
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isCompletedInTriad) {
                                "$setsPrefix${template.calculatedCycles} × (${template.contractionSec}с / ${template.relaxationSec}с) · Закрыто"
                            } else {
                                "$setsPrefix${template.calculatedCycles} × (${template.contractionSec}с / ${template.relaxationSec}с)"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCompletedInTriad) palette.successAccent else palette.primaryAccent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "⏱ ${formatSecondsMinSec(totalDurationWithSetsSec)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )

                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isCompletedInTriad) {
                                        palette.surface.copy(alpha = 0.75f)
                                    } else {
                                        palette.primaryAccent.copy(alpha = 0.26f)
                                    }
                                )
                                .border(
                                    1.5.dp,
                                    if (isCompletedInTriad) {
                                        palette.primaryAccent.copy(alpha = 0.45f)
                                    } else {
                                        palette.primaryAccent.copy(alpha = 0.80f)
                                    },
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable(enabled = !locked && !isCompletedInTriad) {
                                    if (onStartWithSets != null) {
                                        onStartWithSets(template, setsCount, restBetweenSetsSec * 1000L)
                                    } else {
                                        onStart(template)
                                    }
                                }
                                .testTag("btn_start_extra_${template.slotIndex}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCompletedInTriad) {
                                Text(
                                    text = "✓",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.primaryAccent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Начать ${template.name}",
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Окно настроек дополнительного упражнения.
 */
@Composable
internal fun ExtraExerciseSettingsDialog(
    template: FreeIntervalTemplateEntity,
    initialConfig: com.example.data.ExtraPresetConfig,
    isCompletedInTriad: Boolean,
    isSessionLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (com.example.data.ExtraPresetConfig) -> Unit,
    onStartNow: (com.example.data.ExtraPresetConfig) -> Unit
) {
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    val palette = LocalVelarisPalette.current

    var setsText by rememberSaveable(template.slotIndex, initialConfig.setsCount) {
        mutableStateOf(initialConfig.setsCount.toString())
    }
    var restSetsText by rememberSaveable(template.slotIndex, initialConfig.restBetweenSetsSec) {
        mutableStateOf(initialConfig.restBetweenSetsSec.toString())
    }
    var contractionText by rememberSaveable(template.slotIndex, initialConfig.contractionSec) {
        mutableStateOf(initialConfig.contractionSec.toString())
    }
    var relaxationText by rememberSaveable(template.slotIndex, initialConfig.relaxationSec) {
        mutableStateOf(initialConfig.relaxationSec.toString())
    }

    val parsedSets = setsText.toIntOrNull()?.coerceIn(1, 20) ?: initialConfig.setsCount.coerceIn(1, 20)
    val parsedRestSetsSec = restSetsText.toIntOrNull()?.coerceIn(0, 180) ?: initialConfig.restBetweenSetsSec.coerceIn(0, 180)
    val parsedCSec = contractionText.toIntOrNull()?.coerceIn(1, 120) ?: initialConfig.contractionSec.coerceIn(1, 120)
    val parsedRSec = relaxationText.toIntOrNull()?.coerceIn(1, 120) ?: initialConfig.relaxationSec.coerceIn(1, 120)
    val maxReps = com.example.data.ExtraWorkoutPresets.maxCyclesFor(parsedCSec, parsedRSec)

    var repsText by rememberSaveable(template.slotIndex, initialConfig.repetitions) {
        mutableStateOf(initialConfig.repetitions.toString())
    }
    val parsedReps = repsText.toIntOrNull()?.coerceIn(1, maxReps) ?: initialConfig.repetitions.coerceIn(1, maxReps)

    val singleSetSec = (parsedCSec + parsedRSec) * parsedReps
    val interSetRestTotalSec = (parsedSets - 1).coerceAtLeast(0) * parsedRestSetsSec
    val totalDurationSec = singleSetSec * parsedSets + interSetRestTotalSec
    val totalHoldSec = parsedCSec * parsedReps * parsedSets
    val formulaText = if (parsedSets > 1) {
        "$parsedSets подх. × $parsedReps × (${parsedCSec}с / ${parsedRSec}с)"
    } else {
        "$parsedReps × (${parsedCSec}с / ${parsedRSec}с)"
    }

    fun adjustSets(delta: Int) {
        setsText = (parsedSets + delta).coerceIn(1, 20).toString()
    }
    fun adjustRestSets(delta: Int) {
        restSetsText = (parsedRestSetsSec + delta).coerceIn(0, 180).toString()
    }
    fun adjustReps(delta: Int) {
        repsText = (parsedReps + delta).coerceIn(1, maxReps).toString()
    }
    fun adjustContraction(delta: Int) {
        val nextC = (parsedCSec + delta).coerceIn(1, 120)
        contractionText = nextC.toString()
        val nextMax = com.example.data.ExtraWorkoutPresets.maxCyclesFor(nextC, parsedRSec)
        if (parsedReps > nextMax) {
            repsText = nextMax.toString()
        }
    }
    fun adjustRelaxation(delta: Int) {
        val nextR = (parsedRSec + delta).coerceIn(1, 120)
        relaxationText = nextR.toString()
        val nextMax = com.example.data.ExtraWorkoutPresets.maxCyclesFor(parsedCSec, nextR)
        if (parsedReps > nextMax) {
            repsText = nextMax.toString()
        }
    }

    fun buildCurrentConfig() = com.example.data.ExtraPresetConfig(
        slotIndex = template.slotIndex,
        contractionSec = parsedCSec,
        relaxationSec = parsedRSec,
        repetitions = parsedReps,
        setsCount = parsedSets,
        restBetweenSetsSec = parsedRestSetsSec
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .border(1.5.dp, palette.primaryAccent, RoundedCornerShape(20.dp))
            .testTag("extra_exercise_settings_dialog"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Дополнительное упражнение · ${parsedCSec}с сжатие / ${parsedRSec}с отдых",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondaryAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            ExerciseFormulaSummaryCard(
                formulaText = formulaText,
                setsCount = parsedSets,
                contractionSec = parsedCSec,
                relaxationSec = parsedRSec,
                totalDurationSec = totalDurationSec,
                totalHoldSec = totalHoldSec,
                restBetweenSetsSec = parsedRestSetsSec
            )

            ExerciseParameterStepperSection(
                titleRu = "Количество подходов:",
                inputLabelRu = "Подходов (1–20)",
                valueText = setsText,
                onValueChange = { raw -> setsText = raw.filter { it.isDigit() }.take(2) },
                deltas = listOf(-5, -1, 1, 5),
                onAdjust = ::adjustSets,
                inputTestTag = "input_extra_sets",
                buttonTagPrefix = "btn_extra_adjust_sets"
            )

            if (parsedSets > 1) {
                ExerciseParameterStepperSection(
                    titleRu = "Отдых между подходами (сек):",
                    inputLabelRu = "Отдых между подходами (0–180 с)",
                    valueText = restSetsText,
                    onValueChange = { raw -> restSetsText = raw.filter { it.isDigit() }.take(3) },
                    deltas = listOf(-10, -5, 5, 10),
                    onAdjust = ::adjustRestSets,
                    inputTestTag = "input_extra_rest_between_sets",
                    buttonTagPrefix = "btn_extra_adjust_rest_sets"
                )
            }

            ExerciseParameterStepperSection(
                titleRu = "Количество повторов (сжиманий) в подходе:",
                inputLabelRu = "Повторов (1–$maxReps)",
                valueText = repsText,
                onValueChange = { raw -> repsText = raw.filter { it.isDigit() }.take(3) },
                deltas = listOf(-10, -5, -1, 1, 5, 10),
                onAdjust = ::adjustReps,
                inputTestTag = "input_extra_repetitions",
                buttonTagPrefix = "btn_extra_adjust_reps"
            )

            ExerciseParameterStepperSection(
                titleRu = "Время сжатия / удержания (сек):",
                inputLabelRu = "Сжатие (1–120 с)",
                valueText = contractionText,
                onValueChange = { raw -> contractionText = raw.filter { it.isDigit() }.take(3) },
                deltas = listOf(-5, -1, 1, 5),
                onAdjust = ::adjustContraction,
                inputTestTag = "input_extra_contraction",
                buttonTagPrefix = "btn_extra_adjust_contraction"
            )

            ExerciseParameterStepperSection(
                titleRu = "Время отдыха / расслабления (сек):",
                inputLabelRu = "Отдых (1–120 с)",
                valueText = relaxationText,
                onValueChange = { raw -> relaxationText = raw.filter { it.isDigit() }.take(3) },
                deltas = listOf(-5, -1, 1, 5),
                onAdjust = ::adjustRelaxation,
                inputTestTag = "input_extra_relaxation",
                buttonTagPrefix = "btn_extra_adjust_relaxation"
            )

            if (!isCompletedInTriad && !isSessionLocked) {
                OutlinedButton(
                    onClick = { onStartNow(buildCurrentConfig()) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("btn_extra_dialog_start_workout_now")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Запустить упражнение сейчас",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("btn_cancel_extra_reps_editor")
                ) {
                    Text("Закрыть", color = palette.textSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onSave(buildCurrentConfig()) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    modifier = Modifier.testTag("btn_save_extra_repetitions")
                ) {
                    Text("Сохранить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Компактная пара кнопок для «Карманного режима (Автоперехода)».
 */
@Composable
fun PocketModeControlsCompact(
    enabled: Boolean,
    delaySeconds: Int,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
    toggleTestTag: String = "btn_toggle_pocket_auto_advance",
    settingsTestTag: String = "btn_open_pocket_mode_settings",
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (enabled) {
                palette.primaryAccent.copy(alpha = 0.20f)
            } else {
                palette.surfaceElevated
            },
            modifier = Modifier
                .heightIn(min = 32.dp)
                .border(
                    1.dp,
                    if (enabled) {
                        palette.primaryAccent.copy(alpha = 0.70f)
                    } else {
                        palette.outline.copy(alpha = 0.35f)
                    },
                    RoundedCornerShape(10.dp)
                )
                .clickable { onToggle() }
                .testTag(toggleTestTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (enabled) palette.primaryAccent else palette.textSecondary.copy(alpha = 0.6f))
                )
                Text(
                    text = if (enabled) "Авто: ВКЛ" else "Авто: ВЫКЛ",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (enabled) palette.primaryAccent else palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.surfaceElevated,
            modifier = Modifier
                .size(32.dp)
                .border(1.dp, palette.outline.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .clickable { onOpenSettings() }
                .testTag(settingsTestTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Настройки карманного режима и автоперехода",
                    tint = palette.secondaryAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Модальное окно настроек «Слепого карманного режима» и автоперехода между упражнениями периода.
 */
@Composable
fun PocketModeSettingsDialog(
    autoAdvanceEnabled: Boolean,
    delaySeconds: Int,
    phaseVibrationEnabled: Boolean = true,
    transitionVibrationEnabled: Boolean = true,
    onToggleAutoAdvance: (Boolean) -> Unit,
    onSelectDelaySeconds: (Int) -> Unit,
    onTogglePhaseVibration: (Boolean) -> Unit = {},
    onToggleTransitionVibration: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, palette.primaryAccent.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
            .testTag("pocket_mode_settings_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Карманный режим",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (autoAdvanceEnabled) {
                        palette.primaryAccent.copy(alpha = 0.18f)
                    } else {
                        palette.surface
                    }
                ) {
                    Text(
                        text = if (autoAdvanceEnabled) "ВКЛЮЧЁН" else "ВЫКЛЮЧЕН",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (autoAdvanceEnabled) palette.primaryAccent else palette.textSecondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (autoAdvanceEnabled) palette.primaryAccent.copy(alpha = 0.55f) else palette.outline.copy(alpha = 0.30f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onToggleAutoAdvance(!autoAdvanceEnabled) }
                    .testTag("dialog_toggle_pocket_auto_advance")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Автопереход упражнений",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Сам запускает следующее упражнение периода",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onToggleAutoAdvance(!autoAdvanceEnabled) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (autoAdvanceEnabled) palette.primaryAccent else palette.surfaceElevated,
                            contentColor = if (autoAdvanceEnabled) palette.onPrimaryAccent else palette.textSecondary
                        ),
                        modifier = Modifier.heightIn(min = 34.dp)
                    ) {
                        Text(
                            text = if (autoAdvanceEnabled) "ВКЛ" else "ВЫКЛ",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Задержка перед следующим упр.:",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$delaySeconds сек",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(5, 10, 12, 15, 20, 30).forEach { sec ->
                        val isSelected = delaySeconds == sec
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) palette.primaryAccent else palette.surface,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 36.dp)
                                .border(
                                    1.dp,
                                    if (isSelected) palette.primaryAccent else palette.outline.copy(alpha = 0.30f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectDelaySeconds(sec) }
                                .testTag("btn_auto_advance_delay_$sec")
                        ) {
                            Box(
                                modifier = Modifier.heightIn(min = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${sec}с",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = if (isSelected) palette.onPrimaryAccent else palette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Настройки вибрации",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onTogglePhaseVibration(!phaseVibrationEnabled) }
                            .padding(vertical = 4.dp)
                            .testTag("dialog_toggle_phase_vibration"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "При сжатии и разжатии",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "▲▲ Сжатие · ▼ Отдых",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (phaseVibrationEnabled) palette.primaryAccent.copy(alpha = 0.22f) else palette.surfaceElevated,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (phaseVibrationEnabled) palette.primaryAccent.copy(alpha = 0.65f) else palette.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onTogglePhaseVibration(!phaseVibrationEnabled) }
                        ) {
                            Text(
                                text = if (phaseVibrationEnabled) "ВКЛ" else "ВЫКЛ",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (phaseVibrationEnabled) palette.primaryAccent else palette.textSecondary,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleTransitionVibration(!transitionVibrationEnabled) }
                            .padding(vertical = 4.dp)
                            .testTag("dialog_toggle_transition_vibration"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Перед следующим упражнением",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "▲▲▲ Завершение и отсчёт старта",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (transitionVibrationEnabled) palette.primaryAccent.copy(alpha = 0.22f) else palette.surfaceElevated,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (transitionVibrationEnabled) palette.primaryAccent.copy(alpha = 0.65f) else palette.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onToggleTransitionVibration(!transitionVibrationEnabled) }
                        ) {
                            Text(
                                text = if (transitionVibrationEnabled) "ВКЛ" else "ВЫКЛ",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (transitionVibrationEnabled) palette.primaryAccent else palette.textSecondary,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onPrimaryAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .testTag("btn_close_pocket_mode_settings")
            ) {
                Text(
                    text = "Готово",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
