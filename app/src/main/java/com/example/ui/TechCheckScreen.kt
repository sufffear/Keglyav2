package com.example.ui

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.ui.window.DialogProperties
import com.example.data.AudioHardwareStatus
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.PhaseType
import com.example.domain.RunStatus
import com.example.domain.WorkoutDifficulty
import com.example.service.PeriodAutoAdvanceState
import com.example.ui.theme.LocalVelarisPalette
import java.util.Locale

private val MAIN_NAV_DESTINATIONS = listOf(
    VelarisNavDestination.HOME,
    VelarisNavDestination.PLAN,
    VelarisNavDestination.PROGRESS,
    VelarisNavDestination.OPORA,
    VelarisNavDestination.SETTINGS
)

private fun resolveRingColor(status: RunStatus, currentPhase: PhaseType, palette: com.example.ui.theme.VelarisPalette): Color = when (status) {
    RunStatus.IDLE -> palette.outline
    RunStatus.PREPARING -> palette.phasePrepAccent
    RunStatus.RUNNING -> if (currentPhase == PhaseType.CONTRACTION) {
        palette.phaseHoldAccent
    } else {
        palette.phaseRelaxAccent
    }
    RunStatus.PAUSED,
    RunStatus.INTERRUPTED -> palette.phasePauseAccent
    RunStatus.COMPLETED -> palette.successAccent
    RunStatus.STOPPED -> palette.errorAccent
}

/**
 * Изолированное кольцо таймера active workout.
 * Обновление frameNowMs через withInfiniteAnimationFrameMillis происходит только внутри этого компонента,
 * предотвращая рекомпозицию верхнеуровневых экранов и карточек каждый кадр (60/120 FPS).
 */
