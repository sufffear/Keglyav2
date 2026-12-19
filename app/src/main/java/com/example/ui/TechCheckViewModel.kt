package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppBuildInfoRepository
import com.example.data.AudioDiagnosticEntry
import com.example.data.AudioHardwareStatus
import com.example.data.BackupCreationOptions
import com.example.data.BackupPreviewInfo
import com.example.data.BenchSignalSettings
import com.example.data.DataCategory
import com.example.data.DailySlotWithCompletion
import com.example.data.StoryReaderUiState
import com.example.data.WeeklyOverviewState
import com.example.data.withSoundCue
import com.example.data.withVibrationEvent
import com.example.domain.AppBuildInfo
import com.example.domain.BenchEventLogEntry
import com.example.domain.DemoProtocolConfig
import com.example.domain.MetronomeTickStyle
import com.example.domain.MuscleBalanceAndMasteryState
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.ReaderFontSize
import com.example.domain.ReaderLineSpacing
import com.example.domain.ReaderMode
import com.example.domain.SignalType
import com.example.domain.SoundCueEvent
import com.example.domain.SoundPack
import com.example.domain.VibrationEvent
import com.example.domain.VibrationProfile
import com.example.domain.WorkoutDifficulty
import com.example.service.BenchSessionCoordinator
import com.example.service.RestoreRecoveryState
import com.example.security.AppLockSession
import com.example.security.AppSecuritySettings
import com.example.security.AppSecurityStore
import com.example.service.BenchTimerService
import com.example.service.PeriodAutoAdvanceState
import com.example.ui.theme.VelarisThemeId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Навигационные разделы приложения Velaris.
 * Экран активной тренировки (`WORKOUT`) и вложенный экран диагностики (`DIAGNOSTICS`) открываются отдельно.
 */
enum class VelarisNavDestination(
    val id: String,
    val titleRu: String
) {
    HOME("home", "Сегодня"),
    PLAN("plan", "Тренировки"),
    PROGRESS("progress", "Прогресс"),
    WORKOUT("workout", "Текущая тренировка"),
    READER("reader", "Книга"),
    OPORA("opora", "Опора"),
    SETTINGS("settings", "Настройки"),
    DIAGNOSTICS("diagnostics", "Диагностика")
}

/**
 * ViewModel приложения Velaris (v0.4.0-v1.1).
 * Подключается к единому координатору BenchSessionCoordinator и управляет навигацией между экранами,
 * не создавая второго таймера при смене экранов.
 */
