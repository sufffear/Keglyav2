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
