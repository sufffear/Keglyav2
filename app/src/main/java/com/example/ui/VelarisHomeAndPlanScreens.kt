package com.example.ui

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.BenchSignalSettings
import com.example.data.CompletedSessionItem
import com.example.data.DailySlotEntity
import com.example.data.DailySlotWithCompletion
import com.example.data.FreeIntervalTemplateEntity
import com.example.data.StoryReaderUiState
import com.example.data.StreakMilestoneInfo
import com.example.data.WeeklyDaySummary
import com.example.data.WeeklyOverviewState
import com.example.domain.MuscleBalanceAndMasteryState
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.PlanGroup
import com.example.domain.WorkoutDifficulty
import com.example.domain.calculateFreeCycles
import com.example.ui.theme.LocalVelarisPalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun formatSecondsMinSec(totalSec: Int): String {
    val clamped = totalSec.coerceAtLeast(0)
    val min = clamped / 60
    val sec = clamped % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

private fun resolveWorkoutSubtitleRu(slot: DailySlotEntity): String {
    val cSec = (slot.contractionMs / 1000L).toInt()
    return when {
        cSec <= 2 && slot.repetitions >= 50 -> "Тренировка быстрых мышц · Быстрые сжимания"
        cSec in 8..15 -> "Медленная тренировка · Контроль тонуса"
        cSec >= 20 -> "Очень медленные сжимания · Глубокое удержание"
        else -> "Интервальная сессия по расписанию"
    }
}

/**
 * Экран «Главная»:
 * Показывает:
 * 1) Карточку «Активная сессия» (прогресс Утро / Обед / Вечер и быстрый запуск следующей сессии);
 * 2) Компактный виджет 4-осевого Индекса баланса мышц (Сила, Выносливость, Гибкость, Тонус);
 * 3) Сводную статистику и красивый 7-дневный/месячный обзор.
 */
@Composable
fun VelarisHomeScreen(
    snapshot: PhaseEngineSnapshot,
    settings: BenchSignalSettings,
    dailySlots: List<DailySlotWithCompletion>,
    freeTemplates: List<FreeIntervalTemplateEntity>,
    weeklyOverview: WeeklyOverviewState,
    muscleBalanceState: MuscleBalanceAndMasteryState = MuscleBalanceAndMasteryState(),
    storyState: StoryReaderUiState = StoryReaderUiState(),
    onOpenWorkout: () -> Unit,
    onStartNextSlot: (DailySlotWithCompletion) -> Unit,
    onUpdateMandatorySlotRepetitions: (DailySlotEntity, Int, com.example.data.MandatoryRepetitionsSaveScope) -> Unit = { _, _, _ -> },
    onUpdateMandatorySlotParameters: (DailySlotEntity, Long, Long, Int, Int, Long, com.example.data.MandatoryRepetitionsSaveScope) -> Unit = { slot, _, _, reps, _, _, scope ->
        onUpdateMandatorySlotRepetitions(slot, reps, scope)
    },
    onStartFreeTemplate: (FreeIntervalTemplateEntity) -> Unit,
    onOpenPlan: () -> Unit,
    onOpenProgress: () -> Unit = {},
    onOpenReader: () -> Unit = {},
    onSelectOverviewDay: (String) -> Unit,
    onToggleFreezeDate: (String) -> Unit = {},
    onStartStreakRescueBlitz: () -> Unit = {},
    celebratedMilestone: StreakMilestoneInfo? = null,
    onTriggerMilestoneSalute: (StreakMilestoneInfo) -> Unit = {},
    onDismissMilestoneSalute: () -> Unit = {},
    onPinPsychologyTile: (Int) -> Unit = {},
    onToggleFavoritePsychologyTile: (Int) -> Unit = {},
    onMarkPsychologyTileRead: (Int) -> Unit = {},
    onToggleAutoAdvancePeriodWorkouts: (Boolean) -> Unit = {},
    onSetAutoAdvanceDelaySeconds: (Int) -> Unit = {},
    onTogglePhaseVibration: (Boolean) -> Unit = {},
    onToggleTransitionVibration: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    var openedHomeTileNumber by rememberSaveable { mutableStateOf<Int?>(null) }
    var showHomeQuickResetDialog by rememberSaveable { mutableStateOf(false) }
    var editingHomeSlotId by rememberSaveable { mutableStateOf<String?>(null) }
    var showHomePocketSettingsDialog by rememberSaveable { mutableStateOf(false) }

    val editingHomeSlotItem = remember(editingHomeSlotId, dailySlots) {
        editingHomeSlotId?.let { id -> dailySlots.firstOrNull { it.slot.id == id } }
    }

    if (openedHomeTileNumber != null) {
        val tile = com.example.domain.PsychologyTilesCatalog.getTileByNumber(openedHomeTileNumber!!)
        PsychologyBookReaderDialog(
            tile = tile,
            isPinned = settings.pinnedPsychologyTileNumber == tile.number,
            isFavorite = settings.favoritePsychologyTiles.contains(tile.number),
            isRead = settings.readPsychologyTiles.contains(tile.number),
            onPinTile = { onPinPsychologyTile(tile.number) },
            onToggleFavorite = { onToggleFavoritePsychologyTile(tile.number) },
            onMarkRead = { onMarkPsychologyTileRead(tile.number) },
            onDismiss = { openedHomeTileNumber = null }
        )
    }

    if (showHomeQuickResetDialog) {
        QuickConfidenceResetDialog(
            onDismiss = { showHomeQuickResetDialog = false }
        )
    }
    val totalSlots = dailySlots.size
    val completedSlots = dailySlots.count { it.isCompleted }
    val nextAvailableSlot = dailySlots.firstOrNull { !it.isCompleted }
    val firstConfiguredTemplate = freeTemplates.firstOrNull { it.isValid }

    val groupedByPeriod = remember(dailySlots) {
        dailySlots.groupBy { PlanGroup.fromCode(it.slot.groupCode) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showHomePocketSettingsDialog) {
            PocketModeSettingsDialog(
                autoAdvanceEnabled = settings.autoAdvancePeriodWorkouts,
                delaySeconds = settings.autoAdvanceDelaySeconds,
                phaseVibrationEnabled = settings.vibrationEnabled,
                transitionVibrationEnabled = settings.transitionVibrationEnabled,
                onToggleAutoAdvance = onToggleAutoAdvancePeriodWorkouts,
                onSelectDelaySeconds = onSetAutoAdvanceDelaySeconds,
                onTogglePhaseVibration = onTogglePhaseVibration,
                onToggleTransitionVibration = onToggleTransitionVibration,
                onDismiss = { showHomePocketSettingsDialog = false }
            )
        }

        if (editingHomeSlotItem != null) {
            MandatoryExerciseSettingsDialog(
                item = editingHomeSlotItem,
                isSessionLocked = snapshot.isActiveOrPaused,
                onDismiss = { editingHomeSlotId = null },
                onSave = { newContractionMs, newRelaxationMs, newReps, newSets, newRestSetsMs, scope ->
                    onUpdateMandatorySlotParameters(
                        editingHomeSlotItem.slot,
                        newContractionMs,
                        newRelaxationMs,
                        newReps,
                        newSets,
                        newRestSetsMs,
                        scope
                    )
                    editingHomeSlotId = null
                },
                onStartNow = { newContractionMs, newRelaxationMs, newReps, newSets, newRestSetsMs ->
                    val target = editingHomeSlotItem
                    val hasChanges = newContractionMs != target.slot.contractionMs ||
                        newRelaxationMs != target.slot.relaxationMs ||
                        newReps != target.slot.repetitions ||
                        newSets != target.slot.setsCount ||
                        newRestSetsMs != target.slot.restBetweenSetsMs
                    if (hasChanges) {
                        onUpdateMandatorySlotParameters(
                            target.slot,
                            newContractionMs,
                            newRelaxationMs,
                            newReps,
                            newSets,
                            newRestSetsMs,
                            com.example.data.MandatoryRepetitionsSaveScope.TODAY_THIS_PERIOD
                        )
                    }
                    val updatedTarget = target.copy(
                        slot = target.slot.copy(
                            contractionMs = newContractionMs,
                            relaxationMs = newRelaxationMs,
                            repetitions = newReps,
                            setsCount = newSets,
                            restBetweenSetsMs = newRestSetsMs
                        )
                    )
                    editingHomeSlotId = null
                    if (!updatedTarget.isCompleted && !snapshot.isActiveOrPaused) {
                        onStartNextSlot(updatedTarget)
                    }
                }
            )
        }

        // 1. Карточка «Активная сессия»
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (snapshot.isActiveOrPaused) 1.5.dp else 1.dp,
                    color = if (snapshot.isActiveOrPaused) palette.primaryAccent.copy(alpha = 0.65f) else palette.primaryAccent.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(20.dp)
                )
                .testTag("home_workout_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = palette.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(palette.heroGradientStart, palette.heroGradientEnd)
                        )
                    )
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Шапка карточки
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.primaryAccent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FitnessCenter,
                                    contentDescription = null,
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Активная сессия",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        when {
                            snapshot.isRunningOrPreparing -> {
                                StatusPillBadge(
                                    text = "В процессе",
                                    accentColor = palette.primaryAccent
                                )
                            }
                            snapshot.isActiveOrPaused -> {
                                StatusPillBadge(
                                    text = "На паузе",
                                    accentColor = palette.phasePauseAccent
                                )
                            }
                            totalSlots > 0 -> {
                                StatusPillBadge(
                                    text = "$completedSlots из $totalSlots за день",
                                    accentColor = if (completedSlots == totalSlots) palette.successAccent else palette.secondaryAccent
                                )
                            }
                        }
                    }

                    // Компактная полоска прогресса по периодам дня: Утро · Обед · Вечер
                    if (totalSlots > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PlanGroup.entries.sortedBy { it.order }.forEach { group ->
                                val items = groupedByPeriod[group].orEmpty()
                                val doneCount = items.count { it.isCompleted }
                                val isAllDone = items.isNotEmpty() && doneCount == items.size
                                val isCurrentGroup = nextAvailableSlot?.let {
                                    PlanGroup.fromCode(it.slot.groupCode) == group
                                } ?: false

                                val pillBg = when {
                                    isAllDone -> palette.successAccent.copy(alpha = 0.20f)
                                    isCurrentGroup -> palette.primaryAccent.copy(alpha = 0.18f)
                                    else -> palette.surfaceElevated.copy(alpha = 0.65f)
                                }
                                val pillBorder = when {
                                    isAllDone -> palette.successAccent.copy(alpha = 0.65f)
                                    isCurrentGroup -> palette.primaryAccent.copy(alpha = 0.50f)
                                    else -> palette.outline.copy(alpha = 0.25f)
                                }
                                val textColor = when {
                                    isAllDone -> palette.successAccent
                                    isCurrentGroup -> palette.primaryAccent
                                    else -> palette.textSecondary
                                }

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(pillBg)
                                        .border(1.dp, pillBorder, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.titleRu,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = textColor,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (isAllDone) "✓ ${doneCount}/${items.size}" else "${doneCount}/${items.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    when {
                        snapshot.isActiveOrPaused -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.surfaceElevated.copy(alpha = 0.90f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = snapshot.protocol.titleRu,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        WorkoutMetricMiniTile(
                                            label = "Статус",
                                            value = snapshot.headlineCommandRu,
                                            accent = palette.primaryAccent,
                                            modifier = Modifier.weight(1.2f)
                                        )
                                        if (snapshot.totalSets > 1) {
                                            WorkoutMetricMiniTile(
                                                label = "Подход",
                                                value = "${snapshot.currentSet}/${snapshot.totalSets}",
                                                accent = palette.primaryAccent,
                                                modifier = Modifier.weight(0.8f)
                                            )
                                        }
                                        WorkoutMetricMiniTile(
                                            label = "Цикл",
                                            value = "${snapshot.currentRepetition}/${snapshot.totalRepetitions}",
                                            accent = palette.secondaryAccent,
                                            modifier = Modifier.weight(0.9f)
                                        )
                                        WorkoutMetricMiniTile(
                                            label = "Осталось",
                                            value = formatSecondsMinSec(((snapshot.remainingActiveMs + 999L) / 1000L).toInt()),
                                            accent = palette.textPrimary,
                                            modifier = Modifier.weight(0.9f)
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onOpenWorkout,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onPrimaryAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("btn_home_primary_workout")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Вернуться к сессии",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        totalSlots == 0 -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.surfaceElevated.copy(alpha = 0.82f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zero_slots_calm_message")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Сегодня без тренировок",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.secondaryAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "По расписанию назначен день отдыха.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (firstConfiguredTemplate != null) {
                                        onStartFreeTemplate(firstConfiguredTemplate)
                                    } else {
                                        onOpenPlan()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onPrimaryAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("btn_home_primary_workout")
                            ) {
                                Text(
                                    text = if (firstConfiguredTemplate != null) {
                                        "Начать «${firstConfiguredTemplate.name}»"
                                    } else {
                                        "Открыть тренировки"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        else -> {
                            val currentHomeGroup = remember(nextAvailableSlot) {
                                nextAvailableSlot?.let { PlanGroup.fromCode(it.slot.groupCode) } ?: PlanGroup.EVENING
                            }
                            val currentGroupItems = groupedByPeriod[currentHomeGroup].orEmpty()
                            val currentGroupDoneCount = currentGroupItems.count { it.isCompleted }
                            val currentGroupRemainingCount = (currentGroupItems.size - currentGroupDoneCount).coerceAtLeast(0)

                            if (nextAvailableSlot != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.surfaceElevated.copy(alpha = 0.85f),
                                    modifier = Modifier.fillMaxWidth()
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
                                                text = "Этап: ${currentHomeGroup.titleRu} ($currentGroupDoneCount из ${currentGroupItems.size})",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            val totalSec = (nextAvailableSlot.slot.totalActiveDurationMs / 1000L).toInt()
                                            Text(
                                                text = "След.: ${formatSecondsMinSec(totalSec)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.secondaryAccent,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                        // Список из 3 тренировок текущего этапа на главном экране:
                                        // пройденная быстрая тренировка (1 с / 1 с) блокируется до прохождения остальных двух!
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            currentGroupItems.forEach { item ->
                                                val slot = item.slot
                                                val cSec = (slot.contractionMs / 1000L).toInt()
                                                val rSec = (slot.relaxationMs / 1000L).toInt()
                                                val slotTotalSec = (slot.totalActiveDurationMs / 1000L).toInt()
                                                val isLockedUntilTriadDone = item.isCompleted

                                                val rowBg = if (isLockedUntilTriadDone) {
                                                    palette.successAccent.copy(alpha = 0.12f)
                                                } else {
                                                    palette.surface.copy(alpha = 0.92f)
                                                }
                                                val rowBorder = if (isLockedUntilTriadDone) {
                                                    palette.successAccent.copy(alpha = 0.48f)
                                                } else {
                                                    palette.primaryAccent.copy(alpha = 0.35f)
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(rowBg)
                                                        .border(1.dp, rowBorder, RoundedCornerShape(12.dp))
                                                        .clickable(enabled = !snapshot.isActiveOrPaused) {
                                                            editingHomeSlotId = slot.id
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                                        .testTag("home_period_slot_${slot.assignmentId}"),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    if (isLockedUntilTriadDone) {
                                                                        palette.successAccent.copy(alpha = 0.22f)
                                                                    } else {
                                                                        palette.primaryAccent.copy(alpha = 0.18f)
                                                                    }
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = when {
                                                                    isLockedUntilTriadDone -> "🔒"
                                                                    cSec <= 2 -> "⚡"
                                                                    cSec in 3..15 -> "🏋"
                                                                    else -> "∞"
                                                                },
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isLockedUntilTriadDone) palette.successAccent else palette.primaryAccent
                                                            )
                                                        }
                                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                            Text(
                                                                text = slot.titleRu,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isLockedUntilTriadDone) palette.textSecondary else palette.textPrimary,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            val setsPrefix = if (slot.setsCount > 1) "${slot.setsCount} подх. × " else ""
                                                            Text(
                                                                text = if (isLockedUntilTriadDone && currentGroupRemainingCount > 0) {
                                                                    "Закрыто (осталось пройти: $currentGroupRemainingCount)"
                                                                } else {
                                                                    "$setsPrefix${slot.repetitions} × (${cSec}с / ${rSec}с)"
                                                                },
                                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                                color = if (isLockedUntilTriadDone) palette.successAccent else palette.secondaryAccent,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.width(8.dp))

                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = formatSecondsMinSec(slotTotalSec),
                                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                            color = palette.textSecondary,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(30.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(
                                                                    if (isLockedUntilTriadDone) {
                                                                        palette.surface.copy(alpha = 0.65f)
                                                                    } else {
                                                                        palette.primaryAccent.copy(alpha = 0.25f)
                                                                    }
                                                                )
                                                                .border(
                                                                    1.dp,
                                                                    if (isLockedUntilTriadDone) {
                                                                        palette.successAccent.copy(alpha = 0.45f)
                                                                    } else {
                                                                        palette.primaryAccent.copy(alpha = 0.75f)
                                                                    },
                                                                    RoundedCornerShape(8.dp)
                                                                )
                                                                .clickable(enabled = !snapshot.isActiveOrPaused && !isLockedUntilTriadDone) {
                                                                    onStartNextSlot(item)
                                                                }
                                                                .testTag("btn_home_start_slot_${slot.assignmentId}"),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (isLockedUntilTriadDone) {
                                                                Text(
                                                                    text = "✓",
                                                                    fontSize = 14.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = palette.successAccent
                                                                )
                                                            } else {
                                                                Icon(
                                                                    imageVector = Icons.Default.PlayArrow,
                                                                    contentDescription = "Запустить ${slot.titleRu}",
                                                                    tint = palette.textPrimary,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.successAccent.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, palette.successAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.successAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Все тренировки на сегодня выполнены",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.successAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Утро, Обед и Вечер полностью закрыты.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            // Компактная строка: маленькая кнопка Вкл/Выкл + маленькая иконка настроек карманного режима
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_pocket_auto_advance_row"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Карманный автопереход",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                PocketModeControlsCompact(
                                    enabled = settings.autoAdvancePeriodWorkouts,
                                    delaySeconds = settings.autoAdvanceDelaySeconds,
                                    onToggle = {
                                        onToggleAutoAdvancePeriodWorkouts(!settings.autoAdvancePeriodWorkouts)
                                    },
                                    onOpenSettings = { showHomePocketSettingsDialog = true },
                                    toggleTestTag = "home_pocket_auto_advance_toggle",
                                    settingsTestTag = "btn_home_pocket_settings"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (nextAvailableSlot != null) {
                                            onStartNextSlot(nextAvailableSlot)
                                        } else {
                                            onOpenPlan()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = palette.onPrimaryAccent
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1.45f)
                                        .heightIn(min = 46.dp)
                                        .testTag("btn_home_primary_workout")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            nextAvailableSlot == null -> "К расписанию"
                                            currentGroupDoneCount == 0 -> "Начать «${currentHomeGroup.titleRu}» (осталось $currentGroupRemainingCount упр.)"
                                            else -> "Продолжить период (осталось $currentGroupRemainingCount упр.)"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = onOpenPlan,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .heightIn(min = 46.dp)
                                        .testTag("btn_home_open_plan")
                                ) {
                                    Text(
                                        text = "Все сессии",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Календарь «Цепочка стабильности», мотивация и Недельный/Месячный обзор
        WeeklyOverviewCard(
            overview = weeklyOverview,
            isWorkoutActiveOrPaused = snapshot.isActiveOrPaused,
            onSelectDay = onSelectOverviewDay,
            onToggleFreezeDate = onToggleFreezeDate,
            onStartStreakRescueBlitz = onStartStreakRescueBlitz,
            celebratedMilestone = celebratedMilestone,
            onTriggerMilestoneSalute = onTriggerMilestoneSalute,
            onDismissMilestoneSalute = onDismissMilestoneSalute
        )

        // 3. Закреплённая мысль дня из «100 Плиток Внутренней Опоры» + кнопка «⚡ 30 сек перед разговором»
        PinnedPsychologyInsightHomeCard(
            settings = settings,
            onOpenTileReader = { num -> openedHomeTileNumber = num },
            onOpenQuickReset = { showHomeQuickResetDialog = true },
            onOpenPsychologyMatrix = onOpenProgress
        )

        // 4. Виджет Индекса баланса мышц и Звания мастерства
        CompactMuscleBalanceHomeWidget(
            state = muscleBalanceState,
            onOpenFullBalance = onOpenProgress
        )
    }
}

@Composable
private fun StatusPillBadge(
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
private fun WorkoutMetricMiniTile(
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

private fun formatHoldDurationCompactRu(holdSeconds: Int): String {
    if (holdSeconds <= 0) return "0 с"
    val min = holdSeconds / 60
    val sec = holdSeconds % 60
    return when {
        min == 0 -> "${sec} с"
        sec == 0 -> "${min} мин"
        else -> "${min}м ${sec}с"
    }
}

private fun monthFullTitleRu(month: Int, year: Int): String {
    val name = when (month) {
        1 -> "Январь"
        2 -> "Февраль"
        3 -> "Март"
        4 -> "Апрель"
        5 -> "Май"
        6 -> "Июнь"
        7 -> "Июль"
        8 -> "Август"
        9 -> "Сентябрь"
        10 -> "Октябрь"
        11 -> "Ноябрь"
        12 -> "Декабрь"
        else -> ""
    }
    return "$name $year"
}

private fun dayOfWeekShortLabelRu(isoDay: Int): String = when (isoDay) {
    1 -> "Пн"
    2 -> "Вт"
    3 -> "Ср"
    4 -> "Чт"
    5 -> "Пт"
    6 -> "Сб"
    7 -> "Вс"
    else -> ""
}

private fun monthGenitiveShortRu(month: Int): String = when (month) {
    1 -> "янв."
    2 -> "февр."
    3 -> "мар."
    4 -> "апр."
    5 -> "мая"
    6 -> "июн."
    7 -> "июл."
    8 -> "авг."
    9 -> "сент."
    10 -> "окт."
    11 -> "нояб."
    12 -> "дек."
    else -> ""
}

/**
 * Переработанный блок статистики Velaris для Samsung S25 Ultra:
 * - Крупная, спокойная типографика без визуального шума и лишних рамок;
 * - Единый календарь с переключением месяцев (без переключателя «Неделя / Тепловая карта»);
 * - Каждая ячейка объединяет дату, интенсивность активности и число сессий без сложной легенды;
 * - По нажатию на день показывается краткий итог: обязательная программа, дополнительные занятия и время тренировки;
 * - Подробный список сессий вынесен ниже в раскрываемую историю занятий.
 */
@Composable
fun WeeklyOverviewCard(
    overview: WeeklyOverviewState,
    isWorkoutActiveOrPaused: Boolean = false,
    onSelectDay: (String) -> Unit,
    onToggleFreezeDate: (String) -> Unit = {},
    onStartStreakRescueBlitz: () -> Unit = {},
    celebratedMilestone: StreakMilestoneInfo? = null,
    onTriggerMilestoneSalute: (StreakMilestoneInfo) -> Unit = {},
    onDismissMilestoneSalute: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    var isHistoryExpanded by rememberSaveable { mutableStateOf(false) }
    var inspectedMilestoneDays by rememberSaveable { mutableStateOf<Int?>(null) }

    val todayDateStr = remember(overview.days) {
        overview.days.lastOrNull()?.localDate ?: LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    }
    val todayDate = remember(todayDateStr) {
        runCatching { LocalDate.parse(todayDateStr) }.getOrElse { LocalDate.now() }
    }
    val displayedYearMonth = remember(todayDate, monthOffset) {
        YearMonth.from(todayDate).plusMonths(monthOffset.toLong())
    }

    val selectedSummary: WeeklyDaySummary? = remember(overview, todayDateStr) {
        overview.selectedDaySummary ?: overview.days.lastOrNull()
    }

    val activeSaluteMilestone: StreakMilestoneInfo? = celebratedMilestone
        ?: overview.milestones.firstOrNull { it.targetDays == inspectedMilestoneDays }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            .testTag("weekly_overview_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Крупная спокойная шапка статистики + Серия и Заморозка
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceElevated.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("streak_motivation_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Статистика и ритм",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Серия ${overview.currentStreakDays} дн.",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("streak_current_days_text")
                            )
                            Text(
                                text = buildString {
                                    append(overview.rankTitleRu)
                                    if (overview.bestStreakDays > 0) {
                                        append(" · Рекорд ${overview.bestStreakDays} дн.")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surface,
                            modifier = Modifier.testTag("streak_freeze_shields_badge")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "❄️ ${overview.availableFreezeShields}/${overview.maxFreezeShields}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.secondaryAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Защита серии",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // 3 крупные спокойные плитки ключевых показателей без лишних рамок
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatKpiTile(
                            valueText = overview.totalRealCompletionsInWeek.toString(),
                            labelText = "За 7 дней",
                            accentColor = palette.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiTile(
                            valueText = formatHoldDurationCompactRu(
                                if (overview.totalHoldSecondsInWeek > 0) overview.totalHoldSecondsInWeek else overview.totalHoldSecondsAllTime
                            ),
                            labelText = "Чистое сжатие",
                            accentColor = palette.secondaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        StatKpiTile(
                            valueText = overview.totalRealCompletionsAllTime.toString(),
                            labelText = "Всего сессий",
                            accentColor = palette.successAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Прогресс до следующего рубежа и компактная строка жетонов
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("streak_milestone_progress_row")
                    ) {
                        val remainingToMilestone = (overview.nextMilestoneDays - overview.currentStreakDays).coerceAtLeast(1)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Цель: «${overview.nextMilestoneTitleRu}» (${overview.nextMilestoneDays} дн.)",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ещё $remainingToMilestone дн.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.surface)
                        ) {
                            val barFill = overview.milestoneProgressFraction.coerceIn(0.06f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(barFill)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(palette.primaryAccent, palette.successAccent)
                                        )
                                    )
                            )
                        }

                        if (overview.milestones.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("milestone_tokens_showcase_section")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("milestone_tokens_showcase_row"),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    overview.milestones.forEach { badge ->
                                        val isInspected = activeSaluteMilestone?.targetDays == badge.targetDays
                                        val tokenBg = when {
                                            isInspected -> palette.selectedContainer
                                            badge.isUnlocked -> palette.successAccent.copy(alpha = 0.16f)
                                            badge.isCurrentTarget -> palette.primaryAccent.copy(alpha = 0.12f)
                                            else -> palette.surface.copy(alpha = 0.85f)
                                        }
                                        val labelColor = when {
                                            badge.isUnlocked -> palette.successAccent
                                            badge.isCurrentTarget -> palette.primaryAccent
                                            else -> palette.textSecondary
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(tokenBg)
                                                .clickable {
                                                    inspectedMilestoneDays = badge.targetDays
                                                    onTriggerMilestoneSalute(badge)
                                                }
                                                .padding(vertical = 6.dp, horizontal = 2.dp)
                                                .testTag("milestone_token_${badge.targetDays}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = badge.badgeEmoji,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${badge.targetDays}д",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = labelColor,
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

                    // Детали выбранного жетона (по клику)
                    if (activeSaluteMilestone != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("milestone_salute_banner")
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
                                        text = "${activeSaluteMilestone.badgeEmoji} ${activeSaluteMilestone.titleRu} · ${activeSaluteMilestone.targetDays} дн.",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (activeSaluteMilestone.isUnlocked) "Открыт ✓" else "Впереди",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (activeSaluteMilestone.isUnlocked) palette.successAccent else palette.primaryAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (activeSaluteMilestone.descriptionRu.isNotBlank()) {
                                    Text(
                                        text = activeSaluteMilestone.descriptionRu,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onTriggerMilestoneSalute(activeSaluteMilestone) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = 42.dp)
                                            .testTag("btn_play_milestone_salute")
                                    ) {
                                        Text(
                                            text = "🎉 Салют",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.primaryAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            inspectedMilestoneDays = null
                                            onDismissMilestoneSalute()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .testTag("btn_close_milestone_salute")
                                    ) {
                                        Text(
                                            text = "Скрыть",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Спокойный блок задачи дня и быстрого 60-сек блица
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_motivation_quest_box")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("week_vs_prev_week_banner"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = overview.dailyQuestTitleRu,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = overview.weekDeltaBadgeTextRu,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondaryAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("week_delta_badge")
                            )
                        }

                        if (!isWorkoutActiveOrPaused) {
                            val isUrgentRescue = !overview.isTodayActiveInStreak
                            Button(
                                onClick = onStartStreakRescueBlitz,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isUrgentRescue) {
                                        palette.primaryAccent
                                    } else {
                                        palette.surface
                                    },
                                    contentColor = if (isUrgentRescue) {
                                        palette.onPrimaryAccent
                                    } else {
                                        palette.primaryAccent
                                    }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp)
                                    .testTag("btn_streak_rescue_blitz")
                            ) {
                                Text(
                                    text = if (isUrgentRescue) {
                                        "⚡ Блиц-спасение серии за 60 сек"
                                    } else {
                                        "⚡ Быстрый блиц-подход (60 сек)"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (!overview.hasAnyRealData) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceElevated.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_overview_empty_state")
                ) {
                    Text(
                        text = "Завершите первую тренировку — в календаре появятся выполненные сессии и время занятий.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // 2. Единый календарь с переключением месяцев (без переключателя «Неделя / Тепловая карта» и без сложной легенды)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceElevated.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("monthly_calendar_section")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Шапка календаря с крупными кнопками переключения месяцев (Samsung S25 Ultra: 44dp+ зоны касания)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("monthly_calendar_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surface,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    monthOffset = (monthOffset - 1).coerceAtLeast(-11)
                                }
                                .testTag("btn_calendar_prev_month")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "‹",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = monthOffset != 0) { monthOffset = 0 }
                        ) {
                            Text(
                                text = monthFullTitleRu(displayedYearMonth.monthValue, displayedYearMonth.year),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.testTag("monthly_calendar_title")
                            )
                            Text(
                                text = if (monthOffset == 0) {
                                    "Нажмите на день для итогов"
                                } else {
                                    "Нажмите, чтобы вернуться к текущему месяцу"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (monthOffset == 0) palette.textSecondary else palette.primaryAccent,
                                maxLines = 1
                            )
                        }

                        val canGoNext = monthOffset < 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (canGoNext) palette.surface else palette.surface.copy(alpha = 0.45f),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = canGoNext) {
                                    if (monthOffset < 0) monthOffset += 1
                                }
                                .testTag("btn_calendar_next_month")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "›",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (canGoNext) palette.textPrimary else palette.disabledContent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Сводная строка месяца + Переключатель 3 слоёв интерактивного Хитмапа
                    var heatmapLayerMode by rememberSaveable { mutableStateOf("STAGES") }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("monthly_summary_metrics_strip"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Активных: ${overview.activeDaysInMonth} дн.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "★ Золотых: ${overview.perfectDaysInMonth}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "Сжатие: ${formatHoldDurationCompactRu(overview.totalHoldSecondsInWeek)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surface)
                            .padding(4.dp)
                            .testTag("heatmap_layer_mode_row"),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "STAGES" to "Этапы (У·О·В)",
                            "SECONDS" to "Секунды",
                            "INTENSITY" to "Интенсивность"
                        ).forEach { (modeKey, modeLabel) ->
                            val isModeSelected = heatmapLayerMode == modeKey
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isModeSelected) palette.primaryAccent else Color.Transparent)
                                    .clickable { heatmapLayerMode = modeKey }
                                    .padding(vertical = 6.dp, horizontal = 4.dp)
                                    .testTag("heatmap_mode_$modeKey"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = modeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isModeSelected) palette.onPrimaryAccent else palette.textSecondary,
                                    fontWeight = if (isModeSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Дни недели (Пн .. Вс)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { dayName ->
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Сетка дней выбранного месяца (объединяет дату, интенсивность и количество сессий)
                    val firstDayOfMonth = remember(displayedYearMonth) { displayedYearMonth.atDay(1) }
                    val daysInMonth = remember(displayedYearMonth) { displayedYearMonth.lengthOfMonth() }
                    val leadingEmptyCells = remember(firstDayOfMonth) { firstDayOfMonth.dayOfWeek.value - 1 }
                    val totalCells = remember(leadingEmptyCells, daysInMonth) {
                        val raw = leadingEmptyCells + daysInMonth
                        val rem = raw % 7
                        if (rem == 0) raw else raw + (7 - rem)
                    }
                    val weeksCount = totalCells / 7

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stability_heatmap_grid"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (weekIdx in 0 until weeksCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (dayOfWeekIdx in 0 until 7) {
                                    val cellIndex = weekIdx * 7 + dayOfWeekIdx
                                    val dayNumber = cellIndex - leadingEmptyCells + 1
                                    if (dayNumber !in 1..daysInMonth) {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(54.dp)
                                        )
                                    } else {
                                        val cellDate = displayedYearMonth.atDay(dayNumber)
                                        val cellDateKey = cellDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                        val dayData = overview.calendarDaysByDate[cellDateKey]
                                            ?: overview.heatmapDays.firstOrNull { it.localDate == cellDateKey }
                                            ?: WeeklyDaySummary(
                                                localDate = cellDateKey,
                                                shortLabelRu = dayOfWeekShortLabelRu(cellDate.dayOfWeek.value),
                                                dayOfMonthLabel = dayNumber.toString(),
                                                monthShortRu = monthGenitiveShortRu(cellDate.monthValue),
                                                isToday = cellDateKey == todayDateStr,
                                                completedCount = 0,
                                                assignedCount = 9,
                                                plannedCompletedCount = 0,
                                                freeCompletedCount = 0,
                                                completedTitlesRu = emptyList()
                                            )

                                        val isSelected = dayData.localDate == selectedSummary?.localDate
                                        val hasSessions = dayData.completedCount > 0

                                        val cellBg = when {
                                            dayData.intensityLevel >= 3 -> palette.successAccent.copy(alpha = 0.24f)
                                            dayData.intensityLevel == 2 -> palette.primaryAccent.copy(alpha = 0.17f)
                                            dayData.intensityLevel == 1 -> palette.primaryAccent.copy(alpha = 0.10f)
                                            dayData.isFrozen -> palette.secondaryAccent.copy(alpha = 0.14f)
                                            isSelected -> palette.selectedContainer.copy(alpha = 0.55f)
                                            else -> palette.surface.copy(alpha = 0.88f)
                                        }

                                        val isGoldenDay = dayData.closedPeriodsCount >= 3 ||
                                            (dayData.assignedCount > 0 && dayData.plannedCompletedCount >= dayData.assignedCount)

                                        val borderMod = when {
                                            isSelected -> Modifier.border(
                                                width = 2.dp,
                                                color = palette.selectedBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            isGoldenDay -> Modifier.border(
                                                width = 1.5.dp,
                                                color = palette.warningAccent.copy(alpha = 0.85f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            dayData.isToday -> Modifier.border(
                                                width = 1.5.dp,
                                                color = palette.primaryAccent.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            else -> Modifier
                                        }

                                        val sessionLabel = when {
                                            dayData.isFrozen && !hasSessions -> "❄️"
                                            heatmapLayerMode == "SECONDS" && dayData.holdSecondsTotal > 0 -> "${dayData.holdSecondsTotal}с"
                                            heatmapLayerMode == "SECONDS" && hasSessions -> "${dayData.completedCount}с"
                                            isGoldenDay -> "★ ${dayData.completedCount}"
                                            hasSessions -> "${dayData.completedCount}"
                                            else -> ""
                                        }

                                        val sessionLabelColor = when {
                                            isGoldenDay -> palette.warningAccent
                                            dayData.intensityLevel >= 3 -> palette.successAccent
                                            hasSessions -> palette.primaryAccent
                                            dayData.isFrozen -> palette.secondaryAccent
                                            else -> Color.Transparent
                                        }

                                        val barFraction = when {
                                            dayData.intensityLevel >= 3 -> 1f
                                            dayData.intensityLevel == 2 -> 0.66f
                                            dayData.intensityLevel == 1 -> 0.36f
                                            dayData.isFrozen -> 0.5f
                                            else -> 0f
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(54.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cellBg)
                                                .then(borderMod)
                                                .clickable { onSelectDay(dayData.localDate) }
                                                .padding(vertical = 5.dp, horizontal = 3.dp)
                                                .semantics {
                                                    contentDescription = "${dayData.shortLabelRu} ${dayData.dayOfMonthLabel}: сессий ${dayData.completedCount}"
                                                }
                                                .testTag("heatmap_day_${dayData.localDate}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = dayData.dayOfMonthLabel,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isSelected) palette.primaryAccent else palette.textPrimary,
                                                fontWeight = if (isSelected || dayData.isToday || hasSessions) FontWeight.ExtraBold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )

                                            if (sessionLabel.isNotEmpty()) {
                                                Text(
                                                    text = sessionLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = sessionLabelColor,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.height(12.dp))
                                            }

                                            if (heatmapLayerMode == "STAGES") {
                                                // 3 мини-индикатора периодов дня: Утро · Обед · Вечер
                                                val filledStages = when {
                                                    dayData.closedPeriodsCount > 0 -> dayData.closedPeriodsCount.coerceIn(0, 3)
                                                    dayData.completedCount >= 3 -> 3
                                                    else -> dayData.completedCount.coerceIn(0, 3)
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(0.82f),
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    for (stageIdx in 1..3) {
                                                        val stageActive = stageIdx <= filledStages
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(3.dp)
                                                                .clip(RoundedCornerShape(999.dp))
                                                                .background(
                                                                    when {
                                                                        isGoldenDay && stageActive -> palette.warningAccent
                                                                        stageActive -> palette.successAccent
                                                                        dayData.isFrozen -> palette.secondaryAccent.copy(alpha = 0.55f)
                                                                        else -> palette.outline.copy(alpha = 0.18f)
                                                                    }
                                                                )
                                                        )
                                                    }
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(0.76f)
                                                        .height(3.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(
                                                            if (barFraction > 0f) {
                                                                palette.outline.copy(alpha = 0.18f)
                                                            } else {
                                                                Color.Transparent
                                                            }
                                                        )
                                                ) {
                                                    if (barFraction > 0f) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(barFraction)
                                                                .height(3.dp)
                                                                .clip(RoundedCornerShape(999.dp))
                                                                .background(
                                                                    when {
                                                                        dayData.intensityLevel >= 3 -> palette.successAccent
                                                                        dayData.isFrozen -> palette.secondaryAccent
                                                                        else -> palette.primaryAccent
                                                                    }
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Краткий итог выбранного дня (Обязательная программа, Дополнительные занятия, Время тренировки)
            if (selectedSummary != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surfaceElevated.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_selected_day_details")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val dateSuffix = if (selectedSummary.monthShortRu.isNotBlank()) {
                            "${selectedSummary.dayOfMonthLabel} ${selectedSummary.monthShortRu}"
                        } else {
                            selectedSummary.dayOfMonthLabel
                        }
                        val dayHeader = if (selectedSummary.isToday) {
                            "Сегодня · ${selectedSummary.shortLabelRu}, $dateSuffix"
                        } else {
                            "${selectedSummary.shortLabelRu}, $dateSuffix"
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dayHeader,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            val statusColor = when {
                                selectedSummary.completedCount > 0 -> palette.successAccent
                                selectedSummary.isFrozen -> palette.secondaryAccent
                                else -> palette.textSecondary
                            }
                            Text(
                                text = when {
                                    selectedSummary.completedCount > 0 -> "Сессий: ${selectedSummary.completedCount}"
                                    selectedSummary.isFrozen -> "❄️ Защищён"
                                    else -> "Без занятий"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        val totalDurationSec = if (selectedSummary.totalWorkoutSeconds > 0) {
                            selectedSummary.totalWorkoutSeconds
                        } else {
                            selectedSummary.holdSecondsTotal
                        }

                        // 3 крупных блока краткого итога дня
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weekly_selected_day_breakdown"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DaySummaryMetricBlock(
                                label = "Обязательная",
                                value = "${selectedSummary.plannedCompletedCount} из ${selectedSummary.assignedCount}",
                                subtext = when {
                                    selectedSummary.plannedCompletedCount >= selectedSummary.assignedCount && selectedSummary.assignedCount > 0 -> "План закрыт ✓"
                                    selectedSummary.closedPeriodsCount > 0 -> "Этапов: ${selectedSummary.closedPeriodsCount}/3"
                                    selectedSummary.plannedCompletedCount > 0 -> "В процессе"
                                    else -> "Не начата"
                                },
                                accentColor = if (selectedSummary.plannedCompletedCount > 0) palette.successAccent else palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )

                            DaySummaryMetricBlock(
                                label = "Дополнительно",
                                value = if (selectedSummary.freeCompletedCount > 0) "+${selectedSummary.freeCompletedCount}" else "0",
                                subtext = if (selectedSummary.freeCompletedCount > 0) "Своб. сессии" else "Без доп.",
                                accentColor = if (selectedSummary.freeCompletedCount > 0) palette.primaryAccent else palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )

                            DaySummaryMetricBlock(
                                label = "Чистое сжатие",
                                value = formatHoldDurationCompactRu(selectedSummary.holdSecondsTotal),
                                subtext = if (totalDurationSec > 0) {
                                    "С отдыхом ${formatHoldDurationCompactRu(totalDurationSec)}"
                                } else {
                                    "0 с всего"
                                },
                                accentColor = if (selectedSummary.holdSecondsTotal > 0) palette.secondaryAccent else palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (selectedSummary.completedCount == 0 && !selectedSummary.isToday) {
                            if (selectedSummary.isFrozen || overview.availableFreezeShields > 0) {
                                OutlinedButton(
                                    onClick = { onToggleFreezeDate(selectedSummary.localDate) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .testTag("btn_toggle_freeze_day")
                                ) {
                                    Text(
                                        text = if (selectedSummary.isFrozen) {
                                            "Снять защиту заморозки с этого дня"
                                        } else {
                                            "❄️ Защитить пропуск заморозкой (${overview.availableFreezeShields} дост.)"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryAccent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Раскрываемая история занятий (подробный список сессий перенесён ниже)
            val selectedDayTitles = selectedSummary?.completedTitlesRu.orEmpty()
            val selectedDaySessions = selectedSummary?.completedSessions.orEmpty()
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceElevated.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expandable_session_history_section")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { isHistoryExpanded = !isHistoryExpanded }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("expandable_session_history_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "История занятий",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (selectedDayTitles.isNotEmpty()) {
                                    "За выбранный день: ${selectedDayTitles.size} сесс."
                                } else {
                                    "Подробный список выполненных сессий"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = if (isHistoryExpanded) "Свернуть ▲" else "Развернуть ▼",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    AnimatedVisibility(visible = isHistoryExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                                .testTag("weekly_completed_titles_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (selectedDaySessions.isNotEmpty()) {
                                selectedDaySessions.forEach { session ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = if (session.isMandatory) palette.successAccent else palette.primaryAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = session.titleRu,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = palette.textPrimary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = (if (session.isMandatory) "Обязательная программа" else "Дополнительное занятие") +
                                                            " · Всего с отдыхом: ${formatHoldDurationCompactRu(session.durationSeconds)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textSecondary
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Сжатие ${formatHoldDurationCompactRu(session.holdSeconds)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.secondaryAccent,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            } else if (selectedDayTitles.isNotEmpty()) {
                                selectedDayTitles.forEach { title ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = palette.successAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "В выбранный день записей о сессиях нет. Выберите активную дату в календаре выше, чтобы посмотреть список упражнений.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySummaryMetricBlock(
    label: String,
    value: String,
    subtext: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatKpiTile(
    valueText: String,
    labelText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Экран «Тренировка»:
 * - Три горизонтальные вкладки на самом верху: «Утро», «Обед», «Вечер».
 * - Когда все 3 тренировки во вкладке «Утро» выполнены, вкладка «Утро» загорается зелёным
 *   и экран автоматически переключается на «Обед» (а после «Обеда» — на «Вечер»).
 * - После закрытия и повторного открытия приложения автоматически открывается текущая
 *   незавершённая вкладка («Обед», если «Утро» уже выполнено).
 * - В каждой вкладке («Утро», «Обед», «Вечер») ровно 3 тренировки:
 *   1) Быстрая тренировка (100 сжиманий: 1 с сжатие / 1 с отдых);
 *   2) Силовой контроль / Медленная тренировка (10 сжиманий: 10 с сжатие / 5 с отдых);
 *   3) Выносливость / Очень медленные сжимания (10 сжиманий: 25 с удержание / 10 с отдых).
 */
@Composable
fun VelarisPlanScreen(
    snapshot: PhaseEngineSnapshot,
    settings: BenchSignalSettings,
    dailySlots: List<DailySlotWithCompletion>,
    freeTemplates: List<FreeIntervalTemplateEntity>,
    customPrograms: List<com.example.domain.CustomWorkoutProgram> = emptyList(),
    onStartSlot: (DailySlotWithCompletion) -> Unit,
    onSelectSlot: (DailySlotWithCompletion) -> Unit,
    onUpdateMandatorySlotRepetitions: (DailySlotEntity, Int, com.example.data.MandatoryRepetitionsSaveScope) -> Unit = { _, _, _ -> },
    onUpdateMandatorySlotParameters: (DailySlotEntity, Long, Long, Int, Int, Long, com.example.data.MandatoryRepetitionsSaveScope) -> Unit = { slot, _, _, reps, _, _, scope ->
        onUpdateMandatorySlotRepetitions(slot, reps, scope)
    },
    onStartFreeTemplate: (FreeIntervalTemplateEntity) -> Unit,
    onStartExtraPreset: (FreeIntervalTemplateEntity, Int, Long) -> Unit = { t, _, _ -> onStartFreeTemplate(t) },
    onUpdateExtraPresetConfig: (com.example.data.ExtraPresetConfig) -> Unit = {},
    onSaveFreeTemplate: (FreeIntervalTemplateEntity) -> Unit,
    onStartCustomProgram: (com.example.domain.CustomWorkoutProgram) -> Unit = {},
    onSaveCustomProgram: (com.example.domain.CustomWorkoutProgram) -> Unit = {},
    onDeleteCustomProgram: (String) -> Unit = {},
    onDuplicateCustomProgram: (com.example.domain.CustomWorkoutProgram) -> Unit = {},
    onReorderCustomPrograms: (List<com.example.domain.CustomWorkoutProgram>) -> Unit = {},
    onToggleAutoAdvancePeriodWorkouts: (Boolean) -> Unit = {},
    onSetAutoAdvanceDelaySeconds: (Int) -> Unit = {},
    onTogglePhaseVibration: (Boolean) -> Unit = {},
    onToggleTransitionVibration: (Boolean) -> Unit = {},
    onReturnToWorkout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val animatorsEnabled = remember {
        runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }

    var editingMandatorySlotId by rememberSaveable { mutableStateOf<String?>(null) }
    var showPlanPocketSettingsDialog by rememberSaveable { mutableStateOf(false) }
    val editingMandatorySlotItem = remember(editingMandatorySlotId, dailySlots) {
        editingMandatorySlotId?.let { id -> dailySlots.firstOrNull { it.slot.id == id } }
    }

    val groupedSlots = remember(dailySlots) {
        dailySlots.groupBy { PlanGroup.fromCode(it.slot.groupCode) }
    }
    val morningSlots = groupedSlots[PlanGroup.MORNING].orEmpty()
    val noonSlots = groupedSlots[PlanGroup.NOON].orEmpty()
    val eveningSlots = groupedSlots[PlanGroup.EVENING].orEmpty()

    val isMorningCompleted = morningSlots.isNotEmpty() && morningSlots.all { it.isCompleted }
    val isNoonCompleted = noonSlots.isNotEmpty() && noonSlots.all { it.isCompleted }
    val isEveningCompleted = eveningSlots.isNotEmpty() && eveningSlots.all { it.isCompleted }

    // Автоматический расчёт целевой вкладки:
    // пока Утро не закрыто -> Утро; когда Утро закрыто -> Обед; когда Обед закрыт -> Вечер.
    val targetAutoGroup = when {
        !isMorningCompleted -> PlanGroup.MORNING
        !isNoonCompleted -> PlanGroup.NOON
        else -> PlanGroup.EVENING
    }

    var selectedGroupCode by rememberSaveable { mutableStateOf(targetAutoGroup.code) }
    var lastAutoTargetGroupCode by rememberSaveable { mutableStateOf("") }

    // Автоматический переход при завершении всех сессий вкладки и при входе в приложение после закрытия
    LaunchedEffect(targetAutoGroup.code, dailySlots.isNotEmpty()) {
        if (dailySlots.isNotEmpty() && targetAutoGroup.code != lastAutoTargetGroupCode) {
            selectedGroupCode = targetAutoGroup.code
            lastAutoTargetGroupCode = targetAutoGroup.code
        }
    }

    var selectedMode by rememberSaveable { mutableStateOf("scheduled") }
    var editingSlotIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    val editingTemplate = remember(editingSlotIndex, freeTemplates) {
        editingSlotIndex?.let { idx -> freeTemplates.firstOrNull { it.slotIndex == idx } }
    }

    val activeGroup = PlanGroup.fromCode(selectedGroupCode)
    val activeGroupSlots = groupedSlots[activeGroup].orEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .testTag("plan_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showPlanPocketSettingsDialog) {
            PocketModeSettingsDialog(
                autoAdvanceEnabled = settings.autoAdvancePeriodWorkouts,
                delaySeconds = settings.autoAdvanceDelaySeconds,
                phaseVibrationEnabled = settings.vibrationEnabled,
                transitionVibrationEnabled = settings.transitionVibrationEnabled,
                onToggleAutoAdvance = onToggleAutoAdvancePeriodWorkouts,
                onSelectDelaySeconds = onSetAutoAdvanceDelaySeconds,
                onTogglePhaseVibration = onTogglePhaseVibration,
                onToggleTransitionVibration = onToggleTransitionVibration,
                onDismiss = { showPlanPocketSettingsDialog = false }
            )
        }

        if (editingMandatorySlotItem != null) {
            MandatoryExerciseSettingsDialog(
                item = editingMandatorySlotItem,
                isSessionLocked = snapshot.isActiveOrPaused,
                onDismiss = { editingMandatorySlotId = null },
                onSave = { newContractionMs, newRelaxationMs, newReps, newSets, newRestSetsMs, scope ->
                    onUpdateMandatorySlotParameters(
                        editingMandatorySlotItem.slot,
                        newContractionMs,
                        newRelaxationMs,
                        newReps,
                        newSets,
                        newRestSetsMs,
                        scope
                    )
                    editingMandatorySlotId = null
                },
                onStartNow = { newContractionMs, newRelaxationMs, newReps, newSets, newRestSetsMs ->
                    val target = editingMandatorySlotItem
                    val hasChanges = newContractionMs != target.slot.contractionMs ||
                        newRelaxationMs != target.slot.relaxationMs ||
                        newReps != target.slot.repetitions ||
                        newSets != target.slot.setsCount ||
                        newRestSetsMs != target.slot.restBetweenSetsMs
                    if (hasChanges) {
                        onUpdateMandatorySlotParameters(
                            target.slot,
                            newContractionMs,
                            newRelaxationMs,
                            newReps,
                            newSets,
                            newRestSetsMs,
                            com.example.data.MandatoryRepetitionsSaveScope.TODAY_THIS_PERIOD
                        )
                    }
                    val updatedTarget = target.copy(
                        slot = target.slot.copy(
                            contractionMs = newContractionMs,
                            relaxationMs = newRelaxationMs,
                            repetitions = newReps,
                            setsCount = newSets,
                            restBetweenSetsMs = newRestSetsMs
                        )
                    )
                    editingMandatorySlotId = null
                    if (!updatedTarget.isCompleted && !snapshot.isActiveOrPaused) {
                        onSelectSlot(updatedTarget)
                        onStartSlot(updatedTarget)
                    }
                }
            )
        }

        if (selectedMode == "scheduled") {
            val totalSlots = dailySlots.size
            val groupHoldSec = remember(activeGroupSlots) {
                activeGroupSlots.sumOf {
                    ((it.slot.contractionMs / 1000L) * it.slot.repetitions * it.slot.setsCount.coerceIn(1, 20)).toInt()
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_plan_persistence_card"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. ТРИ КРУПНЫЕ КАРТОЧКИ ЭТАПОВ ДНЯ: УТРО | ОБЕД | ВЕЧЕР
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_group_tabs_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlanGroup.entries.sortedBy { it.order }.forEach { group ->
                        val groupItems = groupedSlots[group].orEmpty()
                        val groupCompletedCount = groupItems.count { it.isCompleted }
                        val isGroupDone = groupItems.isNotEmpty() && groupCompletedCount == groupItems.size
                        val isSelected = activeGroup == group

                        PeriodHorizontalTab(
                            group = group,
                            completedCount = groupCompletedCount,
                            totalCount = groupItems.size,
                            isCompleted = isGroupDone,
                            isSelected = isSelected,
                            onClick = { selectedGroupCode = group.code },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. КОМПАКТНАЯ СВОДНАЯ ПИЛЮЛЯ ЭТАПА + МАЛЕНЬКАЯ КНОПКА ВКЛ/ВЫКЛ И ИКОНКА НАСТРОЕК ⚙
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface.copy(alpha = 0.90f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.secondaryAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .testTag("period_summary_pill_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "◎",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.secondaryAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${activeGroupSlots.size} упр. · $groupHoldSec с сжатия",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        PocketModeControlsCompact(
                            enabled = settings.autoAdvancePeriodWorkouts,
                            delaySeconds = settings.autoAdvanceDelaySeconds,
                            onToggle = {
                                onToggleAutoAdvancePeriodWorkouts(!settings.autoAdvancePeriodWorkouts)
                            },
                            onOpenSettings = { showPlanPocketSettingsDialog = true },
                            toggleTestTag = "btn_toggle_pocket_auto_advance",
                            settingsTestTag = "btn_open_pocket_mode_settings"
                        )
                    }
                }

                if (totalSlots == 0) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("zero_slots_calm_message")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Сегодня без тренировок",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "По расписанию на сегодня сессии не назначены.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val activeGroupAllDone = activeGroupSlots.isNotEmpty() && activeGroupSlots.all { it.isCompleted }
                    val nextIncompleteInActiveGroup = activeGroupSlots.firstOrNull { !it.isCompleted }
                    val remainingInActiveGroup = activeGroupSlots.count { !it.isCompleted }
                    val completedInActiveGroup = activeGroupSlots.count { it.isCompleted }

                    // 2B. ГЛАВНАЯ КНОПКА «ПРОДОЛЖИТЬ ПЕРИОД (ОСТАЛОСЬ N УПР.)» ПРЯМО ПОД ШАПКОЙ
                    if (nextIncompleteInActiveGroup != null && !snapshot.isActiveOrPaused) {
                        val nextSlot = nextIncompleteInActiveGroup.slot
                        val nextCSec = (nextSlot.contractionMs / 1000L).toInt()
                        val nextRSec = (nextSlot.relaxationMs / 1000L).toInt()
                        Button(
                            onClick = {
                                onSelectSlot(nextIncompleteInActiveGroup)
                                onStartSlot(nextIncompleteInActiveGroup)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = palette.onPrimaryAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("btn_continue_period_next_workout")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = if (completedInActiveGroup == 0) {
                                            "Начать период «${activeGroup.titleRu}» (осталось $remainingInActiveGroup упр.)"
                                        } else {
                                            "Продолжить период (осталось $remainingInActiveGroup упр.)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val nextSetsPrefix = if (nextSlot.setsCount > 1) "${nextSlot.setsCount} подх. × " else ""
                                    Text(
                                        text = "Следующее: ${nextSlot.titleRu} · $nextSetsPrefix${nextSlot.repetitions} × (${nextCSec}с / ${nextRSec}с)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.onPrimaryAccent.copy(alpha = 0.88f),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Запустить следующее упражнение периода",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    if (activeGroupAllDone) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.successAccent.copy(alpha = 0.15f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, palette.successAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .testTag("group_completed_banner_${activeGroup.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.successAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${activeGroup.titleRu}: все 3 тренировки выполнены",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.successAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // 3. СПИСОК ИЗ 3 ОБЯЗАТЕЛЬНЫХ ТРЕНИРОВОК ВЫБРАННОГО ЭТАПА
                    androidx.compose.runtime.key(activeGroup) {
                        val currentGroup = activeGroup
                        val itemsForGroup = groupedSlots[currentGroup].orEmpty()
                        val remainingInGroup = itemsForGroup.count { !it.isCompleted }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsForGroup.forEachIndexed { index, item ->
                                PeriodWorkoutCard(
                                    stepNumber = index + 1,
                                    item = item,
                                    remainingInGroup = remainingInGroup,
                                    isSelected = snapshot.protocol.id == item.slot.id,
                                    isSessionLocked = snapshot.isActiveOrPaused,
                                    onOpenSettings = {
                                        onSelectSlot(item)
                                        editingMandatorySlotId = item.slot.id
                                    },
                                    onStartSlot = {
                                        onSelectSlot(item)
                                        onStartSlot(item)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else if (selectedMode == "free") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editingTemplate != null) {
                    FreeTemplateEditorCard(
                        template = editingTemplate,
                        onDismiss = { editingSlotIndex = null },
                        onSave = { updated ->
                            onSaveFreeTemplate(updated)
                            editingSlotIndex = null
                        }
                    )
                }

                FreeIntervalTemplatesSection(
                    templates = freeTemplates,
                    isSessionLocked = snapshot.isActiveOrPaused,
                    onStartTemplate = onStartFreeTemplate,
                    onEditTemplate = { template -> editingSlotIndex = template.slotIndex }
                )
            }
        } else {
            WorkoutConstructorTabContent(
                programs = customPrograms,
                onStartProgram = onStartCustomProgram,
                onSaveProgram = onSaveCustomProgram,
                onDeleteProgram = onDeleteCustomProgram,
                onDuplicateProgram = onDuplicateCustomProgram,
                onReorderPrograms = onReorderCustomPrograms
            )
        }

        // 4. ТРИ ДОПОЛНИТЕЛЬНЫХ УПРАЖНЕНИЯ В ТОМ ЖЕ ЕДИНОМ СТИЛЕ КАРТОЧЕК С КНОПКОЙ PLAY
        if (selectedMode == "scheduled") {
            ExtraWorkoutsSection(
                locked = snapshot.isActiveOrPaused,
                completedExtraPresetIds = settings.completedExtraPresetIdsCycle,
                customExtraPresetCycles = settings.customExtraPresetCycles,
                customExtraPresetConfigs = settings.customExtraPresetConfigs,
                onUpdateExtraPresetCycles = { slotIdx, newReps ->
                    val resolvedCfg = com.example.data.ExtraWorkoutPresets.resolveConfigFor(
                        slotIndex = slotIdx,
                        customCycles = settings.customExtraPresetCycles,
                        customConfigs = settings.customExtraPresetConfigs
                    ).copy(repetitions = newReps)
                    onUpdateExtraPresetConfig(resolvedCfg)
                },
                onUpdateExtraPresetConfig = { cfg ->
                    onUpdateExtraPresetConfig(cfg)
                },
                onStart = onStartFreeTemplate,
                onStartWithSets = { template, setsCount, restBetweenSetsMs ->
                    onStartExtraPreset(template, setsCount, restBetweenSetsMs)
                }
            )

            // 5. КНОПКА-ПЛАШКА «✨ Конструктор упражнений  ›»
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.secondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable { selectedMode = "constructor" }
                    .testTag("btn_open_workout_constructor_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "✨",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.secondaryAccent
                        )
                        Text(
                            text = "Конструктор упражнений",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.secondaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "›",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 6. Нижний переключатель режимов (Расписание / Интервалы / Конструктор)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.outline.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                .testTag("plan_mode_switcher")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompactModeChip(
                    title = "Расписание",
                    selected = selectedMode == "scheduled",
                    onClick = { selectedMode = "scheduled" },
                    testTag = "plan_tab_scheduled",
                    modifier = Modifier.weight(1f)
                )
                CompactModeChip(
                    title = "Интервалы",
                    selected = selectedMode == "free",
                    onClick = { selectedMode = "free" },
                    testTag = "plan_tab_free",
                    modifier = Modifier.weight(1f)
                )
                CompactModeChip(
                    title = "Конструктор",
                    selected = selectedMode == "constructor",
                    onClick = { selectedMode = "constructor" },
                    testTag = "plan_tab_constructor",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Крупная карточка периода дня («Утро 3 / 3», «Обед 3 / 3», «Вечер 2 / 3») с иконкой слева.
 */
@Composable
private fun PeriodHorizontalTab(
    group: PlanGroup,
    completedCount: Int,
    totalCount: Int,
    isCompleted: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current

    val backgroundBrush = when {
        isSelected && !isCompleted -> Brush.horizontalGradient(
            listOf(
                palette.secondaryAccent.copy(alpha = 0.28f),
                palette.primaryAccent.copy(alpha = 0.20f)
            )
        )
        isCompleted -> Brush.verticalGradient(
            listOf(
                palette.successAccent.copy(alpha = 0.22f),
                palette.successAccent.copy(alpha = 0.14f)
            )
        )
        else -> Brush.verticalGradient(
            listOf(palette.surface, palette.surfaceElevated)
        )
    }

    val borderColor = when {
        isSelected && !isCompleted -> palette.secondaryAccent
        isCompleted -> palette.successAccent.copy(alpha = 0.75f)
        isSelected -> palette.successAccent
        else -> palette.outline.copy(alpha = 0.35f)
    }

    val iconColor = when {
        isCompleted -> palette.successAccent
        isSelected -> palette.secondaryAccent
        else -> palette.textSecondary
    }

    val periodIconText = when (group) {
        PlanGroup.MORNING -> "🌅"
        PlanGroup.NOON -> "☀"
        PlanGroup.EVENING -> "🌙"
    }

    Box(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundBrush)
            .border(
                width = if (isSelected || isCompleted) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .semantics {
                contentDescription = "${group.titleRu}: выполнено $completedCount из $totalCount" +
                    if (isCompleted) ", завершено" else ""
            }
            .testTag("plan_group_tab_${group.code}"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = periodIconText,
                fontSize = 18.sp,
                color = iconColor
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = group.titleRu,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$completedCount / $totalCount",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if (isCompleted) palette.successAccent else palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Компактная горизонтальная карточка одной из 3 обязательных тренировок («Быстрая тренировка», «Силовой контроль», «Выносливость»):
 * - При нажатии на саму карточку / название открывается окно упражнения с настройками количества повторов и выбором периода сохранения;
 * - При нажатии на квадратную кнопку `▶` справа тренировка запускается сразу без открытия настроек!
 */
@Composable
private fun PeriodWorkoutCard(
    stepNumber: Int,
    item: DailySlotWithCompletion,
    remainingInGroup: Int = 0,
    isSelected: Boolean,
    isSessionLocked: Boolean,
    onOpenSettings: () -> Unit,
    onStartSlot: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    val slot = item.slot
    val cSec = (slot.contractionMs / 1000L).toInt()
    val rSec = (slot.relaxationMs / 1000L).toInt()
    val totalSec = (slot.totalActiveDurationMs / 1000L).toInt()
    val isLockedByTriad = item.isCompleted

    val iconSymbol = when {
        isLockedByTriad -> "✓"
        cSec <= 2 -> "⚡"
        cSec in 3..15 -> "🏋"
        else -> "∞"
    }

    val cardBg = when {
        isLockedByTriad -> palette.successAccent.copy(alpha = 0.14f)
        isSelected -> palette.primaryAccent.copy(alpha = 0.14f)
        else -> palette.surfaceElevated
    }

    val borderColor = when {
        isLockedByTriad -> palette.successAccent.copy(alpha = 0.60f)
        isSelected -> palette.primaryAccent.copy(alpha = 0.70f)
        else -> palette.primaryAccent.copy(alpha = 0.38f)
    }

    val badgeCircleBg = when {
        isLockedByTriad -> palette.successAccent.copy(alpha = 0.22f)
        else -> palette.primaryAccent.copy(alpha = 0.18f)
    }

    val badgeCircleBorder = when {
        isLockedByTriad -> palette.successAccent.copy(alpha = 0.65f)
        else -> palette.primaryAccent.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(enabled = !isSessionLocked) {
                onOpenSettings()
            }
            .testTag("daily_slot_${slot.assignmentId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Левый круглый бейдж
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(badgeCircleBg)
                    .border(1.5.dp, badgeCircleBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = iconSymbol,
                    fontSize = if (iconSymbol == "∞") 20.sp else 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isLockedByTriad) palette.successAccent else palette.primaryAccent
                )
            }

            // Центральная колонка: Название + Формула `[N подх. × ]100 × (1с / 1с)`
            val setsPrefix = if (slot.setsCount > 1) "${slot.setsCount} подх. × " else ""
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = slot.titleRu,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isLockedByTriad && remainingInGroup > 0) {
                        "$setsPrefix${slot.repetitions} × (${cSec}с / ${rSec}с) · Закрыто"
                    } else {
                        "$setsPrefix${slot.repetitions} × (${cSec}с / ${rSec}с)"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLockedByTriad) palette.successAccent else palette.secondaryAccent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Правая часть: Время `⏱ 3:20` + Кнопка `▶` / `✓`
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "⏱ ${formatSecondsMinSec(totalSec)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )

                val actionBtnBg = if (isLockedByTriad) {
                    palette.surface.copy(alpha = 0.75f)
                } else {
                    palette.primaryAccent.copy(alpha = 0.26f)
                }
                val actionBtnBorder = if (isLockedByTriad) {
                    palette.primaryAccent.copy(alpha = 0.45f)
                } else {
                    palette.primaryAccent.copy(alpha = 0.80f)
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(actionBtnBg)
                        .border(1.5.dp, actionBtnBorder, RoundedCornerShape(12.dp))
                        .clickable(enabled = !isSessionLocked && !isLockedByTriad) {
                            onStartSlot()
                        }
                        .testTag("btn_start_slot_${slot.assignmentId}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLockedByTriad) {
                        Text(
                            text = "✓",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.primaryAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Начать тренировку",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Диалог настроек обязательного упражнения (открывается при нажатии на название/карточку упражнения):
 * - Позволяет изменить ВСЕ параметры упражнения:
 *   1) Количество подходов (1–20);
 *   2) Отдых между подходами в секундах (0–180 с);
 *   3) Количество повторов (сжиманий) в подходе (1–500);
 *   4) Время сжатия / удержания в секундах (1–120 с);
 *   5) Время отдыха / расслабления в секундах (1–120 с);
 * - При нажатии «Сохранить…» открывает шаг подтверждения с выбором области сохранения:
 *   1) Только на этот период сегодня («Утро», «Обед» или «Вечер»);
 *   2) На сегодня для всех периодов (Утро, Обед и Вечер);
 *   3) Постоянно для этого периода (на сегодня и следующие дни);
 *   4) Постоянно для всех периодов дня (Утро, Обед и Вечер).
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
                    // Сводка параметров упражнения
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
                                    value = "$parsedSets",
                                    accent = palette.primaryAccent,
                                    modifier = Modifier.weight(0.8f)
                                )
                                WorkoutMetricMiniTile(
                                    label = "Сжатие",
                                    value = "${parsedCSec} с",
                                    accent = palette.primaryAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                WorkoutMetricMiniTile(
                                    label = "Отдых",
                                    value = "${parsedRSec} с",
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
                                    if (parsedSets > 1) " (отдых между подходами: ${parsedRestSetsSec} с)" else "",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }
                    }

                    // 1. Количество подходов (1–20)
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

                    // 2. Отдых между подходами (показывается, когда подходов > 1 или редактируется)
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

                    // 3. Количество повторов (сжиманий) в подходе (1–500)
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

                    // 4. Время сжатия и время отдыха (1–120 сек)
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
                // Шаг выбора области сохранения: на сегодня (конкретный период или Утро+Обед+Вечер) либо постоянно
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

@Composable
private fun ExerciseParameterStepperSection(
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
 * Три дополнительных упражнения («Быстрые сокращения», «Силовые сокращения», «Длительные удержания»)
 * в том же компактном горизонтальном дизайне карточек, что и основные упражнения:
 * - При нажатии на саму карточку / название открывается окно настроек упражнения со всеми параметрами (подходы, отдых между подходами, повторы, сжатие, отдых) и кнопкой запуска;
 * - При нажатии на квадратную кнопку `▶` справа упражнение запускается сразу без открытия настроек.
 * Если пользователь прошёл быструю тренировку (1с/1с), она закрывается до тех пор, пока не будут пройдены остальные две.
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
                    // Левый круглый бейдж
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

                    // Центральная колонка: Название + Формула `[N подх. × ]90 × (1с / 1с)`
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

                    // Правая часть: Время `⏱ 3:00` + Кнопка `▶` / `✓`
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
 * Окно настроек дополнительного упражнения (открывается при нажатии на название/карточку дополнительного упражнения):
 * - Позволяет изменить ВСЕ параметры упражнения:
 *   1) Количество подходов (1–20);
 *   2) Отдых между подходами в секундах (0–180 с);
 *   3) Количество повторов (сжиманий) в подходе (1–maxReps);
 *   4) Время сжатия / удержания в секундах (1–120 с);
 *   5) Время отдыха / расслабления в секундах (1–120 с);
 * - Позволяет сохранить настройки или сразу запустить упражнение кнопкой «Запустить упражнение сейчас».
 */
@Composable
private fun ExtraExerciseSettingsDialog(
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
                            value = "$parsedSets",
                            accent = palette.primaryAccent,
                            modifier = Modifier.weight(0.8f)
                        )
                        WorkoutMetricMiniTile(
                            label = "Сжатие",
                            value = "${parsedCSec} с",
                            accent = palette.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        WorkoutMetricMiniTile(
                            label = "Отдых",
                            value = "${parsedRSec} с",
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
                            if (parsedSets > 1) " (отдых между подходами: ${parsedRestSetsSec} с)" else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
            }

            // 1. Количество подходов (1–20)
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

            // 2. Отдых между подходами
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

            // 3. Количество повторов в подходе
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

            // 4. Время сжатия и время отдыха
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

@Composable
private fun CompactModeChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val bgColor = if (selected) palette.primaryAccent else palette.surfaceElevated
    val contentColor = if (selected) palette.onPrimaryAccent else palette.textSecondary

    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Секция «Мои интервалы» с 5 сохраняемыми шаблонами.
 */
@Composable
fun FreeIntervalTemplatesSection(
    templates: List<FreeIntervalTemplateEntity>,
    isSessionLocked: Boolean,
    onStartTemplate: (FreeIntervalTemplateEntity) -> Unit,
    onEditTemplate: (FreeIntervalTemplateEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .testTag("free_interval_templates_section"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Мои интервалы (5 шаблонов)",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("free_intervals_disclaimer_caption")
            ) {
                Text(
                    text = "Ваши интервалы. Приложение не оценивает подходящую нагрузку",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryAccent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            if (isSessionLocked) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.warningAccent.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = palette.warningAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Сейчас уже выполняется или стоит на паузе другая тренировка.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            templates.forEach { template ->
                val calc = calculateFreeCycles(
                    targetMinutes = template.targetDurationMinutes,
                    targetSeconds = template.targetDurationSeconds,
                    contractionSec = template.contractionSec,
                    relaxationSec = template.relaxationSec
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceElevated)
                        .border(
                            width = 1.dp,
                            color = if (calc.isValid) palette.outline.copy(alpha = 0.30f) else palette.errorAccent.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp)
                        .testTag("free_template_card_${template.slotIndex}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPillBadge(
                            text = "#${template.slotIndex + 1}",
                            accentColor = palette.secondaryAccent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WorkoutMetricMiniTile(
                            label = "Удержание",
                            value = "${template.contractionSec} сек",
                            accent = palette.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        WorkoutMetricMiniTile(
                            label = "Отдых",
                            value = "${template.relaxationSec} сек",
                            accent = palette.secondaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = calc.summaryRu,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (calc.isValid) palette.secondaryAccent else palette.errorAccent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("free_template_summary_${template.slotIndex}")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onStartTemplate(template) },
                            enabled = !isSessionLocked && calc.isValid && template.isValid,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = palette.onPrimaryAccent,
                                disabledContainerColor = palette.disabledContainer,
                                disabledContentColor = palette.disabledContent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 40.dp)
                                .testTag("btn_start_free_${template.slotIndex}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Начать", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { onEditTemplate(template) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .testTag("btn_edit_free_${template.slotIndex}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Изменить",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Редактор шаблона «Мои интервалы».
 */
@Composable
private fun FreeTemplateEditorCard(
    template: FreeIntervalTemplateEntity,
    onDismiss: () -> Unit,
    onSave: (FreeIntervalTemplateEntity) -> Unit
) {
    val palette = LocalVelarisPalette.current

    var nameInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.name) }
    var minutesInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.targetDurationMinutes.toString()) }
    var secondsInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.targetDurationSeconds.toString()) }
    var contractionInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.contractionSec.toString()) }
    var relaxationInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.relaxationSec.toString()) }
    var showUnsavedConfirm by rememberSaveable(template.slotIndex) { mutableStateOf(false) }

    val parsedMin = minutesInput.trim().toIntOrNull()
    val parsedSec = secondsInput.trim().toIntOrNull()
    val parsedCon = contractionInput.trim().toIntOrNull()
    val parsedRel = relaxationInput.trim().toIntOrNull()

    val nameError = if (nameInput.trim().isEmpty()) "Введите название шаблона" else null
    val minutesError = when {
        parsedMin == null -> "Укажите целое число минут (0–90)"
        parsedMin !in 0..90 -> "Минуты должны быть от 0 до 90"
        else -> null
    }
    val secondsError = when {
        parsedSec == null -> "Укажите секунды (0–59)"
        parsedSec !in 0..59 -> "Секунды должны быть от 0 до 59"
        else -> null
    }
    val contractionError = when {
        parsedCon == null -> "Укажите секунды удержания (1–120)"
        parsedCon !in 1..120 -> "Удержание должно быть от 1 до 120 секунд"
        else -> null
    }
    val relaxationError = when {
        parsedRel == null -> "Укажите секунды отдыха (1–120)"
        parsedRel !in 1..120 -> "Отдых должен быть от 1 до 120 секунд"
        else -> null
    }

    val calc = calculateFreeCycles(
        targetMinutes = parsedMin ?: -1,
        targetSeconds = parsedSec ?: -1,
        contractionSec = parsedCon ?: -1,
        relaxationSec = parsedRel ?: -1
    )

    val fieldError = nameError ?: minutesError ?: secondsError ?: contractionError ?: relaxationError
    val isFormValid = fieldError == null && calc.isValid

    val hasUnsavedChanges = nameInput.trim() != template.name ||
        minutesInput.trim() != template.targetDurationMinutes.toString() ||
        secondsInput.trim() != template.targetDurationSeconds.toString() ||
        contractionInput.trim() != template.contractionSec.toString() ||
        relaxationInput.trim() != template.relaxationSec.toString()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .border(1.5.dp, palette.primaryAccent, RoundedCornerShape(18.dp))
            .testTag("free_template_editor_dialog"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Настройка шаблона ${template.slotIndex + 1}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = nameInput,
                onValueChange = {
                    nameInput = it
                    showUnsavedConfirm = false
                },
                label = { Text("Название шаблона") },
                isError = nameError != null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_template_name_input")
            )

            Text(
                text = "Желаемая продолжительность (до 90 минут):",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = minutesInput,
                    onValueChange = {
                        minutesInput = it.filter { ch -> ch.isDigit() }.take(3)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Мин (0–90)") },
                    isError = minutesError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_minutes_input")
                )
                OutlinedTextField(
                    value = secondsInput,
                    onValueChange = {
                        secondsInput = it.filter { ch -> ch.isDigit() }.take(2)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Сек (0–59)") },
                    isError = secondsError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_seconds_input")
                )
            }

            Text(
                text = "Интервалы одного цикла (в секундах):",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = contractionInput,
                    onValueChange = {
                        contractionInput = it.filter { ch -> ch.isDigit() }.take(3)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Удержание (с)") },
                    isError = contractionError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_contraction_input")
                )
                OutlinedTextField(
                    value = relaxationInput,
                    onValueChange = {
                        relaxationInput = it.filter { ch -> ch.isDigit() }.take(3)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Отдых (с)") },
                    isError = relaxationError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_relaxation_input")
                )
            }

            val displayMessage = fieldError ?: calc.summaryRu
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isFormValid) {
                    palette.primaryAccent.copy(alpha = 0.16f)
                } else {
                    palette.errorAccent.copy(alpha = 0.18f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (isFormValid) "free_template_calc_preview" else "free_template_validation_error")
            ) {
                Text(
                    text = displayMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFormValid) palette.secondaryAccent else palette.errorAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp)
                )
            }

            if (showUnsavedConfirm && hasUnsavedChanges) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.warningAccent.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unsaved_changes_confirm_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "В шаблоне есть несохранённые изменения. Закрыть без сохранения?",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showUnsavedConfirm = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                            ) {
                                Text("Остаться", color = palette.textPrimary)
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.errorAccent,
                                    contentColor = palette.onPrimaryAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_discard_unsaved_template")
                            ) {
                                Text("Сбросить", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (hasUnsavedChanges) {
                            showUnsavedConfirm = true
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .testTag("btn_cancel_free_template")
                ) {
                    Text("Отмена", color = palette.textPrimary)
                }

                Button(
                    onClick = {
                        if (isFormValid && parsedMin != null && parsedSec != null && parsedCon != null && parsedRel != null) {
                            onSave(
                                template.copy(
                                    name = nameInput.trim(),
                                    targetDurationMinutes = parsedMin,
                                    targetDurationSeconds = parsedSec,
                                    contractionSec = parsedCon,
                                    relaxationSec = parsedRel,
                                    isConfigured = true
                                )
                            )
                        }
                    },
                    enabled = isFormValid,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent,
                        disabledContainerColor = palette.disabledContainer,
                        disabledContentColor = palette.disabledContent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .testTag("btn_save_free_template")
                ) {
                    Text("Сохранить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Компактная пара кнопок для «Карманного режима (Автоперехода)»:
 * 1) Маленькая аккуратная кнопка включения/выключения («Авто: ВКЛ» / «Авто: ВЫКЛ»);
 * 2) Маленькая иконка настроек (⚙) рядом, открывающая окно подробных настроек.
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
        // Маленькая кнопка Включить / Выключить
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

        // Маленькая иконка настроек рядышком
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
 * Открывается по нажатию на маленькую иконку настроек (⚙) рядом с кнопкой Вкл/Выкл.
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
                // Заголовок окна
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

                // 1. Переключатель автоперехода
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

                // 2. Через сколько секунд запускать следующее упражнение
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

                // 3. Раздельные настройки вибрации: при сжатии/разжатии vs перед следующим упражнением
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

                        // Переключатель 1: Вибрация при сжатии и разжатии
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

                        // Переключатель 2: Вибрация перед следующим упражнением и при завершении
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