@Composable
fun ActiveWorkoutTimerRing(
    snapshot: PhaseEngineSnapshot,
    palette: com.example.ui.theme.VelarisPalette,
    modifier: Modifier = Modifier
) {
    var frameTime by remember { mutableLongStateOf(0L) }
    val running = snapshot.status == RunStatus.PREPARING || snapshot.status == RunStatus.RUNNING
    LaunchedEffect(running) {
        if (running) {
            while (true) withInfiniteAnimationFrameMillis { frameTime = SystemClock.elapsedRealtime() }
        }
    }
    val displayWholeSeconds = snapshot.computeDisplayWholeSeconds(snapshot.snapshotElapsedRealtimeMs)
    val ringColor = resolveRingColor(snapshot.status, snapshot.currentPhase, palette)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .padding(6.dp)
                .testTag("smooth_timer_ring"),
            contentAlignment = Alignment.Center
        ) {
            val trackColor = palette.surfaceElevated
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 14.dp.toPx()
                val glowStrokePx = 22.dp.toPx()
                val diameter = size.minDimension - glowStrokePx
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                val sweep = 360f * snapshot.computeVisualRingProgress(frameTime)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Мягкое внешнее свечение активной дуги
                if (sweep > 0.5f) {
                    drawArc(
                        color = ringColor.copy(alpha = 0.18f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = glowStrokePx, cap = StrokeCap.Round)
                    )
                }

                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            Column(
                modifier = Modifier.padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = String.format(Locale.US, "%d", displayWholeSeconds),
                    style = MaterialTheme.typography.displayMedium.merge(
                        TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontFeatureSettings = "tnum"
                        )
                    ),
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("timer_whole_seconds")
                )
                Text(
                    text = "секунд",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )

                val breathingCue = when (snapshot.status) {
                    RunStatus.PREPARING -> "Вдох перед стартом"
                    RunStatus.RUNNING -> if (snapshot.currentPhase == PhaseType.CONTRACTION) {
                        "↑ Плавный выдох"
                    } else {
                        "↓ Спокойный вдох"
                    }
                    else -> null
                }
                if (breathingCue != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ringColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = breathingCue,
                            style = MaterialTheme.typography.labelSmall,
                            color = ringColor,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("timer_breathing_cue")
                        )
                    }
                }
            }
        }

        if (snapshot.isCustomProgram && snapshot.currentBlockName.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.primaryAccent.copy(alpha = 0.18f)
            ) {
                Text(
                    text = snapshot.currentBlockName,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primaryAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Компактная 2-колоночная сетка показателей под кольцом таймера без перекрытия дуги
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (snapshot.totalSets > 1) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceElevated,
                    modifier = Modifier
                        .weight(0.85f)
                        .border(1.dp, palette.primaryAccent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Подход",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "${snapshot.currentSet} из ${snapshot.totalSets}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("timer_current_set_text")
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, palette.secondaryAccent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Повторение",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Цикл ${snapshot.currentRepetition} из ${snapshot.totalRepetitions}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, palette.outline.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Осталось всего",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = formatDurationCompact(snapshot.remainingActiveMs),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Корневой экран приложения Velaris (Итерация v1.4, версия 0.7.0-v1.4, versionCode 7).
 * Реализует:
 * - 4 основных раздела в нижней навигации: Главная, Тренировки, Книга, Настройки;
 * - отдельный экран активной тренировки (WORKOUT) и компактную плашку текущей тренировки над нижней панелью;
 * - отсутствие технического шума на пользовательских экранах (вся диагностика в «Настройки → Диагностика»);
 * - спокойную однотонную поверхность чтения без горного силуэта и ярких градиентов под текстом.
 */
@Composable
fun TechCheckScreen(
    viewModel: TechCheckViewModel,
    modifier: Modifier = Modifier
) {
    val buildInfo by viewModel.buildInfo.collectAsStateWithLifecycle()
    val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val snapshot by viewModel.engineSnapshot.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val hardwareStatus by viewModel.hardwareStatus.collectAsStateWithLifecycle()
    val audioDiagnostics by viewModel.audioDiagnostics.collectAsStateWithLifecycle()
    val eventLog by viewModel.eventLog.collectAsStateWithLifecycle()
    val isWakeLockHeld by viewModel.isWakeLockHeld.collectAsStateWithLifecycle()
    val isServiceForeground by viewModel.isServiceForeground.collectAsStateWithLifecycle()
    val dailySlots by viewModel.dailySlots.collectAsStateWithLifecycle()
    val freeTemplates by viewModel.freeTemplates.collectAsStateWithLifecycle()
    val customPrograms by viewModel.customPrograms.collectAsStateWithLifecycle()
    val isZeroSlotDemoMode by viewModel.isZeroSlotDemoMode.collectAsStateWithLifecycle()
    val demoCompletionsCount by viewModel.demoCompletionsCount.collectAsStateWithLifecycle()
    val muscleBalanceState by viewModel.muscleBalanceState.collectAsStateWithLifecycle()
    val realCompletionsCount by viewModel.realCompletionsCount.collectAsStateWithLifecycle()
    val weeklyOverview by viewModel.weeklyOverview.collectAsStateWithLifecycle()
    val storyState by viewModel.storyState.collectAsStateWithLifecycle()
    val pendingRestorePreview by viewModel.pendingRestorePreview.collectAsStateWithLifecycle()
    val backupOperationBanner by viewModel.backupOperationBanner.collectAsStateWithLifecycle()
    val backupErrorMessage by viewModel.backupErrorMessage.collectAsStateWithLifecycle()
    val lastCompletedDifficulty by viewModel.lastCompletedSlotDifficulty.collectAsStateWithLifecycle()
    val celebratedMilestone by viewModel.celebratedMilestone.collectAsStateWithLifecycle()
    val databaseErrorMessage by viewModel.databaseErrorMessage.collectAsStateWithLifecycle()
    val periodAutoAdvanceState by viewModel.periodAutoAdvanceState.collectAsStateWithLifecycle()

    val palette = LocalVelarisPalette.current
    val animatorsEnabled = remember {
        runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    }

    // Стабилизированный срез состояния таймера (обновляется не чаще 1 раза в секунду вместо 20 Гц / каждые 50 мс)
    // для экранов Главная, Тренировки и Настройки, где не требуется 60fps отрисовка кольца таймера.
    val screenSnapshot by remember {
        derivedStateOf {
            snapshot.copy(
                snapshotElapsedRealtimeMs = 0L,
                phaseRemainingMs = ((snapshot.phaseRemainingMs + 999L) / 1000L) * 1000L,
                prepRemainingMs = ((snapshot.prepRemainingMs + 999L) / 1000L) * 1000L,
                remainingActiveMs = ((snapshot.remainingActiveMs + 999L) / 1000L) * 1000L,
                confirmedActiveMs = (snapshot.confirmedActiveMs / 1000L) * 1000L,
                confirmedHoldMs = (snapshot.confirmedHoldMs / 1000L) * 1000L,
                lastSchedulerDriftMs = 0L,
                maxSchedulerDriftMs = 0L
            )
        }
    }

    // Системная кнопка «Назад» предсказуемо возвращает пользователя без потери активного подхода
    BackHandler(enabled = currentDestination != VelarisNavDestination.HOME) {
        if (currentDestination == VelarisNavDestination.DIAGNOSTICS) {
            viewModel.navigateTo(VelarisNavDestination.SETTINGS)
        } else {
            viewModel.navigateTo(VelarisNavDestination.HOME)
        }
    }

    // Единый диалог подтверждения остановки (открывается поверх любого экрана, если запрошена остановка)
    if (snapshot.isStopDialogVisible) {
        StopWorkoutConfirmDialog(
            onStayPaused = { viewModel.cancelStopDialog() },
            onConfirmStop = { viewModel.confirmStopDemo() }
        )
    }

    val isReaderScreen = currentDestination == VelarisNavDestination.READER
    val showCompactWorkoutBar = snapshot.isActiveOrPaused && currentDestination != VelarisNavDestination.WORKOUT

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = if (isReaderScreen) palette.readerSurface else palette.backgroundTop,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.outline.copy(alpha = 0.45f))
                )
                if (showCompactWorkoutBar) {
                    CompactActiveWorkoutBar(
                        snapshot = snapshot,
                        onPauseWorkout = { viewModel.pauseDemo() },
                        onResumeWorkout = { viewModel.resumeDemo() },
                        onReturnToWorkout = { viewModel.navigateTo(VelarisNavDestination.WORKOUT) }
                    )
                }

                NavigationBar(
                    containerColor = palette.surface,
                    contentColor = palette.textPrimary,
                    tonalElevation = 0.dp,
                    modifier = Modifier.testTag("velaris_bottom_nav")
                ) {
                    MAIN_NAV_DESTINATIONS.forEach { dest ->
                        val selected = currentDestination == dest ||
                            (dest == VelarisNavDestination.SETTINGS && currentDestination == VelarisNavDestination.DIAGNOSTICS) ||
                            (dest == VelarisNavDestination.PLAN && currentDestination == VelarisNavDestination.WORKOUT)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.navigateTo(dest) },
                            icon = {
                                Icon(
                                    imageVector = when (dest) {
                                        VelarisNavDestination.HOME -> Icons.Default.Home
                                        VelarisNavDestination.PLAN -> Icons.Default.CalendarMonth
                                        VelarisNavDestination.PROGRESS -> Icons.Default.Timeline
                                        VelarisNavDestination.READER, VelarisNavDestination.OPORA -> Icons.AutoMirrored.Filled.MenuBook
                                        VelarisNavDestination.SETTINGS -> Icons.Default.Settings
                                        else -> Icons.Default.Home
                                    },
                                    contentDescription = dest.titleRu
                                )
                            },
                            label = {
                                Text(
                                    text = dest.titleRu,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = palette.onPrimaryAccent,
                                selectedTextColor = palette.primaryAccent,
                                indicatorColor = palette.primaryAccent,
                                unselectedIconColor = palette.textSecondary,
                                unselectedTextColor = palette.textSecondary
                            ),
                            modifier = Modifier.testTag("nav_${dest.id}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val bgModifier = if (isReaderScreen) {
            Modifier.background(palette.readerSurface)
        } else {
            Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.backgroundTop,
                        palette.backgroundMid,
                        palette.backgroundBottom
                    )
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(bgModifier)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            androidx.compose.runtime.key(currentDestination) {
                val destination = currentDestination
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .verticalScroll(scrollState)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Спокойный горный силуэт показывается на основных экранах, но НЕ на экране чтения книги
                    if (destination != VelarisNavDestination.READER) {
                        VelarisMountainHeader(
                            subtitleRu = destination.titleRu,
                            isDemoActive = !settings.isRealProgramEnabled
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 0.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (databaseErrorMessage != null) {
                            DatabaseWarningBanner(message = databaseErrorMessage!!)
                        }

                        when (destination) {
                            VelarisNavDestination.HOME,
                            VelarisNavDestination.READER -> {
                                VelarisHomeScreen(
                                    snapshot = screenSnapshot,
                                    settings = settings,
                                    dailySlots = dailySlots,
                                    freeTemplates = freeTemplates,
                                    weeklyOverview = weeklyOverview,
                                    muscleBalanceState = muscleBalanceState,
                                    storyState = storyState,
                                    onOpenWorkout = { viewModel.navigateTo(VelarisNavDestination.WORKOUT) },
                                    onStartNextSlot = { slot -> viewModel.startSlotAndOpenWorkout(slot) },
                                    onUpdateMandatorySlotRepetitions = { slot, reps, scope ->
                                        viewModel.updateMandatorySlotRepetitions(slot, reps, scope)
                                    },
                                    onUpdateMandatorySlotParameters = { slot, cMs, rMs, reps, sets, restMs, scope ->
                                        viewModel.updateMandatorySlotParameters(
                                            targetSlot = slot,
                                            newContractionMs = cMs,
                                            newRelaxationMs = rMs,
                                            newRepetitions = reps,
                                            newSetsCount = sets,
                                            newRestBetweenSetsMs = restMs,
                                            scope = scope
                                        )
                                    },
                                    onStartFreeTemplate = { template -> viewModel.startFreeWorkoutAndOpenWorkout(template) },
                                    onOpenPlan = { viewModel.navigateTo(VelarisNavDestination.PLAN) },
                                    onOpenProgress = { viewModel.navigateTo(VelarisNavDestination.PROGRESS) },
                                    onOpenReader = { viewModel.navigateTo(VelarisNavDestination.HOME) },
                                    onSelectOverviewDay = { dateStr -> viewModel.selectWeeklyOverviewDate(dateStr) },
                                    onToggleFreezeDate = { dateStr -> viewModel.toggleFreezeDate(dateStr) },
                                    onStartStreakRescueBlitz = { viewModel.startStreakRescueBlitzAndOpenWorkout() },
                                    celebratedMilestone = celebratedMilestone,
                                    onTriggerMilestoneSalute = { m -> viewModel.triggerMilestoneSalute(m) },
                                    onDismissMilestoneSalute = { viewModel.dismissMilestoneSalute() },
                                    onPinPsychologyTile = { num -> viewModel.pinPsychologyTile(num) },
                                    onToggleFavoritePsychologyTile = { num -> viewModel.toggleFavoritePsychologyTile(num) },
                                    onMarkPsychologyTileRead = { num -> viewModel.markPsychologyTileRead(num) },
                                    onToggleAutoAdvancePeriodWorkouts = { enabled ->
                                        viewModel.setAutoAdvancePeriodWorkouts(enabled)
                                    },
                                    onSetAutoAdvanceDelaySeconds = { sec ->
                                        viewModel.setAutoAdvanceDelaySeconds(sec)
                                    },
                                    onTogglePhaseVibration = { enabled ->
                                        viewModel.setVibrationEnabled(enabled)
                                    },
                                    onToggleTransitionVibration = { enabled ->
                                        viewModel.setTransitionVibrationEnabled(enabled)
                                    }
                                )
                            }

                            VelarisNavDestination.PLAN -> {
                                VelarisPlanScreen(
                                    snapshot = screenSnapshot,
                                    settings = settings,
                                    dailySlots = dailySlots,
                                    freeTemplates = freeTemplates,
                                    customPrograms = customPrograms,
                                    onStartSlot = { slot -> viewModel.startSlotAndOpenWorkout(slot) },
                                    onSelectSlot = { slot -> viewModel.selectDailySlot(slot) },
                                    onUpdateMandatorySlotRepetitions = { slot, reps, scope ->
                                        viewModel.updateMandatorySlotRepetitions(slot, reps, scope)
                                    },
                                    onUpdateMandatorySlotParameters = { slot, cMs, rMs, reps, sets, restMs, scope ->
                                        viewModel.updateMandatorySlotParameters(
                                            targetSlot = slot,
                                            newContractionMs = cMs,
                                            newRelaxationMs = rMs,
                                            newRepetitions = reps,
                                            newSetsCount = sets,
                                            newRestBetweenSetsMs = restMs,
                                            scope = scope
                                        )
                                    },
                                    onStartFreeTemplate = { template -> viewModel.startFreeWorkoutAndOpenWorkout(template) },
                                    onStartExtraPreset = { template, setsCount, restBetweenSetsMs ->
                                        viewModel.startFreeWorkoutAndOpenWorkout(
                                            template = template,
                                            setsCountOverride = setsCount,
                                            restBetweenSetsMsOverride = restBetweenSetsMs
                                        )
                                    },
                                    onUpdateExtraPresetConfig = { cfg -> viewModel.updateExtraPresetConfig(cfg) },
                                    onSaveFreeTemplate = { template -> viewModel.saveFreeTemplate(template) },
                                    onStartCustomProgram = { prog -> viewModel.startCustomProgramAndOpenWorkout(prog) },
                                    onSaveCustomProgram = { prog -> viewModel.saveCustomProgram(prog) },
                                    onDeleteCustomProgram = { id -> viewModel.deleteCustomProgram(id) },
                                    onDuplicateCustomProgram = { prog -> viewModel.duplicateCustomProgram(prog) },
                                    onReorderCustomPrograms = { list -> viewModel.reorderCustomPrograms(list) },
                                    onToggleAutoAdvancePeriodWorkouts = { enabled ->
                                        viewModel.setAutoAdvancePeriodWorkouts(enabled)
                                    },
                                    onSetAutoAdvanceDelaySeconds = { sec ->
                                        viewModel.setAutoAdvanceDelaySeconds(sec)
                                    },
                                    onTogglePhaseVibration = { enabled ->
                                        viewModel.setVibrationEnabled(enabled)
                                    },
                                    onToggleTransitionVibration = { enabled ->
                                        viewModel.setTransitionVibrationEnabled(enabled)
                                    },
                                    onReturnToWorkout = { viewModel.navigateTo(VelarisNavDestination.WORKOUT) }
                                )
                            }

                            VelarisNavDestination.PROGRESS -> {
                                VelarisProgressAndMasteryScreen(
                                    state = muscleBalanceState,
                                    isSessionLocked = snapshot.isActiveOrPaused,
                                    currentStreakDays = weeklyOverview.currentStreakDays,
                                    onStartRecommendedPreset = { slotIdx -> viewModel.startExtraPresetBySlotIndex(slotIdx) },
                                    onOpenWorkoutPlan = { viewModel.navigateTo(VelarisNavDestination.PLAN) },
                                    onPlaySampleTone = { sig -> viewModel.playSample(sig) }
                                )
                            }

                            VelarisNavDestination.OPORA -> {
                                OporaSection(settings, viewModel::pinPsychologyTile,
                                    viewModel::toggleFavoritePsychologyTile, viewModel::markPsychologyTileRead) {
                                    PsychologyInnerPillarSection(settings, viewModel::unlockNextPsychologyTileNow,
                                        viewModel::pinPsychologyTile, viewModel::toggleFavoritePsychologyTile,
                                        viewModel::markPsychologyTileRead)
                                }
                            }

                            VelarisNavDestination.WORKOUT -> {
                                VelarisActiveWorkoutScreen(
                                    snapshot = snapshot,
                                    hardwareStatus = hardwareStatus,
                                    soundEnabled = settings.soundEnabled,
                                    autoAdvanceEnabled = settings.autoAdvancePeriodWorkouts,
                                    autoAdvanceDelaySeconds = settings.autoAdvanceDelaySeconds,
                                    phaseVibrationEnabled = settings.vibrationEnabled,
                                    transitionVibrationEnabled = settings.transitionVibrationEnabled,
                                    periodAutoAdvanceState = periodAutoAdvanceState,
                                    lastCompletedDifficulty = lastCompletedDifficulty,
                                    onStart = { viewModel.startDemo() },
                                    onPause = { viewModel.pauseDemo() },
                                    onResume = { viewModel.resumeDemo() },
                                    onCompleteEarly = { viewModel.completeWorkoutEarly() },
                                    onRequestStop = { viewModel.requestStopDemo() },
                                    onReset = { viewModel.resetDemo() },
                                    onToggleAutoAdvance = { enabled -> viewModel.setAutoAdvancePeriodWorkouts(enabled) },
                                    onSetAutoAdvanceDelaySeconds = { sec -> viewModel.setAutoAdvanceDelaySeconds(sec) },
                                    onTogglePhaseVibration = { enabled -> viewModel.setVibrationEnabled(enabled) },
                                    onToggleTransitionVibration = { enabled -> viewModel.setTransitionVibrationEnabled(enabled) },
                                    onTriggerAutoAdvanceNow = { viewModel.triggerPeriodAutoAdvanceNow() },
                                    onCancelAutoAdvance = { viewModel.cancelPeriodAutoAdvance() },
                                    onRateDifficulty = { diff -> viewModel.rateLastCompletedSlotDifficulty(diff) },
                                    onNavigateToPlan = { viewModel.navigateTo(VelarisNavDestination.PLAN) },
                                    onNavigateToReader = { viewModel.navigateTo(VelarisNavDestination.HOME) }
                                )
                            }

                            VelarisNavDestination.SETTINGS -> {
                                VelarisSettingsScreen(
                                    settings = settings,
                                    snapshot = screenSnapshot,
                                    storyState = storyState,
                                    pendingRestorePreview = pendingRestorePreview,
                                    backupOperationBanner = backupOperationBanner,
                                    backupErrorMessage = backupErrorMessage,
                                    availableProtocols = viewModel.availableProtocols,
                                    onThemeChange = { viewModel.setThemeId(it) },
                                    onSoundPackChange = { viewModel.setSoundPack(it) },
                                    onMetronomeTickStyleChange = { viewModel.setMetronomeTickStyle(it) },
                                    onSoundEnabledChange = { viewModel.setSoundEnabled(it) },
                                    onVibrationEnabledChange = { viewModel.setVibrationEnabled(it) },
                                    onTransitionVibrationEnabledChange = { viewModel.setTransitionVibrationEnabled(it) },
                                    onMetronomeEnabledChange = { viewModel.setMetronomeEnabled(it) },
                                    onDuckOtherAppsChange = { viewModel.setDuckOtherApps(it) },
                                    onSignalVolumeChange = { viewModel.setSignalVolume(it) },
                                    onMetronomeVolumeChange = { viewModel.setMetronomeVolume(it) },
                                    onPlaySample = { viewModel.playSample(it) },
                                    onReaderModeChange = { viewModel.setReaderMode(it) },
                                    onReaderFontSizeChange = { viewModel.setReaderFontSize(it) },
                                    onReaderLineSpacingChange = { viewModel.setReaderLineSpacing(it) },
                                    onSelectProtocol = { viewModel.selectProtocol(it) },
                                    onImportMarkdownUri = { uri -> viewModel.importMarkdownFromUri(uri) },
                                    onRemoveImportedBook = { viewModel.removeImportedBook() },
                                    onCreateBackupUri = { uri -> viewModel.createBackupToUri(uri) },
                                    onInspectBackupUri = { uri -> viewModel.inspectBackupFromUri(uri) },
                                    onConfirmRestore = { viewModel.confirmPendingRestore() },
                                    onCancelRestore = { viewModel.cancelPendingRestore() },
                                    onDismissBackupBanners = { viewModel.dismissBackupBanners() },
                                    onOpenDiagnostics = { viewModel.navigateTo(VelarisNavDestination.DIAGNOSTICS) },
                                    onReturnToWorkout = { viewModel.navigateTo(VelarisNavDestination.WORKOUT) }
                                )
                            }

                            VelarisNavDestination.DIAGNOSTICS -> {
                                VelarisDiagnosticsScreen(
                                    buildInfo = buildInfo,
                                    snapshot = snapshot,
                                    hardwareStatus = hardwareStatus,
                                    audioDiagnostics = audioDiagnostics,
                                    eventLog = eventLog,
                                    isWakeLockHeld = isWakeLockHeld,
                                    isServiceForeground = isServiceForeground,
                                    isZeroSlotDemoMode = isZeroSlotDemoMode,
                                    demoCompletionsCount = demoCompletionsCount,
                                    realCompletionsCount = realCompletionsCount,
                                    onZeroSlotDemoModeChange = { viewModel.setZeroSlotDemoMode(it) },
                                    onImportNeutralTestMarkdown = { viewModel.importNeutralTestMarkdown() },
                                    onRefreshHardware = { viewModel.refreshHardwareStatus() },
                                    onClearAudioDiagnostics = { viewModel.clearAudioDiagnostics() },
                                    onClearEventLog = { viewModel.clearEventLog() },
                                    onBackToSettings = { viewModel.navigateTo(VelarisNavDestination.SETTINGS) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Компактная плашка текущей тренировки над нижней панелью навигации (Итерация v1.4 п. 3).
 * Никогда не перекрывает текст книги, кнопки или системные отступы.
 * Показывает текущую фазу/паузу, оставшееся время вживую, кнопку паузы и возврат к таймеру.
 */
@Composable
fun CompactActiveWorkoutBar(
    snapshot: PhaseEngineSnapshot,
    onPauseWorkout: () -> Unit,
    onResumeWorkout: () -> Unit,
    onReturnToWorkout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val frameNowMs = snapshot.snapshotElapsedRealtimeMs
    val phaseSec = snapshot.computeDisplayWholeSeconds(frameNowMs)
    val phaseBadgeColor = when (snapshot.status) {
        RunStatus.PREPARING -> palette.phasePrepAccent
        RunStatus.RUNNING -> if (snapshot.currentPhase == PhaseType.CONTRACTION) {
            palette.phaseHoldAccent
        } else {
            palette.phaseRelaxAccent
        }
        else -> palette.phasePauseAccent
    }
    val statusTitle = when (snapshot.status) {
        RunStatus.PREPARING -> "Подготовка · ${phaseSec} с"
        RunStatus.RUNNING -> "${snapshot.currentPhase.labelRu} · ${phaseSec} с"
        else -> "Пауза — расслабьтесь"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, phaseBadgeColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .clickable { onReturnToWorkout() }
            .testTag("active_session_return_banner"),
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(phaseBadgeColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val setCompactPrefix = if (snapshot.totalSets > 1) {
                        "Подход ${snapshot.currentSet}/${snapshot.totalSets} · "
                    } else {
                        ""
                    }
                    Text(
                        text = "${setCompactPrefix}Цикл ${snapshot.currentRepetition}/${snapshot.totalRepetitions} · Осталось ${formatDurationCompact(snapshot.remainingActiveMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary,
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
                if (snapshot.isRunningOrPreparing) {
                    FilledTonalButton(
                        onClick = onPauseWorkout,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceVariant,
                            contentColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("btn_compact_pause")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = "Пауза",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    FilledTonalButton(
                        onClick = onResumeWorkout,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.surfaceVariant,
                            contentColor = palette.primaryAccent
                        ),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("btn_compact_resume")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Продолжить",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Button(
                    onClick = onReturnToWorkout,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("btn_return_to_workout")
                ) {
                    Text(
                        text = "Открыть",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Компактная воздушная шапка с мягким силуэтом гор (88.dp) без визуального перегруза.
 */
@Composable
fun VelarisMountainHeader(
    subtitleRu: String,
    isDemoActive: Boolean
) {
    val palette = LocalVelarisPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.heroGradientStart, palette.heroGradientEnd)
                )
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Декоративный горный пейзаж Velaris" }
        ) {
            val w = size.width
            val h = size.height

            val farMountain = Path().apply {
                moveTo(0f, h * 0.80f)
                lineTo(w * 0.22f, h * 0.40f)
                lineTo(w * 0.45f, h * 0.66f)
                lineTo(w * 0.72f, h * 0.34f)
                lineTo(w, h * 0.70f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(farMountain, color = palette.mountainFar)

            val midMountain = Path().apply {
                moveTo(0f, h * 0.86f)
                lineTo(w * 0.15f, h * 0.60f)
                lineTo(w * 0.38f, h * 0.78f)
                lineTo(w * 0.61f, h * 0.48f)
                lineTo(w * 0.86f, h * 0.74f)
                lineTo(w, h * 0.58f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(midMountain, color = palette.mountainMid)

            val nearMountain = Path().apply {
                moveTo(0f, h * 0.92f)
                lineTo(w * 0.28f, h * 0.70f)
                lineTo(w * 0.53f, h * 0.86f)
                lineTo(w * 0.80f, h * 0.66f)
                lineTo(w, h * 0.84f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(nearMountain, color = palette.mountainNear)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Velaris",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = subtitleRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DatabaseWarningBanner(message: String) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.errorAccent.copy(alpha = 0.16f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("db_error_banner")
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.errorAccent,
            modifier = Modifier.padding(12.dp)
        )
    }
}

/**
 * Отдельный экран активной тренировки с плавным кольцом и крупными секундами.
 */
@Composable
fun VelarisActiveWorkoutScreen(
    snapshot: PhaseEngineSnapshot,
    hardwareStatus: AudioHardwareStatus,
    soundEnabled: Boolean,
    autoAdvanceEnabled: Boolean = true,
    autoAdvanceDelaySeconds: Int = 12,
    phaseVibrationEnabled: Boolean = true,
    transitionVibrationEnabled: Boolean = true,
    periodAutoAdvanceState: PeriodAutoAdvanceState = PeriodAutoAdvanceState(),
    lastCompletedDifficulty: WorkoutDifficulty?,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCompleteEarly: () -> Unit = {},
    onRequestStop: () -> Unit,
    onReset: () -> Unit,
    onToggleAutoAdvance: (Boolean) -> Unit = {},
    onSetAutoAdvanceDelaySeconds: (Int) -> Unit = {},
    onTogglePhaseVibration: (Boolean) -> Unit = {},
    onToggleTransitionVibration: (Boolean) -> Unit = {},
    onTriggerAutoAdvanceNow: () -> Unit = {},
    onCancelAutoAdvance: () -> Unit = {},
    onRateDifficulty: (WorkoutDifficulty?) -> Unit,
    onNavigateToPlan: () -> Unit,
    onNavigateToReader: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val ringColor = resolveRingColor(snapshot.status, snapshot.currentPhase, palette)
    var showWorkoutPocketSettingsDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("active_workout_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showWorkoutPocketSettingsDialog) {
            PocketModeSettingsDialog(
                autoAdvanceEnabled = autoAdvanceEnabled,
                delaySeconds = autoAdvanceDelaySeconds,
                phaseVibrationEnabled = phaseVibrationEnabled,
                transitionVibrationEnabled = transitionVibrationEnabled,
                onToggleAutoAdvance = onToggleAutoAdvance,
                onSelectDelaySeconds = onSetAutoAdvanceDelaySeconds,
                onTogglePhaseVibration = onTogglePhaseVibration,
                onToggleTransitionVibration = onToggleTransitionVibration,
                onDismiss = { showWorkoutPocketSettingsDialog = false }
            )
        }
        // Компактная строка статуса звука + маленькая кнопка Вкл/Выкл и иконка настроек карманного режима
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pocket_haptic_guide_bar"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                CompactAudioStatusRow(
                    hardwareStatus = hardwareStatus,
                    soundEnabled = soundEnabled
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            PocketModeControlsCompact(
                enabled = autoAdvanceEnabled,
                delaySeconds = autoAdvanceDelaySeconds,
                onToggle = { onToggleAutoAdvance(!autoAdvanceEnabled) },
                onOpenSettings = { showWorkoutPocketSettingsDialog = true },
                toggleTestTag = "workout_pocket_auto_advance_toggle",
                settingsTestTag = "btn_workout_pocket_settings"
            )
        }

        if (snapshot.status == RunStatus.COMPLETED) {
            // Экран завершения: открывается автоматически по завершении всех повторений или при нажатии кнопки «Завершить»
            WorkoutCompletionRewardCard(
                snapshot = snapshot,
                periodAutoAdvanceState = periodAutoAdvanceState,
                selectedDifficulty = lastCompletedDifficulty,
                onSelectDifficulty = onRateDifficulty,
                onTriggerAutoAdvanceNow = onTriggerAutoAdvanceNow,
                onCancelAutoAdvance = onCancelAutoAdvance,
                onNavigateToPlan = {
                    onReset()
                    onNavigateToPlan()
                },
                onNavigateToReader = {
                    onReset()
                    onNavigateToReader()
                }
            )
        } else {
            // Основная карточка активного таймера
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
                    .testTag("timer_state_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = snapshot.protocol.titleRu,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onNavigateToPlan,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("btn_minimize_workout")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "К списку тренировок",
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "К тренировкам",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Фиксированный по высоте блок заголовка фазы
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = snapshot.headlineCommandRu,
                            style = MaterialTheme.typography.headlineSmall,
                            color = ringColor,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("headline_command_text")
                        )
                    }

                    // Изолированное кольцо таймера со свечением
                    ActiveWorkoutTimerRing(
                        snapshot = snapshot,
                        palette = palette
                    )

                    snapshot.interruptionReason?.let { reason ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.warningAccent.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.warningAccent,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .testTag("interruption_reason_text")
                            )
                        }
                    }

                    WorkoutControlButtons(
                        status = snapshot.status,
                        onStart = onStart,
                        onPause = onPause,
                        onResume = onResume,
                        onCompleteEarly = onCompleteEarly,
                        onRequestStop = onRequestStop,
                        onReset = onReset
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactAudioStatusRow(
    hardwareStatus: AudioHardwareStatus,
    soundEnabled: Boolean
) {
    val palette = LocalVelarisPalette.current
    val showSilentWarning = soundEnabled &&
        hardwareStatus.isSilentOrVibrateRinger &&
        !hardwareStatus.isHeadphonesConnected

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("compact_audio_status_chip")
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
                    Icon(
                        imageVector = when {
                            !soundEnabled -> Icons.AutoMirrored.Filled.VolumeOff
                            hardwareStatus.isHeadphonesConnected -> Icons.Default.Headphones
                            else -> Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = null,
                        tint = palette.secondaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (soundEnabled) {
                            hardwareStatus.outputRouteLabelRu
                        } else {
                            "Звук выключен (вибрация)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = hardwareStatus.ringerModeLabelRu,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (showSilentWarning) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.warningAccent.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("silent_mode_warning")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = palette.warningAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Телефон в режиме «Без звука» или «Вибрация» без наушников: ориентируйтесь на вибрацию или включите звук.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkoutCompletionRewardCard(
    snapshot: PhaseEngineSnapshot,
    periodAutoAdvanceState: PeriodAutoAdvanceState = PeriodAutoAdvanceState(),
    selectedDifficulty: WorkoutDifficulty?,
    onSelectDifficulty: (WorkoutDifficulty?) -> Unit,
    onTriggerAutoAdvanceNow: () -> Unit = {},
    onCancelAutoAdvance: () -> Unit = {},
    onNavigateToPlan: () -> Unit,
    onNavigateToReader: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, palette.successAccent.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            .testTag("workout_completion_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = palette.successAccent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Тренировка завершена",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.successAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${snapshot.protocol.titleRu} · Сет закрыт и засчитан",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                    val setsCompletedInfo = if (snapshot.totalSets > 1) {
                        "Подходов: ${snapshot.totalSets} · "
                    } else {
                        ""
                    }
                    val actualTotalMs = if (snapshot.confirmedActiveMs > 0L) {
                        snapshot.confirmedActiveMs
                    } else {
                        snapshot.totalActiveDurationMs
                    }
                    val actualPureHoldMs = if (snapshot.confirmedHoldMs > 0L) {
                        snapshot.confirmedHoldMs
                    } else {
                        com.example.domain.computePureHoldMs(
                            confirmedActiveMs = actualTotalMs,
                            contractionMs = snapshot.protocol.contractionMs,
                            relaxationMs = snapshot.protocol.relaxationMs,
                            repetitions = snapshot.protocol.repetitions,
                            setsCount = snapshot.protocol.setsCount,
                            restBetweenSetsMs = snapshot.protocol.restBetweenSetsMs
                        )
                    }
                    Text(
                        text = "Чистое сжатие: ${formatDurationCompact(actualPureHoldMs)} · Всего: ${formatDurationCompact(actualTotalMs)} · ${setsCompletedInfo}Циклов: ${snapshot.totalRepetitions}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("headline_command_text")
                    )
                }
            }

            // Блок перехода к следующему упражнению периода (как в «Слепом» карманном режиме, так и в обычном режиме)
            val nextAutoSlot = periodAutoAdvanceState.nextSlot
            if (nextAutoSlot != null) {
                val cSec = (nextAutoSlot.slot.contractionMs / 1000L).toInt()
                val rSec = (nextAutoSlot.slot.relaxationMs / 1000L).toInt()
                val isAutoCountdown = periodAutoAdvanceState.isActive
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.primaryAccent.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.primaryAccent.copy(alpha = 0.60f), RoundedCornerShape(16.dp))
                        .testTag("period_auto_advance_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAutoCountdown) {
                                    "Автопереход (${periodAutoAdvanceState.periodGroup.titleRu} · ${periodAutoAdvanceState.completedInPeriod}/${periodAutoAdvanceState.totalInPeriod})"
                                } else {
                                    "Следующее в периоде (${periodAutoAdvanceState.periodGroup.titleRu} · ${periodAutoAdvanceState.completedInPeriod}/${periodAutoAdvanceState.totalInPeriod})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryAccent,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isAutoCountdown) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "через ${periodAutoAdvanceState.remainingSeconds} с",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Text(
                            text = "Следующее: ${nextAutoSlot.slot.titleRu} · ${nextAutoSlot.slot.repetitions} × (${cSec}с / ${rSec}с)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onTriggerAutoAdvanceNow,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onPrimaryAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .heightIn(min = 42.dp)
                                    .testTag("btn_auto_advance_start_now")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isAutoCountdown) "Запустить сейчас" else "Запустить следующее",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            if (isAutoCountdown) {
                                OutlinedButton(
                                    onClick = onCancelAutoAdvance,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .heightIn(min = 42.dp)
                                        .testTag("btn_auto_advance_cancel")
                                ) {
                                    Text(
                                        text = "Отменить",
                                        style = MaterialTheme.typography.labelMedium,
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

            Text(
                text = "Как ощущалась нагрузка? (по желанию)",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutDifficulty.entries.forEach { diff ->
                    val isSelected = selectedDifficulty == diff
                    FilledTonalButton(
                        onClick = {
                            onSelectDifficulty(if (isSelected) null else diff)
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isSelected) palette.primaryAccent else palette.surfaceVariant,
                            contentColor = if (isSelected) palette.onPrimaryAccent else palette.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("difficulty_btn_${diff.code.lowercase(Locale.ROOT)}")
                    ) {
                        Text(
                            text = diff.labelRu,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (selectedDifficulty != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.successAccent.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("difficulty_saved_feedback_badge")
                ) {
                    Text(
                        text = "✓ Оценка «${selectedDifficulty.labelRu}» учтена в адаптации нагрузки",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.successAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateToPlan,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_completion_to_plan")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "К тренировкам",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onNavigateToReader,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_completion_to_home")
                ) {
                    Text(
                        text = "На главную",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkoutControlButtons(
    status: RunStatus,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCompleteEarly: () -> Unit,
    onRequestStop: () -> Unit,
    onReset: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (status) {
            RunStatus.IDLE,
            RunStatus.COMPLETED,
            RunStatus.STOPPED -> {
                Button(
                    onClick = onStart,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("btn_start_demo")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Начать тренировку",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (status == RunStatus.COMPLETED || status == RunStatus.STOPPED) {
                    OutlinedButton(
                        onClick = onReset,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_reset_demo")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Сбросить таймер",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            RunStatus.PREPARING,
            RunStatus.RUNNING -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPause,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.phasePauseAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("btn_pause_demo")
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Пауза",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = onCompleteEarly,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.successAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("btn_complete_early")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Завершить",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRequestStop,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_stop_demo")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, tint = palette.errorAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Остановить без зачёта",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.errorAccent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            RunStatus.PAUSED,
            RunStatus.INTERRUPTED -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onResume,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("btn_resume_demo")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Продолжить",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onCompleteEarly,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.successAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("btn_complete_early")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Завершить",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRequestStop,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_stop_demo")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, tint = palette.errorAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Остановить без зачёта",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.errorAccent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StopWorkoutConfirmDialog(
    onStayPaused: () -> Unit,
    onConfirmStop: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    AlertDialog(
        onDismissRequest = onStayPaused,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = {
            Text(
                text = "Завершить без зачёта?",
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = "Тренировка сейчас на паузе («Пауза — расслабьтесь»). При остановке текущая попытка не будет засчитана в выполненные.",
                color = palette.textSecondary
            )
        },
        containerColor = palette.surfaceElevated,
        confirmButton = {
            Button(
                onClick = onConfirmStop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorAccent,
                    contentColor = palette.onPrimaryAccent
                ),
                modifier = Modifier.testTag("btn_confirm_stop")
            ) {
                Text("Завершить", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onStayPaused,
                modifier = Modifier.testTag("btn_stay_paused")
            ) {
                Text("Остаться на паузе", color = palette.textPrimary)
            }
        },
        modifier = Modifier.testTag("stop_confirm_dialog")
    )
}

