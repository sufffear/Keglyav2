package com.example.ui

import android.os.Build
import android.animation.ValueAnimator
import android.app.Activity
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.withTimeoutOrNull
import com.example.data.AudioHardwareStatus
import com.example.data.BenchSignalSettings
import com.example.data.isSoundCueEnabled
import com.example.data.isVibrationEventEnabled
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.PhaseType
import com.example.domain.RunStatus
import com.example.domain.SoundCueEvent
import com.example.domain.VibrationEvent
import com.example.domain.WorkoutDifficulty
import com.example.service.PeriodAutoAdvanceState
import com.example.ui.settings.DiagnosticsScreen
import com.example.ui.settings.SettingsPage
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalVelarisPalette
import java.util.Locale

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
    showCountdown: Boolean = true,
    showBreathHints: Boolean = true,
    modifier: Modifier = Modifier
) {
    var frameTime by remember { mutableLongStateOf(0L) }
    val running = snapshot.status == RunStatus.PREPARING || snapshot.status == RunStatus.RUNNING
    LaunchedEffect(running) {
        if (running) {
            while (true) withInfiniteAnimationFrameMillis { frameTime = SystemClock.elapsedRealtime() }
        }
    }
    val displayWholeSeconds by remember(snapshot) {
        androidx.compose.runtime.derivedStateOf {
            snapshot.computeDisplayWholeSeconds(maxOf(frameTime, snapshot.snapshotElapsedRealtimeMs))
        }
    }
    val ringColor = resolveRingColor(snapshot.status, snapshot.currentPhase, palette)
    val animatorsEnabled = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ValueAnimator.areAnimatorsEnabled() else true
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .padding(4.dp)
                .testTag("smooth_timer_ring"),
            contentAlignment = Alignment.Center
        ) {
            val trackColor = palette.surfaceElevated
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 14.dp.toPx()
                val glowStrokePx = 22.dp.toPx()
                val auraPaddingPx = 14.dp.toPx()
                val diameter = size.minDimension - glowStrokePx - auraPaddingPx
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = diameter / 2f
                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                val nowMs = maxOf(frameTime, snapshot.snapshotElapsedRealtimeMs)
                val phaseProgress = snapshot.computeVisualRingProgress(nowMs).coerceIn(0f, 1f)
                val sweep = 360f * phaseProgress

                // Breathwrk-вдохновлённый дыхательный ореол: мягко расширяется на вдохе/отдыхе и собирается на сжатии/выдохе
                if (running && animatorsEnabled) {
                    val isInhalePhase = snapshot.status == RunStatus.PREPARING || snapshot.currentPhase == PhaseType.RELAXATION
                    val wave = if (isInhalePhase) {
                        0.5f + 0.5f * sin((phaseProgress - 0.25f) * 2f * PI.toFloat())
                    } else {
                        1f - (0.5f + 0.5f * sin((phaseProgress - 0.25f) * 2f * PI.toFloat()))
                    }
                    val outerRadius = baseRadius + 9.dp.toPx() + wave * 8.dp.toPx()
                    val innerAuraRadius = baseRadius + 5.dp.toPx() + wave * 4.dp.toPx()
                    drawCircle(
                        color = ringColor.copy(alpha = 0.045f + wave * 0.045f),
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = ringColor.copy(alpha = 0.06f + wave * 0.06f),
                        radius = innerAuraRadius,
                        center = center
                    )
                }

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
                modifier = Modifier.padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (showCountdown) {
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
                        text = "сек.",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                val breathingCue = when (snapshot.status) {
                    RunStatus.PREPARING -> "Вдох перед стартом"
                    RunStatus.RUNNING -> if (snapshot.currentPhase == PhaseType.CONTRACTION) {
                        "↑ Плавный выдох"
                    } else {
                        "↓ Спокойный вдох"
                    }
                    else -> null
                }
                if (breathingCue != null && showBreathHints && !showCountdown) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = breathingCue,
                        style = MaterialTheme.typography.labelMedium,
                        color = ringColor,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("timer_breathing_cue")
                    )
                }
            }
        }

        val belowRingCue = when (snapshot.status) {
            RunStatus.PREPARING -> "Вдох перед стартом"
            RunStatus.RUNNING -> if (snapshot.currentPhase == PhaseType.CONTRACTION) {
                "↑ Плавный выдох"
            } else {
                "↓ Спокойный вдох"
            }
            else -> null
        }
        if (belowRingCue != null && showBreathHints && showCountdown) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ringColor.copy(alpha = 0.12f)
            ) {
                Text(
                    text = belowRingCue,
                    style = MaterialTheme.typography.labelMedium,
                    color = ringColor,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("timer_breathing_cue")
                )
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

        // Сетка показателей под кольцом таймера: на узком экране/крупном шрифте — вертикально
        val setsTile: @Composable (Modifier) -> Unit = { tileModifier ->
            if (snapshot.totalSets > 1) {
                TimerMetricTile(
                    label = "Подход",
                    value = "${snapshot.currentSet} из ${snapshot.totalSets}",
                    labelColor = palette.textSecondary,
                    valueColor = palette.primaryAccent,
                    borderColor = palette.primaryAccent.copy(alpha = 0.18f),
                    valueTag = "timer_current_set_text",
                    modifier = tileModifier
                )
            }
        }
        val repetitionTile: @Composable (Modifier) -> Unit = { tileModifier ->
            TimerMetricTile(
                label = "Повторение",
                value = "Цикл ${snapshot.currentRepetition} из ${snapshot.totalRepetitions}",
                labelColor = palette.textSecondary,
                valueColor = palette.secondaryAccent,
                borderColor = palette.secondaryAccent.copy(alpha = 0.18f),
                modifier = tileModifier
            )
        }
        val remainingTile: @Composable (Modifier) -> Unit = { tileModifier ->
            TimerMetricTile(
                label = "Осталось всего",
                value = formatDurationCompact(snapshot.remainingActiveMs),
                labelColor = palette.textSecondary,
                valueColor = palette.textPrimary,
                borderColor = palette.outline.copy(alpha = 0.16f),
                modifier = tileModifier
            )
        }
        if (compactWorkoutLayout()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                setsTile(Modifier.fillMaxWidth())
                repetitionTile(Modifier.fillMaxWidth())
                remainingTile(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                setsTile(Modifier.weight(0.85f))
                repetitionTile(Modifier.weight(1f))
                remainingTile(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TimerMetricTile(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    valueTag: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LocalVelarisPalette.current.surfaceElevated,
        modifier = modifier.border(0.5.dp, borderColor, RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                textAlign = TextAlign.Center
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = valueColor,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = if (valueTag != null) Modifier.testTag(valueTag) else Modifier
            )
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
    modifier: Modifier = Modifier,
    onRequestAuth: ((onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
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
    val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val backupOperationInProgress by viewModel.backupOperationInProgress.collectAsStateWithLifecycle()
    val pendingBackupPasswordRequest by viewModel.pendingBackupPasswordRequest.collectAsStateWithLifecycle()
    val dataOperationInProgress by viewModel.dataOperationInProgress.collectAsStateWithLifecycle()
    val dataOperationMessage by viewModel.dataOperationMessage.collectAsStateWithLifecycle()
    val dataOperationError by viewModel.dataOperationError.collectAsStateWithLifecycle()
    val dataRevision by viewModel.dataRevision.collectAsStateWithLifecycle()

    var settingsStackNames by rememberSaveable { mutableStateOf(SettingsPage.MAIN.name) }
    var settingsOriginName by rememberSaveable { mutableStateOf(VelarisNavDestination.HOME.name) }
    val settingsStack = remember(settingsStackNames) {
        settingsStackNames.split(",").filter { it.isNotBlank() }.map { SettingsPage.valueOf(it) }
    }
    val settingsPage = settingsStack.lastOrNull() ?: SettingsPage.MAIN

    val rememberOrigin: () -> Unit = {
        if (currentDestination != VelarisNavDestination.SETTINGS &&
            currentDestination != VelarisNavDestination.DIAGNOSTICS
        ) {
            settingsOriginName = currentDestination.name
        }
    }
    val openSettings: () -> Unit = {
        rememberOrigin()
        settingsStackNames = SettingsPage.MAIN.name
        viewModel.navigateTo(VelarisNavDestination.SETTINGS)
    }
    val openSettingsPage: (SettingsPage) -> Unit = { target ->
        rememberOrigin()
        settingsStackNames = target.name
        viewModel.navigateTo(VelarisNavDestination.SETTINGS)
    }
    val navigateSettings: (SettingsPage) -> Unit = { target ->
        val current = settingsStack.lastOrNull() ?: SettingsPage.MAIN
        if (target != current) {
            settingsStackNames = (settingsStack + target).joinToString(",") { it.name }
        }
    }
    val settingsBack: () -> Unit = {
        if (settingsStack.size > 1) {
            settingsStackNames = settingsStack.dropLast(1).joinToString(",") { it.name }
        } else {
            val origin = runCatching { VelarisNavDestination.valueOf(settingsOriginName) }
                .getOrDefault(VelarisNavDestination.HOME)
            val safeOrigin = if (origin == VelarisNavDestination.SETTINGS ||
                origin == VelarisNavDestination.DIAGNOSTICS
            ) {
                VelarisNavDestination.HOME
            } else {
                origin
            }
            viewModel.navigateTo(safeOrigin)
        }
    }

    val palette = LocalVelarisPalette.current
    val animatorsEnabled = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true) else true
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
        when (currentDestination) {
            VelarisNavDestination.DIAGNOSTICS -> viewModel.navigateTo(VelarisNavDestination.SETTINGS)
            VelarisNavDestination.SETTINGS -> settingsBack()
            else -> viewModel.navigateTo(VelarisNavDestination.HOME)
        }
    }

    // Единый диалог подтверждения остановки (открывается поверх любого экрана, если запрошена остановка)
    if (snapshot.isStopDialogVisible) {
        StopWorkoutConfirmDialog(
            onStayPaused = { viewModel.cancelStopDialog() },
            onConfirmStop = { viewModel.confirmStopDemo() },
            onCredit = { viewModel.completeWorkoutEarly() }
        )
    }

    val isReaderScreen = currentDestination == VelarisNavDestination.READER
    val showCompactWorkoutBar = snapshot.isActiveOrPaused && currentDestination != VelarisNavDestination.WORKOUT

    // Удержание экрана включённым только на активной фазе/подготовке и только по настройке.
    val keepScreenForWorkout = settings.keepScreenOn &&
        currentDestination == VelarisNavDestination.WORKOUT &&
        (snapshot.status == RunStatus.PREPARING || snapshot.status == RunStatus.RUNNING)
    val rootView = LocalView.current
    DisposableEffect(keepScreenForWorkout, rootView) {
        val window = (rootView.context as? Activity)?.window
        if (keepScreenForWorkout) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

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
                AnimatedVisibility(
                    visible = showCompactWorkoutBar,
                    enter = if (animatorsEnabled) {
                        expandVertically(tween(200, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(180))
                    } else {
                        EnterTransition.None
                    },
                    exit = if (animatorsEnabled) {
                        shrinkVertically(tween(160, easing = FastOutSlowInEasing)) +
                            fadeOut(tween(140))
                    } else {
                        ExitTransition.None
                    }
                ) {
                    CompactActiveWorkoutBar(
                        snapshot = snapshot,
                        onPauseWorkout = { viewModel.pauseDemo() },
                        onResumeWorkout = { viewModel.resumeDemo() },
                        onReturnToWorkout = { viewModel.navigateTo(VelarisNavDestination.WORKOUT) }
                    )
                }

                VelarisNavigation(currentDestination, viewModel::navigateTo)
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
            val tabs = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            AnimatedContent(
                targetState = currentDestination,
                contentKey = { dest ->
                    when (dest) {
                        VelarisNavDestination.OPORA, VelarisNavDestination.READER -> VelarisNavDestination.HOME.id
                        else -> dest.id
                    }
                },
                transitionSpec = {
                    when {
                        !animatorsEnabled -> EnterTransition.None togetherWith ExitTransition.None
                        // Elevate-style container morph при входе в активную тренировку
                        targetState == VelarisNavDestination.WORKOUT ->
                            (scaleIn(
                                initialScale = 0.92f,
                                animationSpec = tween(260, easing = FastOutSlowInEasing)
                            ) + slideInVertically(
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                initialOffsetY = { it / 12 }
                            ) + fadeIn(tween(220))) togetherWith
                                (scaleOut(
                                    targetScale = 0.97f,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                                ) + fadeOut(tween(150)))
                        // Обратное сжатие к компактной плашке/плану при выходе из тренировки
                        initialState == VelarisNavDestination.WORKOUT ->
                            (scaleIn(
                                initialScale = 0.97f,
                                animationSpec = tween(220, easing = FastOutSlowInEasing)
                            ) + fadeIn(tween(200))) togetherWith
                                (scaleOut(
                                    targetScale = 0.92f,
                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                ) + slideOutVertically(
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    targetOffsetY = { it / 10 }
                                ) + fadeOut(tween(180)))
                        else -> fadeIn(tween(150)) togetherWith fadeOut(tween(110))
                    }
                },
                label = "velaris_destination_morph"
            ) { destination ->
                tabs.SaveableStateProvider(destination.id) {
                val ownScroll = destination == VelarisNavDestination.SETTINGS ||
                    destination == VelarisNavDestination.DIAGNOSTICS
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .then(if (ownScroll) Modifier else Modifier.verticalScroll(scrollState))
                        .navigationBarsPadding()
                        .testTag("main_scroll_${destination.id}"),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Спокойный горный силуэт показывается на основных экранах; у настроек, чтения и активной тренировки его нет
                    val hideHeader = ownScroll ||
                        destination == VelarisNavDestination.READER ||
                        destination == VelarisNavDestination.WORKOUT
                    if (!hideHeader) {
                        VelarisMountainHeader(
                            subtitleRu = destination.titleRu,
                            isDemoActive = !settings.isRealProgramEnabled,
                            onSettings = openSettings
                        )
                    } else if (destination == VelarisNavDestination.READER || destination == VelarisNavDestination.WORKOUT) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (ownScroll) Modifier.weight(1f) else Modifier),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (databaseErrorMessage != null) {
                            DatabaseWarningBanner(message = databaseErrorMessage!!)
                        }

                        when (destination) {
                            VelarisNavDestination.HOME,
                            VelarisNavDestination.OPORA,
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
                                    onStartSeries = { slot -> viewModel.startSlotAndOpenWorkout(slot, series = true) },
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
                                    onOpenWorkoutSettings = { openSettingsPage(SettingsPage.WORKOUT) },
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

                            VelarisNavDestination.WORKOUT -> {
                                VelarisActiveWorkoutScreen(
                                    snapshot = snapshot,
                                    hardwareStatus = hardwareStatus,
                                    soundEnabled = settings.soundEnabled,
                                    onSoundChange = viewModel::setSoundEnabled,
                                    settings = settings,
                                    onMetronomeChange = viewModel::setMetronomeEnabled,
                                    onSoundCueChange = viewModel::setSoundCueEnabled,
                                    onVibrationMasterChange = viewModel::setVibrationMasterEnabled,
                                    onVibrationEventChange = viewModel::setVibrationEventEnabled,
                                    autoAdvanceEnabled = settings.autoAdvancePeriodWorkouts,
                                    autoAdvanceDelaySeconds = settings.autoAdvanceDelaySeconds,
                                    showCountdown = settings.showCountdown,
                                    showBreathHints = settings.showBreathHints,
                                    showNextPhase = settings.showNextPhase,
                                    pocketModeEnabled = settings.pocketModeEnabled,
                                    periodAutoAdvanceState = periodAutoAdvanceState,
                                    lastCompletedDifficulty = lastCompletedDifficulty,
                                    onStart = { viewModel.startDemo() },
                                    onPause = { viewModel.pauseDemo() },
                                    onResume = { viewModel.resumeDemo() },
                                    onRequestStop = { viewModel.requestStopDemo() },
                                    onReset = { viewModel.resetDemo() },
                                    onToggleAutoAdvance = { enabled -> viewModel.setAutoAdvancePeriodWorkouts(enabled) },
                                    onOpenWorkoutSettings = { openSettingsPage(SettingsPage.WORKOUT) },
                                    onOpenVibrationSettings = { openSettingsPage(SettingsPage.VIBRATION) },
                                    onTriggerAutoAdvanceNow = { viewModel.triggerPeriodAutoAdvanceNow() },
                                    onCancelAutoAdvance = { viewModel.cancelPeriodAutoAdvance() },
                                    onRateDifficulty = { diff -> viewModel.rateLastCompletedSlotDifficulty(diff) },
                                    onNavigateToPlan = { viewModel.navigateTo(VelarisNavDestination.PLAN) },
                                    onNavigateToReader = { viewModel.navigateTo(VelarisNavDestination.HOME) }
                                )
                            }

                            VelarisNavDestination.SETTINGS -> {
                                SettingsScreen(
                                    page = settingsPage,
                                    onNavigate = navigateSettings,
                                    onBack = settingsBack,
                                    settings = settings,
                                    buildInfo = buildInfo,
                                    snapshot = screenSnapshot,
                                    onThemeChange = { viewModel.setThemeId(it) },
                                    onSoundPackChange = { viewModel.setSoundPack(it) },
                                    onSoundEnabledChange = { viewModel.setSoundEnabled(it) },
                                    onMetronomeEnabledChange = { viewModel.setMetronomeEnabled(it) },
                                    onMetronomeTickStyleChange = { viewModel.setMetronomeTickStyle(it) },
                                    onSignalVolumeChange = { viewModel.setSignalVolume(it) },
                                    onMetronomeVolumeChange = { viewModel.setMetronomeVolume(it) },
                                    onDuckOtherAppsChange = { viewModel.setDuckOtherApps(it) },
                                    onPlaySample = { signal, pack -> viewModel.playSample(signal, pack) },
                                    onStopSamplePreview = { viewModel.stopSamplePreview() },
                                    onSoundCueChange = { cue, enabled -> viewModel.setSoundCueEnabled(cue, enabled) },
                                    onVibrationEnabledChange = { viewModel.setVibrationEnabled(it) },
                                    onTransitionVibrationEnabledChange = { viewModel.setTransitionVibrationEnabled(it) },
                                    onVibrationMasterChange = { viewModel.setVibrationMasterEnabled(it) },
                                    onVibrationProfileChange = { viewModel.setVibrationProfile(it) },
                                    onVibrationEventChange = { event, enabled ->
                                        viewModel.setVibrationEventEnabled(event, enabled)
                                    },
                                    onVibrationCustomChange = { pulses, pulseMs, gapMs, amplitude ->
                                        viewModel.setVibrationCustom(pulses, pulseMs, gapMs, amplitude)
                                    },
                                    onTestVibration = { signal -> viewModel.playVibrationPreview(signal) },
                                    onTestVibrationSequence = { viewModel.playVibrationSequencePreview() },
                                    onStopVibrationPreview = { viewModel.stopVibrationPreview() },
                                    onAutoAdvanceChange = { viewModel.setAutoAdvancePeriodWorkouts(it) },
                                    onAutoAdvanceDelayChange = { viewModel.setAutoAdvanceDelaySeconds(it) },
                                    onPreparationDurationChange = { viewModel.setPreparationDurationSeconds(it) },
                                    onShowCountdownChange = { viewModel.setShowCountdown(it) },
                                    onKeepScreenOnChange = { viewModel.setKeepScreenOn(it) },
                                    onShowBreathHintsChange = { viewModel.setShowBreathHints(it) },
                                    onShowNextPhaseChange = { viewModel.setShowNextPhase(it) },
                                    onPocketModeChange = { viewModel.setPocketModeEnabled(it) },
                                    onOpenDiagnostics = { viewModel.navigateTo(VelarisNavDestination.DIAGNOSTICS) },
                                    pendingRestorePreview = pendingRestorePreview,
                                    backupOperationBanner = backupOperationBanner,
                                    backupErrorMessage = backupErrorMessage,
                                    onCreateBackupUri = { uri -> viewModel.createBackupToUri(uri) },
                                    onInspectBackupUri = { uri -> viewModel.inspectBackupFromUri(uri) },
                                    onConfirmRestore = { viewModel.confirmPendingRestore() },
                                    onCancelRestore = { viewModel.cancelPendingRestore() },
                                    onDismissBackupBanners = { viewModel.dismissBackupBanners() },
                                    securitySettings = securitySettings,
                                    onRequestAuth = onRequestAuth,
                                    onAppLockEnabledChange = { viewModel.setAppLockEnabled(it) },
                                    onAutoLockTimeoutChange = { viewModel.setAutoLockTimeout(it) },
                                    onHideRecentAppsChange = { viewModel.setHideRecentApps(it) },
                                    onBlockScreenshotsChange = { viewModel.setBlockScreenshots(it) },
                                    dataOperationInProgress = dataOperationInProgress,
                                    dataOperationMessage = dataOperationMessage,
                                    dataOperationError = dataOperationError,
                                    onDeleteData = { category, authorized -> viewModel.deleteUserData(category, authorized) },
                                    onDismissDataBanners = { viewModel.dismissDataOperationBanners() },
                                    backupOperationInProgress = backupOperationInProgress,
                                    pendingBackupPasswordRequest = pendingBackupPasswordRequest,
                                    onCreateBackupWithOptions = { uri, options ->
                                        viewModel.createBackupToUri(uri, options)
                                    },
                                    onSubmitBackupPassword = { password ->
                                        viewModel.submitBackupPassword(password)
                                    },
                                    onCancelBackupPassword = { viewModel.cancelBackupPasswordRequest() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 12.dp)
                                )
                            }

                            VelarisNavDestination.DIAGNOSTICS -> {
                                DiagnosticsScreen(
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
                                    onBackToSettings = { viewModel.navigateTo(VelarisNavDestination.SETTINGS) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 12.dp)
                                )
                            }
                        }

                        if (!ownScroll) {
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }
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
                        maxLines = 2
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
                        maxLines = 2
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
    isDemoActive: Boolean,
    onSettings: (() -> Unit)? = null
) {
    val palette = LocalVelarisPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.heroGradientStart, palette.heroGradientEnd)
                )
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()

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
            if (onSettings != null) {
                androidx.compose.material3.IconButton(
                    onClick = onSettings, modifier = Modifier.testTag("nav_settings")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки", tint = palette.textPrimary)
                }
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
 * Минималистичный экран активной тренировки:
 * - только кольцо таймера, фаза, пауза/завершение и лаконичная панель звука и вибрации;
 * - всё лишнее (горная шапка, статус-баннеры маршрута, настройки карманного режима) убрано.
 */
@Composable
fun VelarisActiveWorkoutScreen(
    snapshot: PhaseEngineSnapshot,
    hardwareStatus: AudioHardwareStatus,
    soundEnabled: Boolean,
    onSoundChange: (Boolean) -> Unit,
    settings: BenchSignalSettings = BenchSignalSettings(soundEnabled = soundEnabled),
    onMetronomeChange: (Boolean) -> Unit = {},
    onSoundCueChange: (SoundCueEvent, Boolean) -> Unit = { _, _ -> },
    onVibrationMasterChange: (Boolean) -> Unit = {},
    onVibrationEventChange: (VibrationEvent, Boolean) -> Unit = { _, _ -> },
    autoAdvanceEnabled: Boolean = true,
    autoAdvanceDelaySeconds: Int = 12,
    showCountdown: Boolean = true,
    showBreathHints: Boolean = true,
    showNextPhase: Boolean = true,
    pocketModeEnabled: Boolean = false,
    periodAutoAdvanceState: PeriodAutoAdvanceState = PeriodAutoAdvanceState(),
    lastCompletedDifficulty: WorkoutDifficulty?,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRequestStop: () -> Unit,
    onReset: () -> Unit,
    onToggleAutoAdvance: (Boolean) -> Unit = {},
    onOpenWorkoutSettings: () -> Unit = {},
    onOpenVibrationSettings: () -> Unit = {},
    onTriggerAutoAdvanceNow: () -> Unit = {},
    onCancelAutoAdvance: () -> Unit = {},
    onRateDifficulty: (WorkoutDifficulty?) -> Unit,
    onNavigateToPlan: () -> Unit,
    onNavigateToReader: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val ringColor = resolveRingColor(snapshot.status, snapshot.currentPhase, palette)
    var controlsUnlocked by rememberSaveable(snapshot.runId) { mutableStateOf(false) }
    val controlsLocked = pocketModeEnabled && snapshot.isActiveOrPaused && !controlsUnlocked
    var showSignalsSheet by rememberSaveable { mutableStateOf(false) }
    var signalsSheetInitialTab by rememberSaveable { mutableIntStateOf(0) }
    val silentWithoutHeadphones = soundEnabled &&
        hardwareStatus.isSilentOrVibrateRinger &&
        !hardwareStatus.isHeadphonesConnected

    if (showSignalsSheet && !controlsLocked && snapshot.status != RunStatus.COMPLETED) {
        ActiveWorkoutSignalsSheet(
            soundEnabled = soundEnabled,
            settings = settings,
            silentWithoutHeadphones = silentWithoutHeadphones,
            initialTab = signalsSheetInitialTab,
            onSoundChange = onSoundChange,
            onMetronomeChange = onMetronomeChange,
            onSoundCueChange = onSoundCueChange,
            onVibrationMasterChange = onVibrationMasterChange,
            onVibrationEventChange = onVibrationEventChange,
            onOpenFullVibrationSettings = {
                showSignalsSheet = false
                onOpenVibrationSettings()
            },
            onDismiss = { showSignalsSheet = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("active_workout_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                    .border(1.dp, palette.outline.copy(alpha = 0.28f), RoundedCornerShape(26.dp))
                    .testTag("timer_state_card"),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.IconButton(
                            onClick = onNavigateToPlan,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("btn_minimize_workout")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "К тренировкам",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = snapshot.protocol.titleRu,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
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
                        palette = palette,
                        showCountdown = showCountdown,
                        showBreathHints = showBreathHints
                    )

                    if (showNextPhase && snapshot.isRunningOrPreparing && !snapshot.isCustomProgram) {
                        val next = when {
                            snapshot.status == RunStatus.PREPARING || snapshot.isInterSetRest -> "Удержание"
                            snapshot.currentPhase == PhaseType.CONTRACTION -> "Отдых"
                            snapshot.currentRepetition < snapshot.totalRepetitions -> "Удержание"
                            snapshot.currentSet < snapshot.totalSets -> "Следующий подход"
                            else -> "Результат"
                        }
                        Text("Далее · $next", color = palette.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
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

                    if (controlsLocked) {
                        PocketLockPanel(onUnlock = { controlsUnlocked = true })
                    } else {
                        WorkoutControlButtons(
                            status = snapshot.status,
                            onStart = onStart,
                            onPause = onPause,
                            onResume = onResume,
                            onRequestStop = onRequestStop,
                            onReset = onReset
                        )
                    }
                }
            }

            if (!controlsLocked) {
                ActiveSessionSignalsBar(
                    soundEnabled = soundEnabled,
                    vibrationEnabled = settings.vibrationMasterEnabled,
                    silentWithoutHeadphones = silentWithoutHeadphones,
                    onToggleSound = { onSoundChange(!soundEnabled) },
                    onToggleVibration = { onVibrationMasterChange(!settings.vibrationMasterEnabled) },
                    onOpenDetails = {
                        signalsSheetInitialTab = if (!soundEnabled && settings.vibrationMasterEnabled) 1 else 0
                        showSignalsSheet = true
                    }
                )
            }
        }
    }
}

@Composable
private fun ActiveSessionSignalsBar(
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    silentWithoutHeadphones: Boolean,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.24f), RoundedCornerShape(20.dp))
            .testTag("active_session_signal_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SessionQuickTogglePill(
                label = "Звук",
                icon = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                active = soundEnabled,
                warningDot = silentWithoutHeadphones,
                onClick = onToggleSound,
                testTag = "btn_active_toggle_sound",
                modifier = Modifier.weight(1f)
            )
            SessionQuickTogglePill(
                label = "Вибрация",
                icon = Icons.Default.Vibration,
                active = vibrationEnabled,
                warningDot = false,
                onClick = onToggleVibration,
                testTag = "btn_active_toggle_vibration",
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenDetails)
                    .testTag("btn_active_signal_details")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Детали звука и вибрации",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    if (!compactWorkoutLayout()) {
                        Text(
                            text = "Детали",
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

@Composable
private fun SessionQuickTogglePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    warningDot: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val bgColor = if (active) palette.primaryAccent.copy(alpha = 0.16f) else palette.surfaceElevated
    val contentColor = if (active) palette.primaryAccent else palette.textSecondary
    val borderColor = if (active) palette.primaryAccent.copy(alpha = 0.45f) else Color.Transparent

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Switch
                stateDescription = if (active) "Включено" else "Выключено"
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                if (warningDot) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(palette.warningAccent)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveWorkoutSignalsSheet(
    soundEnabled: Boolean,
    settings: BenchSignalSettings,
    silentWithoutHeadphones: Boolean,
    initialTab: Int,
    onSoundChange: (Boolean) -> Unit,
    onMetronomeChange: (Boolean) -> Unit,
    onSoundCueChange: (SoundCueEvent, Boolean) -> Unit,
    onVibrationMasterChange: (Boolean) -> Unit,
    onVibrationEventChange: (VibrationEvent, Boolean) -> Unit,
    onOpenFullVibrationSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("active_workout_signals_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Звук и вибрация",
                style = MaterialTheme.typography.titleLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )

            // Сегментированный переключатель: Звук | Вибрация
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(0 to "Звук", 1 to "Вибрация").forEach { (idx, label) ->
                    val selected = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) palette.primaryAccent else Color.Transparent)
                            .clickable { selectedTab = idx }
                            .testTag(if (idx == 0) "signals_tab_sound" else "signals_tab_vibration"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.onPrimaryAccent else palette.textSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                if (silentWithoutHeadphones) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.warningAccent.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Телефон в режиме «Без звука» без наушников — ориентируйтесь на вибрацию или подключите наушники.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                SheetToggleRow(
                    title = "Звук тренировок",
                    subtitle = "Общий переключатель команд и тиков",
                    checked = soundEnabled,
                    onCheckedChange = onSoundChange,
                    testTag = "active_switch_sound_master"
                )
                HorizontalDivider(color = palette.outline.copy(alpha = 0.18f))

                SheetToggleRow(
                    title = "Метроном",
                    subtitle = "Тихий секундный тик внутри фазы",
                    checked = settings.metronomeEnabled,
                    onCheckedChange = onMetronomeChange,
                    dimmed = !soundEnabled,
                    testTag = "active_switch_metronome"
                )
                HorizontalDivider(color = palette.outline.copy(alpha = 0.18f))

                Text(
                    text = "Отдельные сигналы",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SoundCueEvent.entries.forEachIndexed { idx, cue ->
                            SheetToggleRow(
                                title = cue.titleRu,
                                checked = settings.isSoundCueEnabled(cue),
                                onCheckedChange = { enabled -> onSoundCueChange(cue, enabled) },
                                dimmed = !soundEnabled,
                                compact = true,
                                testTag = "active_switch_sound_cue_${cue.id}"
                            )
                            if (idx < SoundCueEvent.entries.lastIndex) {
                                HorizontalDivider(
                                    color = palette.outline.copy(alpha = 0.12f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                SheetToggleRow(
                    title = "Вибрация тренировок",
                    subtitle = "Общий переключатель тактильных сигналов",
                    checked = settings.vibrationMasterEnabled,
                    onCheckedChange = onVibrationMasterChange,
                    testTag = "active_switch_vibration_master"
                )
                HorizontalDivider(color = palette.outline.copy(alpha = 0.18f))

                Text(
                    text = "События вибрации",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        VibrationEvent.entries.forEachIndexed { idx, event ->
                            SheetToggleRow(
                                title = event.titleRu,
                                checked = settings.isVibrationEventEnabled(event),
                                onCheckedChange = { enabled -> onVibrationEventChange(event, enabled) },
                                dimmed = !settings.vibrationMasterEnabled,
                                compact = true,
                                testTag = "active_switch_vibration_event_${event.id}"
                            )
                            if (idx < VibrationEvent.entries.lastIndex) {
                                HorizontalDivider(
                                    color = palette.outline.copy(alpha = 0.12f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }

                androidx.compose.material3.TextButton(
                    onClick = onOpenFullVibrationSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_workout_vibration_settings")
                ) {
                    Text(
                        text = "Все параметры вибрации (профиль, сила)",
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    dimmed: Boolean = false,
    compact: Boolean = false,
    testTag: String,
) {
    val palette = LocalVelarisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.52f else 1f)
            .clickable { onCheckedChange(!checked) }
            .padding(
                horizontal = if (compact) 14.dp else 4.dp,
                vertical = if (compact) 8.dp else 6.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                fontWeight = if (compact) FontWeight.Medium else FontWeight.SemiBold
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimaryAccent,
                checkedTrackColor = palette.primaryAccent,
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

/** Защита от случайных нажатий в карманном режиме: разблокировка удержанием с живым прогрессом и плавным откатом (или действием TalkBack). */
@Composable
private fun PocketLockPanel(onUnlock: () -> Unit) {
    val palette = LocalVelarisPalette.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val holdProgress = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }
    var unlockJob by remember { mutableStateOf<Job?>(null) }
    val animatorsEnabled = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ValueAnimator.areAnimatorsEnabled() else true
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.primaryAccent.copy(alpha = 0.12f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag("pocket_lock_panel"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Управление защищено",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Пауза и экстренная остановка доступны в уведомлении.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.primaryAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                holding = true
                                unlockJob?.cancel()
                                val job = scope.launch {
                                    try {
                                        val remainingMs = ((1f - holdProgress.value) * 1_500f).toLong().coerceAtLeast(1L)
                                        holdProgress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(durationMillis = remainingMs.toInt(), easing = LinearEasing)
                                        )
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onUnlock()
                                    } catch (_: CancellationException) {
                                        // отпущено раньше срока — откат выполнится ниже
                                    }
                                }
                                unlockJob = job
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    holding = false
                                    if (job.isActive) {
                                        job.cancel()
                                        scope.launch {
                                            if (animatorsEnabled) {
                                                holdProgress.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
                                                )
                                            } else {
                                                holdProgress.snapTo(0f)
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                    .semantics {
                        contentDescription = "Удерживайте 1,5 секунды для разблокировки управления"
                        onClick(label = "Разблокировать управление") {
                            onUnlock()
                            true
                        }
                    }
                    .testTag("pocket_unlock_button"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val progress = holdProgress.value.coerceIn(0f, 1f)
                    if (progress > 0.005f) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val fillWidth = size.width * progress
                            drawRect(
                                color = palette.onPrimaryAccent.copy(alpha = 0.22f),
                                size = Size(fillWidth, size.height)
                            )
                            drawRect(
                                color = palette.onPrimaryAccent.copy(alpha = 0.78f),
                                topLeft = Offset(0f, size.height - 3.dp.toPx()),
                                size = Size(fillWidth, 3.dp.toPx())
                            )
                        }
                    }
                    val pct = (progress * 100f).toInt().coerceIn(0, 100)
                    Text(
                        text = if (holding) "Не отпускайте… $pct%" else "Удерживайте 1,5 с для разблокировки",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.onPrimaryAccent,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

/**
 * Спокойный 3-позиционный скраббер оценки нагрузки (паттерн Gentler Streak shots/0082):
 * - отделяет превью перетаскивания от зафиксированного значения;
 * - единый геометрический якорь плавно меняет цвет, скругление и масштаб;
 * - сохраняет кнопочную альтернативу (тап по подписи) для доступности и отмены выбора.
 */
@Composable
private fun ExertionScrubber(
    selectedDifficulty: WorkoutDifficulty?,
    onSelectDifficulty: (WorkoutDifficulty?) -> Unit,
) {
    val palette = LocalVelarisPalette.current
    val haptic = LocalHapticFeedback.current
    val animatorsEnabled = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
        } else {
            true
        }
    }

    val levels = WorkoutDifficulty.entries
    val committedIndex = selectedDifficulty?.let { levels.indexOf(it).toFloat() }
    var dragPreviewIndex by remember { mutableStateOf<Float?>(null) }
    var lastHapticStop by remember { mutableIntStateOf(-1) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }

    val effectivePos = dragPreviewIndex ?: committedIndex ?: 1f
    val isActive = dragPreviewIndex != null || selectedDifficulty != null

    val targetColor = when {
        !isActive -> palette.outline.copy(alpha = 0.55f)
        effectivePos <= 1f -> lerp(
            palette.successAccent,
            palette.primaryAccent,
            effectivePos.coerceIn(0f, 1f)
        )
        else -> lerp(
            palette.primaryAccent,
            palette.phaseHoldAccent,
            (effectivePos - 1f).coerceIn(0f, 1f)
        )
    }
    val anchorColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (animatorsEnabled) tween(160) else tween(0),
        label = "exertion_anchor_color"
    )
    val targetCornerDp = when {
        !isActive -> 16.dp
        effectivePos <= 1f -> androidx.compose.ui.unit.lerp(20.dp, 12.dp, effectivePos.coerceIn(0f, 1f))
        else -> androidx.compose.ui.unit.lerp(12.dp, 6.dp, (effectivePos - 1f).coerceIn(0f, 1f))
    }
    val anchorCorner by animateDpAsState(
        targetValue = targetCornerDp,
        animationSpec = if (animatorsEnabled) tween(160) else tween(0),
        label = "exertion_anchor_corner"
    )
    val anchorScale by animateFloatAsState(
        targetValue = when {
            dragPreviewIndex != null -> 1.12f
            selectedDifficulty != null -> 1.0f
            else -> 0.88f
        },
        animationSpec = if (animatorsEnabled) tween(160, easing = FastOutSlowInEasing) else tween(0),
        label = "exertion_anchor_scale"
    )
    val normalizedFraction by animateFloatAsState(
        targetValue = (effectivePos / 2f).coerceIn(0f, 1f),
        animationSpec = if (dragPreviewIndex != null || !animatorsEnabled) {
            tween(0)
        } else {
            tween(200, easing = FastOutSlowInEasing)
        },
        label = "exertion_anchor_pos"
    )

    val previewDifficulty = when {
        dragPreviewIndex != null -> levels[dragPreviewIndex!!.roundToInt().coerceIn(0, levels.lastIndex)]
        else -> selectedDifficulty
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("exertion_scrubber"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Горизонтальная шкала со скраббингом и единым морфирующим якорем
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(
                    width = 1.dp,
                    color = if (isActive) anchorColor.copy(alpha = 0.35f) else palette.outline.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(16.dp)
                )
                .onSizeChanged { trackWidthPx = it.width.toFloat() }
                .pointerInput(levels.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val usable = (trackWidthPx - 44.dp.toPx()).coerceAtLeast(1f)
                            val f = ((offset.x - 22.dp.toPx()) / usable).coerceIn(0f, 1f) * 2f
                            dragPreviewIndex = f
                            val stop = f.roundToInt().coerceIn(0, levels.lastIndex)
                            lastHapticStop = stop
                        },
                        onDragCancel = {
                            dragPreviewIndex = null
                            lastHapticStop = -1
                        },
                        onDragEnd = {
                            val idx = dragPreviewIndex?.roundToInt()?.coerceIn(0, levels.lastIndex)
                            dragPreviewIndex = null
                            lastHapticStop = -1
                            if (idx != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectDifficulty(levels[idx])
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val usable = (trackWidthPx - 44.dp.toPx()).coerceAtLeast(1f)
                            val f = ((change.position.x - 22.dp.toPx()) / usable).coerceIn(0f, 1f) * 2f
                            dragPreviewIndex = f
                            val stop = f.roundToInt().coerceIn(0, levels.lastIndex)
                            if (stop != lastHapticStop) {
                                lastHapticStop = stop
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    )
                }
                .testTag("exertion_scrubber_track"),
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 24.dp)
            ) {
                val y = size.height / 2f
                drawLine(
                    color = palette.outline.copy(alpha = 0.25f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (isActive) {
                    drawLine(
                        color = anchorColor.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width * normalizedFraction, y),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                repeat(3) { i ->
                    val x = size.width * (i / 2f)
                    drawCircle(
                        color = if (isActive && i <= effectivePos.roundToInt()) anchorColor else palette.outline.copy(alpha = 0.40f),
                        radius = 4.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }

            // Единый геометрический якорь, плавно меняющий цвет и форму вдоль шкалы
            val thumbSize = 32.dp
            val widthDp = with(androidx.compose.ui.platform.LocalDensity.current) { trackWidthPx.toDp() }
            if (trackWidthPx > 0f) {
                val pad = 8.dp
                val travel = (widthDp - thumbSize - pad * 2).coerceAtLeast(0.dp)
                val offsetX = pad + travel * normalizedFraction
                Box(
                    modifier = Modifier
                        .padding(start = offsetX)
                        .size(thumbSize)
                        .scale(anchorScale)
                        .clip(RoundedCornerShape(anchorCorner))
                        .background(if (isActive) anchorColor else palette.surfaceVariant)
                        .border(
                            width = if (isActive) 0.dp else 1.5.dp,
                            color = palette.outline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(anchorCorner)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(anchorCorner / 2))
                                .background(palette.onPrimaryAccent.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }

        // Кнопочная альтернатива для тапа и TalkBack (сохраняет прежние testTag)
        val diffButton: @Composable (WorkoutDifficulty, Modifier) -> Unit = { diff, buttonModifier ->
            val isSelected = selectedDifficulty == diff
            val isPreviewed = dragPreviewIndex != null && previewDifficulty == diff
            val activeAccent = when (diff) {
                WorkoutDifficulty.EASY -> palette.successAccent
                WorkoutDifficulty.NORMAL -> palette.primaryAccent
                WorkoutDifficulty.HARD -> palette.phaseHoldAccent
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isSelected -> activeAccent.copy(alpha = 0.18f)
                    isPreviewed -> activeAccent.copy(alpha = 0.10f)
                    else -> Color.Transparent
                },
                modifier = buttonModifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) activeAccent.copy(alpha = 0.55f) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectDifficulty(if (isSelected) null else diff)
                    }
                    .semantics {
                        role = Role.Button
                        stateDescription = if (isSelected) "Выбрано" else "Не выбрано"
                    }
                    .testTag("difficulty_btn_${diff.code.lowercase(Locale.ROOT)}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    Text(
                        text = diff.labelRu,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected || isPreviewed) activeAccent else palette.textSecondary,
                        fontWeight = if (isSelected || isPreviewed) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (compactWorkoutLayout()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                levels.forEach { diff -> diffButton(diff, Modifier.fillMaxWidth()) }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                levels.forEach { diff -> diffButton(diff, Modifier.weight(1f)) }
            }
        }

        // Контекстная плашка с плавной сменой текста (связь с адаптацией нагрузки)
        AnimatedContent(
            targetState = previewDifficulty,
            transitionSpec = {
                if (animatorsEnabled) {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "exertion_feedback_badge"
        ) { diff ->
            if (diff != null) {
                val badgeColor = when (diff) {
                    WorkoutDifficulty.EASY -> palette.successAccent
                    WorkoutDifficulty.NORMAL -> palette.primaryAccent
                    WorkoutDifficulty.HARD -> palette.phaseHoldAccent
                }
                val hint = when (diff) {
                    WorkoutDifficulty.EASY -> "Комфортный запас — можно чуть усилить в следующий раз"
                    WorkoutDifficulty.NORMAL -> "Рабочая зона — текущий план остаётся без изменений"
                    WorkoutDifficulty.HARD -> "Выше привычного — предложим более мягкий темп"
                }
                val prefix = if (dragPreviewIndex != null) "«${diff.labelRu}»" else "✓ «${diff.labelRu}» учтено"
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("difficulty_saved_feedback_badge")
                ) {
                    Text(
                        text = "$prefix · $hint",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else {
                Text(
                    text = "Потяните шкалу или нажмите на оценку — это мягко подстроит план",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                )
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
            .border(0.5.dp, palette.successAccent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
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
                        text = snapshot.protocol.titleRu,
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
                    val summaryLine1 = "Сжатие ${formatDurationCompact(actualPureHoldMs)} · Всего ${formatDurationCompact(actualTotalMs)}"
                    val summaryLine2 = if (actualTotalMs < snapshot.totalActiveDurationMs) {
                        "Досрочный зачёт"
                    } else {
                        "${setsCompletedInfo}Циклов: ${snapshot.totalRepetitions}"
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = summaryLine1,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("headline_command_text")
                        )
                        Text(
                            text = summaryLine2,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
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
                                modifier = Modifier.weight(1f)
                            )
                            if (isAutoCountdown) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "через ${periodAutoAdvanceState.remainingSeconds} с",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Text(
                            text = "Следующее: ${nextAutoSlot.slot.titleRu} · ${nextAutoSlot.slot.repetitions} × (${cSec}с / ${rSec}с)",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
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
                                    textAlign = TextAlign.Center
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
                                        fontWeight = FontWeight.SemiBold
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

            ExertionScrubber(
                selectedDifficulty = selectedDifficulty,
                onSelectDifficulty = onSelectDifficulty
            )

            val planButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                Button(
                    onClick = onNavigateToPlan,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    modifier = buttonModifier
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
                        textAlign = TextAlign.Center
                    )
                }
            }
            val homeButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                androidx.compose.material3.TextButton(
                    onClick = onNavigateToReader,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    modifier = buttonModifier
                        .heightIn(min = 44.dp)
                        .testTag("btn_completion_to_home")
                ) {
                    Text(
                        text = "На главную",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
            }
            if (compactWorkoutLayout()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    planButton(Modifier.fillMaxWidth())
                    homeButton(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    planButton(Modifier.weight(1.2f))
                    homeButton(Modifier.weight(1f))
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

            RunStatus.PREPARING, RunStatus.RUNNING, RunStatus.PAUSED, RunStatus.INTERRUPTED -> {
                val paused = status == RunStatus.PAUSED || status == RunStatus.INTERRUPTED
                Button(
                    onClick = if (paused) onResume else onPause,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .testTag(if (paused) "btn_resume_demo" else "btn_pause_demo")
                ) { Text(if (paused) "Продолжить" else "Пауза") }
                androidx.compose.material3.TextButton(
                    onClick = onRequestStop,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("btn_stop_demo")
                ) {
                    Text(
                        text = "Завершить тренировку",
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun StopWorkoutConfirmDialog(
    onStayPaused: () -> Unit,
    onConfirmStop: () -> Unit,
    onCredit: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onStayPaused,
        properties = DialogProperties(dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.surfaceElevated,
            modifier = Modifier.fillMaxWidth().testTag("stop_confirm_dialog")
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Завершить тренировку?", style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary)
                Text("При досрочном зачёте упражнение будет отмечено выполненным. Ранее выполненные упражнения сохранятся при любом выборе.",
                    color = palette.textSecondary)
                Button(onClick = onStayPaused, modifier = Modifier.fillMaxWidth().testTag("btn_stay_paused")) {
                    Text("Остаться на паузе")
                }
                OutlinedButton(onClick = onConfirmStop, modifier = Modifier.fillMaxWidth().testTag("btn_confirm_stop")) {
                    Text("Завершить без зачёта")
                }
                androidx.compose.material3.TextButton(
                    onClick = onCredit, modifier = Modifier.fillMaxWidth().testTag("btn_complete_early")
                ) { Text("Засчитать досрочно") }
            }
        }
    }
}