class TechCheckViewModel(
    private val appContext: Context,
    private val repository: AppBuildInfoRepository
) : ViewModel() {

    private val _buildInfo = MutableStateFlow(repository.loadBuildInfo())
    val buildInfo: StateFlow<AppBuildInfo> = _buildInfo.asStateFlow()

    private val _currentDestination = MutableStateFlow(VelarisNavDestination.HOME)
    val currentDestination: StateFlow<VelarisNavDestination> = _currentDestination.asStateFlow()

    val engineSnapshot: StateFlow<PhaseEngineSnapshot> = BenchSessionCoordinator.engineSnapshot
    val settings: StateFlow<BenchSignalSettings> = BenchSessionCoordinator.settings
    val hardwareStatus: StateFlow<AudioHardwareStatus> = BenchSessionCoordinator.hardwareStatus
    val audioDiagnostics: StateFlow<List<AudioDiagnosticEntry>> = BenchSessionCoordinator.audioDiagnostics
    val eventLog: StateFlow<List<BenchEventLogEntry>> = BenchSessionCoordinator.eventLog
    val isWakeLockHeld: StateFlow<Boolean> = BenchSessionCoordinator.isWakeLockHeld
    val isServiceForeground: StateFlow<Boolean> = BenchSessionCoordinator.isServiceForeground

    val dailySlots: StateFlow<List<DailySlotWithCompletion>> = BenchSessionCoordinator.dailySlots
    val freeTemplates: StateFlow<List<com.example.data.FreeIntervalTemplateEntity>> = BenchSessionCoordinator.freeTemplates
    val customPrograms: StateFlow<List<com.example.domain.CustomWorkoutProgram>> = BenchSessionCoordinator.customPrograms
    val isZeroSlotDemoMode: StateFlow<Boolean> = BenchSessionCoordinator.isZeroSlotDemoMode
    val demoCompletionsCount: StateFlow<Int> = BenchSessionCoordinator.demoCompletionsCount
    val muscleBalanceState: StateFlow<MuscleBalanceAndMasteryState> = BenchSessionCoordinator.muscleBalanceState
    val realCompletionsCount: StateFlow<Int> = BenchSessionCoordinator.realCompletionsCount
    val weeklyOverview: StateFlow<WeeklyOverviewState> = BenchSessionCoordinator.weeklyOverview
    val storyState: StateFlow<StoryReaderUiState> = BenchSessionCoordinator.storyState
    val pendingRestorePreview: StateFlow<BackupPreviewInfo?> = BenchSessionCoordinator.pendingRestorePreview
    val backupOperationBanner: StateFlow<String?> = BenchSessionCoordinator.backupOperationBanner
    val backupErrorMessage: StateFlow<String?> = BenchSessionCoordinator.backupErrorMessage
    val backupOperationInProgress: StateFlow<Boolean> = BenchSessionCoordinator.backupOperationInProgress
    val pendingBackupPasswordRequest: StateFlow<Boolean> = BenchSessionCoordinator.pendingBackupPasswordRequest
    val dataOperationInProgress: StateFlow<Boolean> = BenchSessionCoordinator.dataOperationInProgress
    val dataOperationMessage: StateFlow<String?> = BenchSessionCoordinator.dataOperationMessage
    val dataOperationError: StateFlow<String?> = BenchSessionCoordinator.dataOperationError
    val dataRevision: StateFlow<Int> = BenchSessionCoordinator.dataRevision
    val securitySettings: StateFlow<AppSecuritySettings> get() = AppSecurityStore.settings
    val lastCompletedSlotDifficulty: StateFlow<WorkoutDifficulty?> = BenchSessionCoordinator.lastCompletedSlotDifficulty
    val celebratedMilestone: StateFlow<com.example.data.StreakMilestoneInfo?> = BenchSessionCoordinator.celebratedMilestone
    val databaseErrorMessage: StateFlow<String?> = BenchSessionCoordinator.databaseErrorMessage
    val periodAutoAdvanceState: StateFlow<PeriodAutoAdvanceState> = BenchSessionCoordinator.periodAutoAdvanceState
    val restoreRecoveryState: StateFlow<RestoreRecoveryState> = BenchSessionCoordinator.restoreRecoveryState
    val restoreRecoveryMessage: StateFlow<String?> = BenchSessionCoordinator.restoreRecoveryMessage

    val availableProtocols: List<DemoProtocolConfig> = BenchSessionCoordinator.availableProtocols

    init {
        AppSecurityStore.init(appContext)
        BenchSessionCoordinator.ensureInitialized(appContext)
        BenchSessionCoordinator.refreshHardwareStatus()
    }

    fun navigateTo(destination: VelarisNavDestination) {
        _currentDestination.value = destination
    }

    fun selectProtocol(protocol: DemoProtocolConfig) {
        BenchSessionCoordinator.selectProtocol(protocol)
    }

    fun selectDailySlot(slot: DailySlotWithCompletion) {
        BenchSessionCoordinator.selectDailySlot(slot)
    }

    fun startSlotAndOpenWorkout(slot: DailySlotWithCompletion, series: Boolean = false) {
        if (slot.isCompleted) return
        BenchSessionCoordinator.selectDailySlot(slot)
        val started = BenchSessionCoordinator.startDemoSession(series)
        if (started) {
            _currentDestination.value = VelarisNavDestination.WORKOUT
            BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_START_FREE)
        }
    }

    fun startFreeWorkoutAndOpenWorkout(
        template: com.example.data.FreeIntervalTemplateEntity,
        setsCountOverride: Int? = null,
        restBetweenSetsMsOverride: Long? = null
    ) {
        val started = BenchSessionCoordinator.startFreeSession(
            template = template,
            setsCountOverride = setsCountOverride,
            restBetweenSetsMsOverride = restBetweenSetsMsOverride
        )
        if (started) {
            _currentDestination.value = VelarisNavDestination.WORKOUT
            BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_START_FREE)
        }
    }

    fun startExtraPresetBySlotIndex(slotIndex: Int) {
        val resolvedPresets = com.example.data.ExtraWorkoutPresets.resolveAllWithConfigs(
            customCycles = settings.value.customExtraPresetCycles,
            customConfigs = settings.value.customExtraPresetConfigs
        )
        val preset = resolvedPresets.firstOrNull { it.slotIndex == slotIndex }
            ?: resolvedPresets.firstOrNull()
            ?: return
        val cfg = com.example.data.ExtraWorkoutPresets.resolveConfigFor(
            slotIndex = preset.slotIndex,
            customCycles = settings.value.customExtraPresetCycles,
            customConfigs = settings.value.customExtraPresetConfigs
        )
        startFreeWorkoutAndOpenWorkout(
            template = preset,
            setsCountOverride = cfg.setsCount,
            restBetweenSetsMsOverride = cfg.restBetweenSetsSec * 1000L
        )
    }

    fun saveFreeTemplate(template: com.example.data.FreeIntervalTemplateEntity) {
        BenchSessionCoordinator.saveFreeTemplate(template)
    }

    fun updateMandatorySlotRepetitions(
        targetSlot: com.example.data.DailySlotEntity,
        newRepetitions: Int,
        scope: com.example.data.MandatoryRepetitionsSaveScope
    ) {
        BenchSessionCoordinator.updateMandatorySlotRepetitions(
            targetSlot = targetSlot,
            newRepetitions = newRepetitions,
            scope = scope
        )
    }

    fun updateMandatorySlotParameters(
        targetSlot: com.example.data.DailySlotEntity,
        newContractionMs: Long,
        newRelaxationMs: Long,
        newRepetitions: Int,
        newSetsCount: Int = 1,
        newRestBetweenSetsMs: Long = 15_000L,
        scope: com.example.data.MandatoryRepetitionsSaveScope
    ) {
        BenchSessionCoordinator.updateMandatorySlotParameters(
            targetSlot = targetSlot,
            newContractionMs = newContractionMs,
            newRelaxationMs = newRelaxationMs,
            newRepetitions = newRepetitions,
            newSetsCount = newSetsCount,
            newRestBetweenSetsMs = newRestBetweenSetsMs,
            scope = scope
        )
    }

    fun updateExtraPresetConfig(config: com.example.data.ExtraPresetConfig) {
        val clampedC = config.contractionSec.coerceIn(1, 120)
        val clampedR = config.relaxationSec.coerceIn(1, 120)
        val maxCycles = com.example.data.ExtraWorkoutPresets.maxCyclesFor(clampedC, clampedR)
        val clampedReps = config.repetitions.coerceIn(1, maxCycles)
        val normalized = config.copy(
            contractionSec = clampedC,
            relaxationSec = clampedR,
            repetitions = clampedReps,
            setsCount = config.setsCount.coerceIn(1, 20),
            restBetweenSetsSec = config.restBetweenSetsSec.coerceIn(0, 180)
        )
        BenchSessionCoordinator.updateSettings { current ->
            current.copy(
                customExtraPresetCycles = current.customExtraPresetCycles + (normalized.slotIndex to normalized.repetitions),
                customExtraPresetConfigs = current.customExtraPresetConfigs + (normalized.slotIndex to normalized)
            )
        }
    }

    // --- Продвинутый конструктор тренировок ---

    fun startCustomProgramAndOpenWorkout(program: com.example.domain.CustomWorkoutProgram) {
        val started = BenchSessionCoordinator.startCustomProgramSession(program)
        if (started) {
            _currentDestination.value = VelarisNavDestination.WORKOUT
            BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_START_FREE)
        }
    }

    fun saveCustomProgram(program: com.example.domain.CustomWorkoutProgram) {
        BenchSessionCoordinator.saveCustomProgram(program)
    }

    fun deleteCustomProgram(id: String) {
        BenchSessionCoordinator.deleteCustomProgram(id)
    }

    fun duplicateCustomProgram(program: com.example.domain.CustomWorkoutProgram) {
        BenchSessionCoordinator.duplicateCustomProgram(program)
    }

    fun reorderCustomPrograms(reordered: List<com.example.domain.CustomWorkoutProgram>) {
        BenchSessionCoordinator.reorderCustomPrograms(reordered)
    }

    fun setZeroSlotDemoMode(enabled: Boolean) {
        BenchSessionCoordinator.setZeroSlotDemoMode(enabled)
    }

    fun startDemo() {
        BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_START_DEMO)
    }

    fun pauseDemo() {
        BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_PAUSE_MANUAL)
    }

    fun resumeDemo() {
        BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_RESUME_MANUAL)
    }

    fun requestStopDemo() {
        BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_REQUEST_STOP)
    }

    fun cancelStopDialog() {
        BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_CANCEL_STOP)
    }

    fun confirmStopDemo() {
        BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_CONFIRM_STOP)
    }

    fun completeWorkoutEarly() {
        BenchSessionCoordinator.completeSessionEarly()
        BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_COMPLETE_EARLY)
    }

    fun resetDemo() {
        BenchSessionCoordinator.resetToIdle()
    }

    fun cancelPeriodAutoAdvance() {
        BenchSessionCoordinator.cancelPeriodAutoAdvance()
    }

    fun triggerPeriodAutoAdvanceNow() {
        val started = BenchSessionCoordinator.triggerPeriodAutoAdvanceNow()
        if (started) {
            _currentDestination.value = VelarisNavDestination.WORKOUT
        }
    }

    fun setAutoAdvancePeriodWorkouts(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(autoAdvancePeriodWorkouts = enabled) }
        if (!enabled) {
            BenchSessionCoordinator.cancelPeriodAutoAdvance()
        }
    }

    fun setAutoAdvanceDelaySeconds(seconds: Int) {
        BenchSessionCoordinator.updateSettings { it.copy(autoAdvanceDelaySeconds = seconds.coerceIn(5, 30)) }
    }

    fun rateLastCompletedSlotDifficulty(difficulty: WorkoutDifficulty?) {
        BenchSessionCoordinator.rateLastCompletedSlotDifficulty(difficulty)
    }

    fun selectWeeklyOverviewDate(localDate: String) {
        BenchSessionCoordinator.selectWeeklyOverviewDate(localDate)
    }

    fun toggleFreezeDate(localDate: String) {
        BenchSessionCoordinator.toggleFreezeDate(localDate)
    }

    fun startStreakRescueBlitzAndOpenWorkout() {
        val started = BenchSessionCoordinator.startStreakRescueBlitzSession()
        if (started) {
            _currentDestination.value = VelarisNavDestination.WORKOUT
            BenchTimerService.sendCommand(appContext, BenchTimerService.ACTION_START_FREE)
        }
    }

    fun triggerMilestoneSalute(milestone: com.example.data.StreakMilestoneInfo) {
        BenchSessionCoordinator.triggerMilestoneSalute(milestone)
    }

    fun dismissMilestoneSalute() {
        BenchSessionCoordinator.dismissMilestoneSalute()
    }

    // --- Управление офлайн-читателем и импортом Markdown ---

    fun importMarkdownFromUri(uri: Uri) {
        BenchSessionCoordinator.prepareMarkdownImportFromUri(appContext, uri)
    }

    fun updateImportPreviewHeadingLevels(actHeadingLevel: Int, chapterHeadingLevel: Int) {
        BenchSessionCoordinator.updateImportPreviewHeadingLevels(actHeadingLevel, chapterHeadingLevel)
    }

    fun confirmPendingMarkdownImport() {
        BenchSessionCoordinator.confirmPendingMarkdownImport()
    }

    fun cancelPendingMarkdownImport() {
        BenchSessionCoordinator.cancelPendingMarkdownImport()
    }

    fun importNeutralTestMarkdown() {
        BenchSessionCoordinator.importNeutralTestMarkdown()
    }

    fun nextStoryStep() {
        BenchSessionCoordinator.nextStoryStep()
    }

    fun previousStoryStep() {
        BenchSessionCoordinator.previousStoryStep()
    }

    fun nextStoryChapter() {
        BenchSessionCoordinator.nextStoryChapter()
    }

    fun previousStoryChapter() {
        BenchSessionCoordinator.previousStoryChapter()
    }

    fun selectStoryChapter(chapterId: String) {
        BenchSessionCoordinator.selectStoryChapter(chapterId)
    }

    fun saveStoryBlockPosition(blockId: String) {
        BenchSessionCoordinator.saveStoryBlockPosition(blockId)
    }

    fun restartStoryFromBeginning() {
        BenchSessionCoordinator.restartStoryFromBeginning()
    }

    fun removeImportedBook() {
        BenchSessionCoordinator.removeImportedBook()
    }

    // --- Резервное копирование и восстановление (v1.2) ---

    fun createBackupToUri(uri: Uri) {
        BenchSessionCoordinator.createBackupToUri(appContext, uri)
    }

    fun createBackupToUri(uri: Uri, options: BackupCreationOptions) {
        BenchSessionCoordinator.createBackupToUri(appContext, uri, options)
    }

    fun inspectBackupFromUri(uri: Uri) {
        BenchSessionCoordinator.inspectBackupFromUri(appContext, uri)
    }

    fun submitBackupPassword(password: CharArray) {
        BenchSessionCoordinator.submitBackupPassword(password)
    }

    fun cancelBackupPasswordRequest() {
        BenchSessionCoordinator.cancelBackupPasswordRequest()
    }

    // --- Защита доступа, конфиденциальность и управление данными (этап 4.3) ---

    fun setAppLockEnabled(enabled: Boolean) {
        AppSecurityStore.init(appContext)
        AppSecurityStore.setLockEnabled(enabled)
        if (!enabled) AppLockSession.syncAfterDisable()
    }

    fun setAutoLockTimeout(seconds: Int) {
        AppSecurityStore.init(appContext)
        AppSecurityStore.setAutoLockTimeoutSeconds(seconds)
    }

    fun setHideRecentApps(enabled: Boolean) {
        AppSecurityStore.init(appContext)
        AppSecurityStore.setHideRecentApps(enabled)
    }

    fun setBlockScreenshots(enabled: Boolean) {
        AppSecurityStore.init(appContext)
        AppSecurityStore.setBlockScreenshots(enabled)
    }

    fun deleteUserData(category: DataCategory, authorized: Boolean) {
        BenchSessionCoordinator.deleteUserData(category, authorized)
    }

    fun dismissDataOperationBanners() {
        BenchSessionCoordinator.dismissDataOperationBanners()
    }

    fun retryRestoreRecovery() {
        BenchSessionCoordinator.retryRestoreRecovery()
    }

    fun confirmPendingRestore() {
        BenchSessionCoordinator.confirmPendingRestore(appContext)
    }

    fun cancelPendingRestore() {
        BenchSessionCoordinator.cancelPendingRestore()
    }

    fun dismissBackupBanners() {
        BenchSessionCoordinator.dismissBackupBanners()
    }

    // --- Настройки сигнала и интерфейса ---

    fun playSample(signal: SignalType) {
        BenchSessionCoordinator.playSampleSignal(signal)
    }

    fun playSample(signal: SignalType, pack: SoundPack) {
        BenchSessionCoordinator.playSampleSignal(signal, packOverride = pack)
    }

    fun stopSamplePreview() {
        BenchSessionCoordinator.stopSamplePreview()
    }

    fun playVibrationPreview(signal: SignalType = SignalType.CONTRACTION) {
        BenchSessionCoordinator.playVibrationPreview(signal)
    }

    fun playVibrationSequencePreview() {
        BenchSessionCoordinator.playVibrationSequencePreview()
    }

    fun stopVibrationPreview() {
        BenchSessionCoordinator.stopVibrationPreview()
    }

    fun setSoundCueEnabled(event: SoundCueEvent, enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.withSoundCue(event, enabled) }
    }

    fun setVibrationMasterEnabled(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(vibrationMasterEnabled = enabled) }
    }

    fun setVibrationEventEnabled(event: VibrationEvent, enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.withVibrationEvent(event, enabled) }
    }

    fun setVibrationProfile(profile: VibrationProfile) {
        BenchSessionCoordinator.updateSettings { it.copy(vibrationProfile = profile) }
    }

    fun setVibrationCustom(pulses: Int, pulseMs: Int, gapMs: Int, amplitudePercent: Int) {
        BenchSessionCoordinator.updateSettings {
            it.copy(
                vibrationCustomPulses = pulses.coerceIn(1, 4),
                vibrationCustomPulseMs = pulseMs.coerceIn(40, 200),
                vibrationCustomGapMs = gapMs.coerceIn(40, 100),
                vibrationCustomAmplitudePercent = amplitudePercent.coerceIn(1, 100)
            )
        }
    }

    fun setPreparationDurationSeconds(seconds: Int) {
        BenchSessionCoordinator.updateSettings {
            it.copy(preparationDurationSeconds = listOf(3, 5, 10, 15).minByOrNull { v -> kotlin.math.abs(v - seconds) } ?: 3)
        }
    }

    fun setShowCountdown(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(showCountdown = enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(keepScreenOn = enabled) }
    }

    fun setShowBreathHints(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(showBreathHints = enabled) }
    }

    fun setShowNextPhase(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(showNextPhase = enabled) }
    }

    fun setPocketModeEnabled(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(pocketModeEnabled = enabled) }
    }

    fun setSoundPack(pack: SoundPack) {
        BenchSessionCoordinator.updateSettings { it.copy(soundPack = pack) }
    }

    fun setMetronomeTickStyle(style: MetronomeTickStyle) {
        BenchSessionCoordinator.updateSettings { it.copy(metronomeTickStyle = style) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(soundEnabled = enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(vibrationEnabled = enabled) }
    }

    fun setTransitionVibrationEnabled(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(transitionVibrationEnabled = enabled) }
    }

    fun setMetronomeEnabled(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(metronomeEnabled = enabled) }
    }

    fun setSignalVolume(volume: Float) {
        BenchSessionCoordinator.updateSettings { it.copy(signalVolume = volume.coerceIn(0f, 1f)) }
    }

    fun setMetronomeVolume(volume: Float) {
        BenchSessionCoordinator.updateSettings { it.copy(metronomeVolume = volume.coerceIn(0f, 1f)) }
    }

    fun setDuckOtherApps(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(duckOtherApps = enabled) }
    }

    fun setThemeId(themeId: VelarisThemeId) {
        BenchSessionCoordinator.updateSettings { it.copy(themeId = themeId) }
    }

    fun setReaderMode(mode: ReaderMode) {
        BenchSessionCoordinator.updateSettings { it.copy(readerMode = mode) }
    }

    fun setReaderFontSize(size: ReaderFontSize) {
        BenchSessionCoordinator.updateSettings { it.copy(readerFontSize = size) }
    }

    fun setReaderLineSpacing(spacing: ReaderLineSpacing) {
        BenchSessionCoordinator.updateSettings { it.copy(readerLineSpacing = spacing) }
    }

    fun setRealProgramEnabled(enabled: Boolean) {
        BenchSessionCoordinator.updateSettings { it.copy(isRealProgramEnabled = enabled) }
    }

    fun refreshHardwareStatus() {
        BenchSessionCoordinator.refreshHardwareStatus()
        BenchSessionCoordinator.refreshDailySlotsAsync()
    }

    fun clearEventLog() {
        BenchSessionCoordinator.clearLog()
    }

    fun clearAudioDiagnostics() {
        BenchSessionCoordinator.clearAudioDiagnostics()
    }

    // --- Управление «100 Плитками Внутренней Опоры» (Психология) ---

    fun unlockNextPsychologyTileNow() {
        BenchSessionCoordinator.unlockNextPsychologyTileNow()
    }

    fun pinPsychologyTile(tileNumber: Int) {
        BenchSessionCoordinator.pinPsychologyTile(tileNumber)
    }

    fun toggleFavoritePsychologyTile(tileNumber: Int) {
        BenchSessionCoordinator.toggleFavoritePsychologyTile(tileNumber)
    }

    fun markPsychologyTileRead(tileNumber: Int) {
        BenchSessionCoordinator.markPsychologyTileRead(tileNumber)
    }

    class Factory(
        private val appContext: Context,
        private val repository: AppBuildInfoRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TechCheckViewModel(appContext, repository) as T
        }
    }
}
