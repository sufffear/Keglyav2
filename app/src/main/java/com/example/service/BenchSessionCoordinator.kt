package com.example.service

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import com.example.data.AudioDiagnosticEntry
import com.example.data.AudioHardwareStatus
import com.example.data.AudioVibrationEngine
import com.example.data.BackupCreationOptions
import com.example.data.BackupManifest
import com.example.data.BackupPasswordRequiredException
import com.example.data.BackupPreviewInfo
import com.example.data.BackupRestoreManager
import com.example.data.DataCategory
import com.example.data.DataManagementManager
import com.example.data.BenchSignalSettings
import com.example.data.DailySlotWithCompletion
import com.example.data.FreeIntervalTemplateEntity
import com.example.data.PreferencesRepository
import com.example.data.StoryReaderUiState
import com.example.data.StoryRepository
import com.example.data.VelarisDatabase
import com.example.data.WeeklyOverviewState
import com.example.data.WorkoutPersistenceRepository
import com.example.data.isVibrationEventEnabled
import java.io.InputStream
import java.io.OutputStream
import com.example.domain.BenchEventLogEntry
import com.example.domain.CheckpointTrigger
import com.example.domain.DEFAULT_DEMO_PROTOCOLS
import com.example.domain.DemoProtocolConfig
import com.example.domain.MetronomeTickStyle
import com.example.domain.MuscleBalanceAndMasteryState
import com.example.domain.MuscleBalanceEvaluator
import com.example.domain.PhaseEngine
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.PhaseType
import com.example.domain.PlanGroup
import com.example.domain.RunStatus
import com.example.domain.SignalType
import com.example.domain.SoundPack
import com.example.domain.SystemTimeProvider
import com.example.domain.VibrationEvent
import com.example.domain.WorkoutDifficulty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Состояние обратного отсчёта автоперехода к следующему упражнению текущего периода
 * для «Слепого» карманного режима (Eyes-Free Pocket Mode).
 */
data class PeriodAutoAdvanceState(
    val isActive: Boolean = false,
    val periodGroup: PlanGroup = PlanGroup.MORNING,
    val nextSlot: DailySlotWithCompletion? = null,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 12,
    val completedInPeriod: Int = 0,
    val totalInPeriod: Int = 3
)

/** Явные состояния проверки и восстановления данных при запуске процесса. */
enum class RestoreRecoveryState {
    CHECKING,
    IN_PROGRESS,
    COMPLETED,
    REQUIRES_ATTENTION,
}

/** Тип незавершённой операции, требующей внимания пользователя. */
enum class RestoreRecoveryIssue {
    NONE,
    RESTORE_JOURNAL,
    FULL_DELETION,
}

/**
 * Единый координатор сессии Velaris (Этап 0B + Этап 2 + Итерация v1.1).
 * Хранит единственный экземпляр PhaseEngine, синхронизирует контрольные точки и завершения с Room,
 * управляет 7-дневным обзором реальных записей, индексом баланса мышц, офлайн-читалкой, аудио-диагностикой и настройками DataStore.
 */
object BenchSessionCoordinator {
    private const val SERIES_PREFIX = "run_series_"

    internal fun isSeries(runId: String?) = runId?.startsWith(SERIES_PREFIX) == true


    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _muscleBalanceState = MutableStateFlow(MuscleBalanceAndMasteryState())
    val muscleBalanceState: StateFlow<MuscleBalanceAndMasteryState> = _muscleBalanceState.asStateFlow()
    private val logIdCounter = AtomicLong(1L)
    private val timeProvider = SystemTimeProvider()

    private var appContext: Context? = null
    private var audioVibrationEngine: AudioVibrationEngine? = null
    private var preferencesRepository: PreferencesRepository? = null
    private var persistenceRepository: WorkoutPersistenceRepository? = null
    private var storyRepository: StoryRepository? = null
    private var backupRestoreManager: BackupRestoreManager? = null
    private var dataManagementManager: DataManagementManager? = null

    private val _settings = MutableStateFlow(BenchSignalSettings())
    val settings: StateFlow<BenchSignalSettings> = _settings.asStateFlow()

    private val _hardwareStatus = MutableStateFlow(AudioHardwareStatus())
    val hardwareStatus: StateFlow<AudioHardwareStatus> = _hardwareStatus.asStateFlow()

    private val _audioDiagnostics = MutableStateFlow<List<AudioDiagnosticEntry>>(emptyList())
    val audioDiagnostics: StateFlow<List<AudioDiagnosticEntry>> = _audioDiagnostics.asStateFlow()

    private val _eventLog = MutableStateFlow<List<BenchEventLogEntry>>(emptyList())
    val eventLog: StateFlow<List<BenchEventLogEntry>> = _eventLog.asStateFlow()

    private val _isWakeLockHeld = MutableStateFlow(false)
    val isWakeLockHeld: StateFlow<Boolean> = _isWakeLockHeld.asStateFlow()

    private val _isServiceForeground = MutableStateFlow(false)
    val isServiceForeground: StateFlow<Boolean> = _isServiceForeground.asStateFlow()

    private val _dailySlots = MutableStateFlow<List<DailySlotWithCompletion>>(emptyList())
    val dailySlots: StateFlow<List<DailySlotWithCompletion>> = _dailySlots.asStateFlow()

    private val _isZeroSlotDemoMode = MutableStateFlow(false)
    val isZeroSlotDemoMode: StateFlow<Boolean> = _isZeroSlotDemoMode.asStateFlow()

    private val _demoCompletionsCount = MutableStateFlow(0)
    val demoCompletionsCount: StateFlow<Int> = _demoCompletionsCount.asStateFlow()

    private val _realCompletionsCount = MutableStateFlow(0)
    val realCompletionsCount: StateFlow<Int> = _realCompletionsCount.asStateFlow()

    private val _weeklyOverview = MutableStateFlow(WeeklyOverviewState())
    val weeklyOverview: StateFlow<WeeklyOverviewState> = _weeklyOverview.asStateFlow()

    private val _storyState = MutableStateFlow(StoryReaderUiState())
    val storyState: StateFlow<StoryReaderUiState> = _storyState.asStateFlow()

    private val _freeTemplates = MutableStateFlow<List<FreeIntervalTemplateEntity>>(emptyList())
    val freeTemplates: StateFlow<List<FreeIntervalTemplateEntity>> = _freeTemplates.asStateFlow()

    private val _customPrograms = MutableStateFlow<List<com.example.domain.CustomWorkoutProgram>>(emptyList())
    val customPrograms: StateFlow<List<com.example.domain.CustomWorkoutProgram>> = _customPrograms.asStateFlow()

    private val _pendingRestorePreview = MutableStateFlow<BackupPreviewInfo?>(null)
    val pendingRestorePreview: StateFlow<BackupPreviewInfo?> = _pendingRestorePreview.asStateFlow()

    private val _backupOperationBanner = MutableStateFlow<String?>(null)
    val backupOperationBanner: StateFlow<String?> = _backupOperationBanner.asStateFlow()

    private val _backupErrorMessage = MutableStateFlow<String?>(null)
    val backupErrorMessage: StateFlow<String?> = _backupErrorMessage.asStateFlow()

    private var pendingRestoreUri: Uri? = null
    private var pendingInspectUri: Uri? = null
    private var pendingInspectSizeBytes: Long = 0L
    private var pendingRestorePassword: CharArray? = null

    private val _backupOperationInProgress = MutableStateFlow(false)
    val backupOperationInProgress: StateFlow<Boolean> = _backupOperationInProgress.asStateFlow()

    private val _pendingBackupPasswordRequest = MutableStateFlow(false)
    val pendingBackupPasswordRequest: StateFlow<Boolean> = _pendingBackupPasswordRequest.asStateFlow()

    private val _dataOperationInProgress = MutableStateFlow(false)
    val dataOperationInProgress: StateFlow<Boolean> = _dataOperationInProgress.asStateFlow()

    private val _dataOperationMessage = MutableStateFlow<String?>(null)
    val dataOperationMessage: StateFlow<String?> = _dataOperationMessage.asStateFlow()

    private val _dataOperationError = MutableStateFlow<String?>(null)
    val dataOperationError: StateFlow<String?> = _dataOperationError.asStateFlow()

    private val _dataRevision = MutableStateFlow(0)
    val dataRevision: StateFlow<Int> = _dataRevision.asStateFlow()

    private val _lastCompletedSlotDifficulty = MutableStateFlow<WorkoutDifficulty?>(null)
    val lastCompletedSlotDifficulty: StateFlow<WorkoutDifficulty?> = _lastCompletedSlotDifficulty.asStateFlow()

    private val _celebratedMilestone = MutableStateFlow<com.example.data.StreakMilestoneInfo?>(null)
    val celebratedMilestone: StateFlow<com.example.data.StreakMilestoneInfo?> = _celebratedMilestone.asStateFlow()

    private val _databaseErrorMessage = MutableStateFlow<String?>(null)
    val databaseErrorMessage: StateFlow<String?> = _databaseErrorMessage.asStateFlow()

    private val _restoreRecoveryState = MutableStateFlow(RestoreRecoveryState.CHECKING)
    val restoreRecoveryState: StateFlow<RestoreRecoveryState> = _restoreRecoveryState.asStateFlow()

    private val _restoreRecoveryMessage = MutableStateFlow<String?>(null)
    val restoreRecoveryMessage: StateFlow<String?> = _restoreRecoveryMessage.asStateFlow()

    private val _restoreRecoveryIssue = MutableStateFlow(RestoreRecoveryIssue.NONE)
    val restoreRecoveryIssue: StateFlow<RestoreRecoveryIssue> = _restoreRecoveryIssue.asStateFlow()

    @Volatile
    private var userDataInitialized = false
    @Volatile
    private var initialDataLoaded = false
    private var restoreRecoveryJob: Job? = null

    private val _periodAutoAdvanceState = MutableStateFlow(PeriodAutoAdvanceState())
    val periodAutoAdvanceState: StateFlow<PeriodAutoAdvanceState> = _periodAutoAdvanceState.asStateFlow()

    private var autoAdvanceJob: Job? = null

    private val phaseEngine: PhaseEngine = PhaseEngine(
        clock = { SystemClock.elapsedRealtime() },
        onSignal = { signal, packSnapshot, metronomeSnapshot ->
            val snap = _engineSnapshot.value
            val settings = _settings.value
            val halfwayRep = (snap.totalRepetitions / 2).coerceAtLeast(2)
            val isContraction = signal == SignalType.CONTRACTION
            val isFinal = isContraction && snap.totalRepetitions >= 4 &&
                snap.currentRepetition == snap.totalRepetitions
            val isHalfway = isContraction && snap.totalRepetitions >= 4 &&
                snap.currentRepetition == halfwayRep && !isFinal
            val soundBeaconCue = when {
                isFinal && settings.soundLastRepetitionEnabled -> "FINAL_REP"
                isHalfway && settings.soundMidpointEnabled -> "HALFWAY"
                else -> null
            }
            val vibrationBeaconCue = when {
                isFinal -> "FINAL_REP"
                isHalfway -> "HALFWAY"
                else -> null
            }
            val allowSound = when (signal) {
                SignalType.PREP_TICK -> settings.soundPreparationEnabled
                SignalType.CONTRACTION -> when {
                    isFinal -> settings.soundLastRepetitionEnabled || settings.soundContractionEnabled
                    isHalfway -> settings.soundMidpointEnabled || settings.soundContractionEnabled
                    else -> settings.soundContractionEnabled
                }
                SignalType.RELAXATION -> settings.soundRelaxationEnabled
                SignalType.SET_COMPLETED,
                SignalType.GROUP_COMPLETED -> settings.soundCompletionEnabled
                SignalType.METRONOME_TICK,
                SignalType.PAUSED -> true
            }
            val allowVibration = when (signal) {
                SignalType.METRONOME_TICK -> false
                SignalType.PREP_TICK -> settings.vibrationMasterEnabled && settings.vibrationPreparationEnabled
                SignalType.CONTRACTION,
                SignalType.PAUSED -> settings.vibrationMasterEnabled && settings.vibrationContractionEnabled
                SignalType.RELAXATION -> settings.vibrationMasterEnabled && settings.vibrationRelaxationEnabled
                SignalType.SET_COMPLETED -> settings.vibrationMasterEnabled && settings.vibrationTransitionEnabled
                SignalType.GROUP_COMPLETED -> settings.vibrationMasterEnabled && settings.vibrationCompletionEnabled
            }
            if (allowSound || allowVibration) {
                audioVibrationEngine?.playSignal(
                    signal = signal,
                    settings = settings,
                    isSamplePreview = false,
                    packOverride = packSnapshot,
                    metronomeStyleOverride = metronomeSnapshot,
                    pocketBeaconCue = if (isContraction) soundBeaconCue else null,
                    vibrationBeaconCue = if (isContraction) vibrationBeaconCue else null,
                    soundAllowed = allowSound,
                    vibrationAllowed = allowVibration
                )
            }
        },
        onLog = { category, message ->
            appendLog(category, message)
        },
        onCheckpoint = { snapshot, trigger ->
            _engineSnapshot.value = snapshot
            if (snapshot.status == RunStatus.COMPLETED || snapshot.status == RunStatus.STOPPED) {
                // Завершение/остановка (в том числе естественное завершение в фоне) освобождает аудиофокус.
                audioVibrationEngine?.abandonSessionAudioFocus()
            }
            persistCheckpointAsync(snapshot, trigger)
        }
    )

    private val _engineSnapshot = MutableStateFlow(phaseEngine.currentSnapshot())
    val engineSnapshot: StateFlow<PhaseEngineSnapshot> = _engineSnapshot.asStateFlow()

    val availableProtocols: List<DemoProtocolConfig> = DEFAULT_DEMO_PROTOCOLS

    @Synchronized
    fun ensureInitialized(context: Context) {
        if (appContext == null) {
            val appCtx = context.applicationContext
            appContext = appCtx
            val audioEngine = AudioVibrationEngine(
                context = appCtx,
                onAudioFocusLost = { reasonRu ->
                    onExternalInterruption(reasonRu)
                },
                onLog = { category, message ->
                    appendLog(category, message)
                }
            )
            audioVibrationEngine = audioEngine

            val prefs = PreferencesRepository(appCtx)
            preferencesRepository = prefs

            val db = VelarisDatabase.getInstance(appCtx)
            val repo = WorkoutPersistenceRepository(db.velarisDao(), timeProvider)
            persistenceRepository = repo

            val storyRepo = StoryRepository(appCtx, db.velarisDao(), timeProvider)
            storyRepository = storyRepo

            val backupManager = BackupRestoreManager(
                context = appCtx,
                dao = db.velarisDao(),
                preferencesRepository = prefs,
                storyRepository = storyRepo,
                timeProvider = timeProvider
            )
            backupRestoreManager = backupManager
            dataManagementManager = DataManagementManager(appCtx, db.velarisDao(), prefs, storyRepo)

            coordinatorScope.launch {
                audioEngine.audioDiagnostics.collect { list ->
                    _audioDiagnostics.value = list
                }
            }

            coordinatorScope.launch {
                prefs.signalSettingsFlow.collect { loadedSettings ->
                    val prevRealEnabled = _settings.value.isRealProgramEnabled
                    val prevFrozen = _settings.value.frozenDates
                    val today = timeProvider.currentLocalDate()
                    if (isRecoveryBlocked()) {
                        // До завершения проверки не перезаписываем пользовательские настройки.
                        _settings.value = loadedSettings
                    } else if (loadedSettings.lastPsychologyUnlockDate.isNotEmpty() &&
                        loadedSettings.lastPsychologyUnlockDate != today &&
                        loadedSettings.unlockedPsychologyTilesCount < 100
                    ) {
                        val nextUnlocked = (loadedSettings.unlockedPsychologyTilesCount + 1).coerceIn(1, 100)
                        val updated = loadedSettings.copy(
                            unlockedPsychologyTilesCount = nextUnlocked,
                            lastPsychologyUnlockDate = today
                        )
                        _settings.value = updated
                        prefs.updateSettings(updated)
                    } else if (loadedSettings.lastPsychologyUnlockDate.isEmpty()) {
                        val initialized = loadedSettings.copy(lastPsychologyUnlockDate = today)
                        _settings.value = initialized
                        prefs.updateSettings(initialized)
                    } else {
                        _settings.value = loadedSettings
                    }
                    phaseEngine.isMetronomeEnabled = _settings.value.metronomeEnabled
                    phaseEngine.preparationDurationMs = _settings.value.preparationDurationSeconds * 1_000L
                    refreshHardwareStatus()
                    if (!isRecoveryBlocked() &&
                        (prevRealEnabled != _settings.value.isRealProgramEnabled || prevFrozen != _settings.value.frozenDates)
                    ) {
                        refreshDailySlotsAsync()
                    }
                }
            }

            val pendingRecovery = backupManager.hasPendingJournalOnDisk() ||
                DataManagementManager.isFullDeletionPending(appCtx)
            if (pendingRecovery) {
                // Автоматическая попытка восстановления выполняется один раз при запуске процесса.
                _restoreRecoveryState.value = RestoreRecoveryState.CHECKING
                restoreRecoveryJob = coordinatorScope.launch {
                    initializePersistenceAndRecover(repo, storyRepo)
                }
            } else {
                _restoreRecoveryState.value = RestoreRecoveryState.COMPLETED
                _restoreRecoveryMessage.value = null
                restoreRecoveryJob = coordinatorScope.launch {
                    initializePersistenceAndRecover(repo, storyRepo)
                }
            }

            refreshHardwareStatus()
            appendLog(
                "INIT",
                "Инициализировано приложение Velaris v0.7.0-v1.4 (versionCode 7)"
            )
        }
    }

    /** Признак незавершённого восстановления или очистки: операции записи заблокированы. */
    fun isRestoreRecoveryPending(): Boolean = _restoreRecoveryState.value != RestoreRecoveryState.COMPLETED

    private fun isRecoveryBlocked(): Boolean = isRestoreRecoveryPending()

    private fun recoveryBlockedReason(): String? = when (_restoreRecoveryState.value) {
        RestoreRecoveryState.REQUIRES_ATTENTION ->
            if (_restoreRecoveryIssue.value == RestoreRecoveryIssue.FULL_DELETION) {
                "Незавершённое полное удаление данных требует внимания. Нажмите «Повторить удаление данных»."
            } else {
                "Прерванное восстановление данных требует внимания. Нажмите «Повторить восстановление»."
            }
        RestoreRecoveryState.CHECKING,
        RestoreRecoveryState.IN_PROGRESS ->
            "Дождитесь завершения проверки и восстановления данных после прошлого запуска."
        RestoreRecoveryState.COMPLETED -> null
    }

    fun retryRestoreRecovery() {
        if (_restoreRecoveryState.value != RestoreRecoveryState.REQUIRES_ATTENTION) return
        if (restoreRecoveryJob?.isActive == true) return
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            _restoreRecoveryMessage.value =
                "Завершите или остановите тренировку перед повторным восстановлением данных."
            return
        }
        val repo = persistenceRepository ?: return
        val story = storyRepository ?: return
        _restoreRecoveryState.value = RestoreRecoveryState.IN_PROGRESS
        _restoreRecoveryMessage.value = if (_restoreRecoveryIssue.value == RestoreRecoveryIssue.FULL_DELETION) {
            "Повторное завершение полного удаления данных…"
        } else {
            "Повторная проверка и восстановление данных…"
        }
        restoreRecoveryJob = coordinatorScope.launch {
            if (performStartupRecovery()) {
                if (!userDataInitialized) {
                    loadInitialUserData(repo, story)
                }
                _backupErrorMessage.value = null
            }
        }
    }

    private suspend fun initializePersistenceAndRecover(
        repo: WorkoutPersistenceRepository,
        storyRepo: StoryRepository
    ) {
        if (userDataInitialized) return
        if (!performStartupRecovery()) return
        loadInitialUserData(repo, storyRepo)
    }

    /**
     * Проверка при запуске и однократное восстановление. Возвращает true только после разрешения
     * всех незавершённых операций; иначе переводит экран в REQUIRES_ATTENTION и блокирует запись.
     */
    private suspend fun performStartupRecovery(): Boolean {
        val appCtx = appContext ?: return false
        try {
            val deletionPending = DataManagementManager.isFullDeletionPending(appCtx)
            val journalPending = backupRestoreManager?.hasPendingJournalOnDisk() == true
            if (!deletionPending && !journalPending) {
                _restoreRecoveryIssue.value = RestoreRecoveryIssue.NONE
                _restoreRecoveryState.value = RestoreRecoveryState.COMPLETED
                _restoreRecoveryMessage.value = null
                return true
            }
            _restoreRecoveryIssue.value = if (deletionPending) {
                RestoreRecoveryIssue.FULL_DELETION
            } else {
                RestoreRecoveryIssue.RESTORE_JOURNAL
            }
            _restoreRecoveryState.value = RestoreRecoveryState.IN_PROGRESS
            _restoreRecoveryMessage.value = if (deletionPending) {
                "Завершение полного удаления данных…"
            } else {
                "Проверка и восстановление данных…"
            }

            if (deletionPending) {
                val manager = dataManagementManager ?: return failRecovery(
                    "Не удалось завершить полное удаление данных: хранилище ещё не готово. Повторите попытку."
                )
                val result = manager.resumePendingFullDeletionIfNeeded()
                if (result != null && result.isFailure) {
                    val err = result.exceptionOrNull()
                    return failRecovery(
                        "Не удалось завершить полное удаление данных: ${err?.message ?: "неизвестный сбой"}. Повторите попытку."
                    )
                }
                if (result != null) {
                    appendLog("DATA_DELETE", "Завершена отложенная полная очистка локальных данных")
                }
            }

            if (journalPending || backupRestoreManager?.hasPendingJournalOnDisk() == true) {
                val manager = backupRestoreManager ?: return failRecovery(
                    "Не удалось проверить журнал восстановления: менеджер ещё не готов. Повторите попытку."
                )
                val outcome = manager.recoverInterruptedRestore()
                when (outcome.status) {
                    BackupRestoreManager.JournalRecoveryStatus.NONE -> Unit
                    BackupRestoreManager.JournalRecoveryStatus.RECOVERED -> appendLog(
                        "RESTORE_RECOVERY",
                        "Выполнен аварийный откат прерванного восстановления данных"
                    )
                    BackupRestoreManager.JournalRecoveryStatus.COMPLETED -> appendLog(
                        "RESTORE_RECOVERY",
                        "Очищены остатки уже завершённого восстановления данных"
                    )
                    BackupRestoreManager.JournalRecoveryStatus.REQUIRES_ATTENTION -> return failRecovery(
                        outcome.messageRu
                            ?: "Прерванное восстановление требует внимания. Текущие данные сохранены; повторите попытку."
                    )
                }
            }

            _restoreRecoveryIssue.value = RestoreRecoveryIssue.NONE
            _restoreRecoveryState.value = RestoreRecoveryState.COMPLETED
            _restoreRecoveryMessage.value = null
            return true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            return failRecovery(
                "Не удалось проверить данные после прошлого запуска: ${e.message ?: "неизвестный сбой"}. Повторите попытку."
            )
        }
    }

    private fun failRecovery(message: String): Boolean {
        _restoreRecoveryState.value = RestoreRecoveryState.REQUIRES_ATTENTION
        _restoreRecoveryMessage.value = message
        appendLog("RESTORE_RECOVERY", "Восстановление требует внимания: ${message.take(160)}")
        return false
    }

    private suspend fun loadInitialUserData(
        repo: WorkoutPersistenceRepository,
        storyRepo: StoryRepository
    ) {
        if (userDataInitialized) return
        userDataInitialized = true
        initialDataLoaded = false
        try {
            // После восстановления загружаем актуальные настройки без записи в хранилище.
            _settings.value = preferencesRepository?.signalSettingsFlow?.first() ?: _settings.value
            phaseEngine.isMetronomeEnabled = _settings.value.metronomeEnabled
            phaseEngine.preparationDurationMs = _settings.value.preparationDurationSeconds * 1_000L
            runCatching { backupRestoreManager?.cleanupTemporaryFiles() }
            val isDemo = isCurrentModeDemo()
            val slots = repo.getOrCreateDailySlots(
                localDate = activeDateKey(),
                planId = activePlanId(),
                isDemo = isDemo
            )
            _dailySlots.value = slots
            _demoCompletionsCount.value = repo.countDemoCompletions()
            _realCompletionsCount.value = repo.countRealCompletions()
            _weeklyOverview.value = repo.loadWeeklyOverview(
                todayDateStr = timeProvider.currentLocalDate(),
                selectedDateStr = _weeklyOverview.value.selectedDate.ifEmpty { null },
                manualFrozenDates = _settings.value.frozenDates
            )

            // Загружаем офлайн-читалку независимо (ошибки читалки изолированы внутри StoryRepository)
            _storyState.value = storyRepo.loadReaderState()

            // Инициализируем 5 слотов свободного режима
            repo.ensureFreeTemplatesSeeded()
            _freeTemplates.value = repo.getAllFreeTemplates()
            _customPrograms.value = repo.getAllCustomPrograms()
            recomputeMuscleBalanceStateSuspend()

            val firstTargetSlot = slots.firstOrNull { !it.isCompleted }?.slot ?: slots.firstOrNull()?.slot
            if (firstTargetSlot != null) {
                val proto = repo.slotToProtocolConfig(firstTargetSlot)
                synchronized(this@BenchSessionCoordinator) {
                    if (phaseEngine.selectProtocolIfIdle(proto)) {
                        _engineSnapshot.value = phaseEngine.currentSnapshot()
                    }
                }
            }

            // Не восстанавливаем как «прерванную» только что запущенную в памяти тренировку,
            // пока фоновая инициализация ещё завершается.
            val recovered = if (phaseEngine.currentSnapshot().isActiveOrPaused) {
                null
            } else {
                repo.recoverInterruptedRunAfterProcessDeath()
            }
            if (recovered != null) {
                val restoredProto = DemoProtocolConfig(
                    id = recovered.slotId,
                    titleRu = recovered.titleRu,
                    contractionMs = recovered.contractionMs,
                    relaxationMs = recovered.relaxationMs,
                    repetitions = recovered.repetitions,
                    isLastInGroup = recovered.isLastInGroup,
                    group = PlanGroup.fromCode(recovered.groupCode),
                    setsCount = recovered.setsCount,
                    restBetweenSetsMs = recovered.restBetweenSetsMs
                )
                val restoredPhase = runCatching { PhaseType.valueOf(recovered.currentPhase) }
                    .getOrDefault(PhaseType.CONTRACTION)
                synchronized(this@BenchSessionCoordinator) {
                    val snap = phaseEngine.restoreInterruptedFromCheckpoint(
                        protocol = restoredProto,
                        runId = recovered.id,
                        slotId = recovered.slotId,
                        startDate = recovered.startDate,
                        zoneId = recovered.zoneId,
                        isDemo = recovered.isDemo,
                        isFreeMode = recovered.isFreeMode,
                        soundPackSnapshot = SoundPack.fromId(recovered.soundPackIdSnapshot),
                        metronomeStyleSnapshot = MetronomeTickStyle.fromId(recovered.metronomeStyleIdSnapshot),
                        currentRepetition = recovered.currentRepetition,
                        currentPhase = restoredPhase,
                        phaseRemainingMs = recovered.phaseRemainingMs,
                        confirmedActiveMs = recovered.confirmedActiveMs,
                        interruptionReason = recovered.interruptionReason
                            ?: "Восстановлена прерванная попытка без начисления времени простоя",
                        currentSet = recovered.currentSet,
                        isInterSetRest = recovered.isInterSetRest,
                        customBlocks = recovered.customBlocksJson?.let(com.example.data.CustomProgramJsonParser::deserializeBlocks).orEmpty(),
                        customStepIndex = recovered.customStepIndex ?: 0
                    )
                    _engineSnapshot.value = snap
                }
            }
            _databaseErrorMessage.value = null
            initialDataLoaded = true
        } catch (e: Exception) {
            val errMsg = "Ошибка локальной базы данных: ${e.javaClass.simpleName}. Данные сессии защищены в памяти."
            _databaseErrorMessage.value = errMsg
            appendLog("DB_ERR", errMsg)
            userDataInitialized = false
        }
    }

    internal fun isInitialDataLoadedForTests(): Boolean = initialDataLoaded

    private fun isCurrentModeDemo(): Boolean {
        return _isZeroSlotDemoMode.value
    }

    private fun activeDateKey(): String {
        val today = timeProvider.currentLocalDate()
        return if (_isZeroSlotDemoMode.value) "${today}_rest" else today
    }

    private fun activePlanId(): String {
        return if (_isZeroSlotDemoMode.value) {
            WorkoutPersistenceRepository.DEMO_PLAN_ZERO_SLOTS
        } else {
            WorkoutPersistenceRepository.REAL_PLAN_STANDARD_3
        }
    }

    fun setZeroSlotDemoMode(enabled: Boolean) {
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            appendLog("PLAN", "Нельзя переключать режим плана во время активной или приостановленной попытки")
            return
        }
        _isZeroSlotDemoMode.value = enabled
        appendLog(
            "PLAN",
            if (enabled) {
                "Включён тестовый режим N=0 («Сегодня без тренировок»)"
            } else {
                "Включён план дня (3 подхода)"
            }
        )
        refreshDailySlotsAsync()
    }

    fun refreshDailySlotsAsync() {
        if (isRecoveryBlocked()) return
        val repo = persistenceRepository ?: return
        coordinatorScope.launch {
            try {
                if (isRecoveryBlocked()) return@launch
                val isDemo = isCurrentModeDemo()
                val slots = repo.getOrCreateDailySlots(
                    localDate = activeDateKey(),
                    planId = activePlanId(),
                    isDemo = isDemo
                )
                _dailySlots.value = slots
                _demoCompletionsCount.value = repo.countDemoCompletions()
                _realCompletionsCount.value = repo.countRealCompletions()
                _weeklyOverview.value = repo.loadWeeklyOverview(
                    todayDateStr = timeProvider.currentLocalDate(),
                    selectedDateStr = _weeklyOverview.value.selectedDate.ifEmpty { null },
                    manualFrozenDates = _settings.value.frozenDates
                )
                recomputeMuscleBalanceStateSuspend()

                if (slots.isNotEmpty() && !phaseEngine.currentSnapshot().isActiveOrPaused) {
                    val currentId = phaseEngine.currentSnapshot().protocol.id
                    if (slots.none { it.slot.id == currentId }) {
                        val target = slots.firstOrNull { !it.isCompleted }?.slot ?: slots.first().slot
                        val proto = repo.slotToProtocolConfig(target)
                        synchronized(this@BenchSessionCoordinator) {
                            if (phaseEngine.selectProtocolIfIdle(proto)) {
                                _engineSnapshot.value = phaseEngine.currentSnapshot()
                            }
                        }
                    }
                }
                _databaseErrorMessage.value = null
            } catch (e: Exception) {
                val errMsg = "Не удалось обновить слоты плана: ${e.javaClass.simpleName}"
                _databaseErrorMessage.value = errMsg
                appendLog("DB_ERR", errMsg)
            }
        }
    }

    private suspend fun recomputeMuscleBalanceStateSuspend() {
        val ctx = appContext ?: return
        runCatching {
            val dao = VelarisDatabase.getInstance(ctx).velarisDao()
            val runs = dao.getRealWorkoutRuns()
            val completions = dao.getRealWorkoutCompletions()
            _muscleBalanceState.value = MuscleBalanceEvaluator.evaluate(
                dailySlots = _dailySlots.value,
                weeklyOverview = _weeklyOverview.value,
                completedRuns = runs,
                completions = completions,
                freeTemplates = _freeTemplates.value,
                customPrograms = _customPrograms.value
            )
        }
    }

    fun selectWeeklyOverviewDate(localDate: String) {
        val repo = persistenceRepository ?: return
        coordinatorScope.launch {
            runCatching {
                _weeklyOverview.value = repo.loadWeeklyOverview(
                    todayDateStr = timeProvider.currentLocalDate(),
                    selectedDateStr = localDate,
                    manualFrozenDates = _settings.value.frozenDates
                )
                recomputeMuscleBalanceStateSuspend()
            }
        }
    }

    fun toggleFreezeDate(localDate: String) {
        if (isRecoveryBlocked()) return
        val currentFrozen = _settings.value.frozenDates
        val updatedFrozen = if (localDate in currentFrozen) {
            currentFrozen - localDate
        } else {
            currentFrozen + localDate
        }
        updateSettings { it.copy(frozenDates = updatedFrozen) }
        val repo = persistenceRepository ?: return
        coordinatorScope.launch {
            runCatching {
                _weeklyOverview.value = repo.loadWeeklyOverview(
                    todayDateStr = timeProvider.currentLocalDate(),
                    selectedDateStr = localDate,
                    manualFrozenDates = updatedFrozen
                )
                recomputeMuscleBalanceStateSuspend()
            }
        }
    }

    fun rateLastCompletedSlotDifficulty(difficulty: WorkoutDifficulty?) {
        if (isRecoveryBlocked()) return
        val slotId = _engineSnapshot.value.slotId ?: return
        val repo = persistenceRepository ?: return
        _lastCompletedSlotDifficulty.value = difficulty
        coordinatorScope.launch {
            runCatching {
                repo.updateCompletionDifficulty(slotId = slotId, difficulty = difficulty)
                refreshDailySlotsAsync()
            }
        }
    }

    fun prepareMarkdownImportFromUri(context: Context, uri: Uri) {
        if (isRecoveryBlocked()) return
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            try {
                val resolver = context.contentResolver
                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "book.md"
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && cursor.moveToFirst()) {
                        val queried = cursor.getString(nameIndex)
                        if (!queried.isNullOrBlank()) {
                            displayName = queried
                        }
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalArgumentException("Не удалось открыть выбранный документ.")
                val newState = repo.prepareImportPreview(rawBytes = bytes, fileName = displayName)
                _storyState.value = newState
                val preview = newState.pendingImportPreview
                if (preview != null) {
                    appendLog(
                        "BOOK",
                        "Подготовлен предпросмотр файла «${preview.fileName}»: актов=${preview.actCount}, глав=${preview.chapterCount}, sha256=${preview.sha256Hex.take(12)}..."
                    )
                }
            } catch (e: Exception) {
                _storyState.value = repo.loadReaderState(
                    errorBannerRu = "Не удалось прочитать выбранный файл (${e.javaClass.simpleName}). Текущая книга сохранена."
                )
            }
        }
    }

    fun prepareMarkdownImportBytes(rawBytes: ByteArray, fileName: String) {
        if (isRecoveryBlocked()) return
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.prepareImportPreview(rawBytes = rawBytes, fileName = fileName)
        }
    }

    fun updateImportPreviewHeadingLevels(actHeadingLevel: Int, chapterHeadingLevel: Int) {
        if (isRecoveryBlocked()) return
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.updatePreviewHeadingLevels(actHeadingLevel, chapterHeadingLevel)
        }
    }

    fun confirmPendingMarkdownImport() {
        if (isRecoveryBlocked()) return
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            val state = repo.confirmPendingImport()
            _storyState.value = state
            if (state.hasImportedBook) {
                appendLog(
                    "BOOK",
                    "Импортирована книга (файл=${state.fileName}, актов=${state.actCount}, глав=${state.chapterCount}, sha256=${state.sha256Hex.take(12)}...)"
                )
            }
        }
    }

    fun cancelPendingMarkdownImport() {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.cancelPendingImport()
        }
    }

    fun importNeutralTestMarkdown() {
        if (isRecoveryBlocked()) return
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            val state = repo.importNeutralTestSample()
            _storyState.value = state
            appendLog(
                "BOOK",
                "Импортирован нейтральный тестовый макет Markdown (${state.actCount} акта, ${state.chapterCount} глав)"
            )
        }
    }

    fun nextStoryStep() {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.nextStep()
        }
    }

    fun previousStoryStep() {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.previousStep()
        }
    }

    fun nextStoryChapter() {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.nextChapter()
        }
    }

    fun previousStoryChapter() {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.previousChapter()
        }
    }

    fun selectStoryChapter(chapterId: String) {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.selectChapter(chapterId)
        }
    }

    fun saveStoryBlockPosition(blockId: String) {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.saveBlockPosition(blockId)
        }
    }

    fun restartStoryFromBeginning() {
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.restartFromBeginning()
        }
    }

    fun removeImportedBook() {
        if (isRecoveryBlocked()) return
        val repo = storyRepository ?: return
        coordinatorScope.launch {
            _storyState.value = repo.removeImportedBook()
            appendLog("BOOK", "Импортированная книга удалена из внутреннего хранилища по подтверждению пользователя")
        }
    }

    // --- Резервное копирование и атомарное восстановление данных (v1.2 + этап 4.3) ---

    private fun backupOperationBlockedMessage(): String? = when {
        isRecoveryBlocked() -> recoveryBlockedReason()
        phaseEngine.currentSnapshot().isActiveOrPaused ->
            "Нельзя выполнять операции с копией во время активной или приостановленной тренировки. Завершите или остановите подход."
        _dataOperationInProgress.value -> "Дождитесь завершения операции с личными данными."
        _backupOperationInProgress.value -> "Дождитесь завершения текущей операции с резервной копией."
        else -> null
    }

    fun createBackupToUri(context: Context, uri: Uri) {
        createBackupToUri(context, uri, BackupCreationOptions())
    }

    fun createBackupToUri(context: Context, uri: Uri, options: BackupCreationOptions) {
        backupOperationBlockedMessage()?.let {
            if (!_backupOperationInProgress.value) _backupErrorMessage.value = it
            return
        }
        val manager = backupRestoreManager ?: return
        val passwordCopy = options.password?.copyOf()
        val effectiveOptions = options.copy(password = passwordCopy)
        _backupOperationInProgress.value = true
        _backupErrorMessage.value = null
        coordinatorScope.launch {
            try {
                val manifestResult: Result<BackupManifest> = context.contentResolver.openOutputStream(uri)?.use { out ->
                    manager.createBackup(out, options = effectiveOptions)
                } ?: Result.failure(IllegalArgumentException("Не удалось открыть файл для записи резервной копии."))
                manifestResult.fold(
                    onSuccess = { manifest ->
                        val bookInfo = if (manifest.hasBook) ", с книгой" else ""
                        _backupOperationBanner.value = "Резервная копия успешно сохранена (${manifest.workoutCount} тренировок$bookInfo)."
                        _backupErrorMessage.value = null
                        appendLog(
                            "BACKUP",
                            "Резервная копия сохранена (тренировок=${manifest.workoutCount}, книга=${if (manifest.hasBook) "да" else "нет"}, защищена=${options.isEncrypted})"
                        )
                    },
                    onFailure = { err ->
                        _backupErrorMessage.value = "Ошибка сохранения копии: ${err.message ?: "неизвестный сбой"}"
                        _backupOperationBanner.value = null
                        appendLog("BACKUP_ERROR", "Ошибка создания копии: ${err.javaClass.simpleName}")
                    }
                )
            } catch (e: Exception) {
                _backupErrorMessage.value = "Ошибка записи файла копии: ${e.message ?: "неизвестный сбой"}"
                _backupOperationBanner.value = null
                appendLog("BACKUP_ERROR", "Исключение при записи копии: ${e.javaClass.simpleName}")
            } finally {
                passwordCopy?.fill('\u0000')
                _backupOperationInProgress.value = false
            }
        }
    }

    fun inspectBackupFromUri(context: Context, uri: Uri) {
        backupOperationBlockedMessage()?.let {
            if (!_backupOperationInProgress.value) _backupErrorMessage.value = it
            return
        }
        val manager = backupRestoreManager ?: return
        _backupOperationInProgress.value = true
        _backupErrorMessage.value = null
        coordinatorScope.launch {
            try {
                var sizeBytes = 0L
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && cursor.moveToFirst()) sizeBytes = cursor.getLong(sizeIndex)
                }
                val previewResult: Result<BackupPreviewInfo> = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    manager.inspectBackup(inputStream, sizeBytes, password = null)
                } ?: Result.failure(IllegalArgumentException("Не удалось открыть выбранный файл резервной копии."))
                val failure = previewResult.exceptionOrNull()
                if (failure is BackupPasswordRequiredException) {
                    pendingInspectUri = uri
                    pendingInspectSizeBytes = sizeBytes
                    pendingRestoreUri = null
                    pendingRestorePassword?.fill('\u0000')
                    pendingRestorePassword = null
                    _pendingRestorePreview.value = null
                    _pendingBackupPasswordRequest.value = true
                    _backupErrorMessage.value = null
                } else {
                    previewResult.fold(
                        onSuccess = { preview ->
                            pendingInspectUri = null
                            pendingRestoreUri = uri
                            pendingRestorePassword?.fill('\u0000')
                            pendingRestorePassword = null
                            _pendingBackupPasswordRequest.value = false
                            _pendingRestorePreview.value = preview
                            _backupErrorMessage.value = null
                            appendLog(
                                "BACKUP_INSPECT",
                                "Проверен архив резервной копии (тренировок=${preview.workoutCount}, книга=${if (preview.hasBook) "да" else "нет"}, заметки=${if (preview.hasOporaNotes) "да" else "нет"})"
                            )
                        },
                        onFailure = { err ->
                            pendingInspectUri = null
                            pendingRestoreUri = null
                            _pendingRestorePreview.value = null
                            _backupErrorMessage.value = "Файл не является корректной резервной копией Velaris: ${err.message ?: "некорректный формат"}"
                            appendLog("BACKUP_ERROR", "Ошибка проверки архива копии: ${err.javaClass.simpleName}")
                        }
                    )
                }
            } catch (e: Exception) {
                pendingInspectUri = null
                pendingRestoreUri = null
                _pendingRestorePreview.value = null
                _backupErrorMessage.value = "Не удалось открыть архив: ${e.message ?: "неизвестный сбой"}"
                appendLog("BACKUP_ERROR", "Исключение при открытии архива: ${e.javaClass.simpleName}")
            } finally {
                _backupOperationInProgress.value = false
            }
        }
    }

    fun submitBackupPassword(password: CharArray) {
        recoveryBlockedReason()?.let {
            _backupErrorMessage.value = it
            return
        }
        val uri = pendingInspectUri ?: return
        if (_backupOperationInProgress.value) return
        val manager = backupRestoreManager ?: return
        val ctx = appContext ?: return
        if (password.isEmpty()) {
            _backupErrorMessage.value = "Введите пароль защищённой резервной копии."
            return
        }
        val passwordCopy = password.copyOf()
        _pendingBackupPasswordRequest.value = false
        _backupOperationInProgress.value = true
        _backupErrorMessage.value = null
        coordinatorScope.launch {
            var kept = false
            try {
                val result: Result<BackupPreviewInfo> = ctx.contentResolver.openInputStream(uri)?.use { inputStream ->
                    manager.inspectBackup(inputStream, pendingInspectSizeBytes, passwordCopy)
                } ?: Result.failure(IllegalArgumentException("Не удалось открыть выбранный файл резервной копии."))
                result.fold(
                    onSuccess = { preview ->
                        pendingInspectUri = null
                        pendingRestoreUri = uri
                        pendingRestorePassword?.fill('\u0000')
                        pendingRestorePassword = passwordCopy
                        kept = true
                        _pendingRestorePreview.value = preview
                        _backupErrorMessage.value = null
                        appendLog(
                            "BACKUP_INSPECT",
                            "Проверен защищённый архив (тренировок=${preview.workoutCount}, заметки=${if (preview.hasOporaNotes) "да" else "нет"})"
                        )
                    },
                    onFailure = { err ->
                        pendingInspectUri = null
                        pendingRestoreUri = null
                        _pendingRestorePreview.value = null
                        _backupErrorMessage.value = when (err) {
                            is com.example.data.BackupWrongPasswordException ->
                                "Неверный пароль или повреждённая защищённая копия. Текущие данные не изменены."
                            else -> "Не удалось открыть защищённую копию: ${err.message ?: "неизвестный сбой"}"
                        }
                        appendLog("BACKUP_ERROR", "Ошибка проверки защищённой копии: ${err.javaClass.simpleName}")
                    }
                )
            } catch (e: Exception) {
                _backupErrorMessage.value = "Не удалось проверить защищённую копию: ${e.message ?: "неизвестный сбой"}"
                appendLog("BACKUP_ERROR", "Исключение проверки защищённой копии: ${e.javaClass.simpleName}")
            } finally {
                if (!kept) passwordCopy.fill('\u0000')
                _backupOperationInProgress.value = false
            }
        }
    }

    fun cancelBackupPasswordRequest() {
        pendingInspectUri = null
        pendingInspectSizeBytes = 0L
        _pendingBackupPasswordRequest.value = false
    }

    fun confirmPendingRestore(context: Context) {
        recoveryBlockedReason()?.let {
            _backupErrorMessage.value = it
            return
        }
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            _backupErrorMessage.value = "Нельзя восстанавливать данные во время активной тренировки."
            return
        }
        if (_dataOperationInProgress.value || _backupOperationInProgress.value) {
            _backupErrorMessage.value = "Дождитесь завершения текущей операции."
            return
        }
        val targetUri = pendingRestoreUri ?: return
        val manager = backupRestoreManager ?: return
        val password = pendingRestorePassword?.copyOf()
        _backupOperationInProgress.value = true
        _backupErrorMessage.value = null
        coordinatorScope.launch {
            var completed = false
            try {
                val restoreResult: Result<BackupManifest> = context.contentResolver.openInputStream(targetUri)?.use { inputStream ->
                    manager.restoreBackup(inputStream, isWorkoutActiveOrPaused = false, password = password)
                } ?: Result.failure(IllegalArgumentException("Не удалось прочитать файл резервной копии."))
                restoreResult.fold(
                    onSuccess = { manifest ->
                        completed = true
                        pendingRestoreUri = null
                        pendingInspectUri = null
                        pendingRestorePassword?.fill('\u0000')
                        pendingRestorePassword = null
                        _pendingRestorePreview.value = null
                        _backupErrorMessage.value = null
                        refreshStateAfterExternalDataChange(reseedPlans = false, clearLog = false)
                        val bookInfo = if (manifest.hasBook) ", с книгой" else ""
                        _backupOperationBanner.value =
                            "Данные успешно восстановлены из копии от ${manifest.createdAtRu} (${manifest.workoutCount} тренировок$bookInfo)."
                        appendLog(
                            "RESTORE",
                            "Данные восстановлены из копии: тренировок=${manifest.workoutCount}, книга=${if (manifest.hasBook) "да" else "нет"}"
                        )
                    },
                    onFailure = { err ->
                        pendingRestoreUri = null
                        pendingInspectUri = null
                        pendingRestorePassword?.fill('\u0000')
                        pendingRestorePassword = null
                        _pendingRestorePreview.value = null
                        _backupErrorMessage.value = "Восстановление не удалось: ${err.message ?: "ошибка данных"}. Текущие данные сохранены."
                        _backupOperationBanner.value = null
                        appendLog("RESTORE_ERROR", "Ошибка восстановления: ${err.javaClass.simpleName}")
                    }
                )
            } catch (e: Exception) {
                _backupErrorMessage.value = "Восстановление прервано: ${e.message ?: "неизвестный сбой"}. Текущие данные сохранены."
                _backupOperationBanner.value = null
                pendingRestoreUri = null
                pendingInspectUri = null
                pendingRestorePassword?.fill('\u0000')
                pendingRestorePassword = null
                _pendingRestorePreview.value = null
                appendLog("RESTORE_ERROR", "Исключение при восстановлении: ${e.javaClass.simpleName}")
            } finally {
                password?.fill('\u0000')
                _backupOperationInProgress.value = false
            }
        }
    }

    fun cancelPendingRestore() {
        pendingRestoreUri = null
        pendingRestorePassword?.fill('\u0000')
        pendingRestorePassword = null
        _pendingRestorePreview.value = null
    }

    fun dismissBackupBanners() {
        _backupOperationBanner.value = null
        _backupErrorMessage.value = null
    }

    suspend fun createBackupDirect(
        outputStream: OutputStream,
        options: BackupCreationOptions = BackupCreationOptions(),
    ): Result<BackupManifest> {
        recoveryBlockedReason()?.let { return Result.failure(IllegalStateException(it)) }
        val manager = backupRestoreManager ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return manager.createBackup(outputStream, options = options)
    }

    suspend fun inspectBackupDirect(
        inputStream: InputStream,
        sizeBytes: Long = 0L,
        password: CharArray? = null,
    ): Result<BackupPreviewInfo> {
        recoveryBlockedReason()?.let { return Result.failure(IllegalStateException(it)) }
        val manager = backupRestoreManager ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return manager.inspectBackup(inputStream, sizeBytes, password)
    }

    suspend fun restoreBackupDirect(
        inputStream: InputStream,
        password: CharArray? = null,
    ): Result<BackupManifest> {
        recoveryBlockedReason()?.let { return Result.failure(IllegalStateException(it)) }
        val manager = backupRestoreManager ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        val active = phaseEngine.currentSnapshot().isActiveOrPaused
        val res = manager.restoreBackup(inputStream, isWorkoutActiveOrPaused = active, password = password)
        if (res.isSuccess) {
            refreshStateAfterExternalDataChange(reseedPlans = false, clearLog = false)
        }
        return res
    }

    // --- Аварийный выход из незавершённого восстановления (этап 5.1) ---

    private fun recoveryReplacementClosedReason(): String? {
        if (_restoreRecoveryState.value != RestoreRecoveryState.REQUIRES_ATTENTION) {
            return "Выбор другой резервной копии доступен только при незавершённом восстановлении, требующем внимания."
        }
        if (_restoreRecoveryIssue.value == RestoreRecoveryIssue.FULL_DELETION) {
            return "Сначала завершите незавершённое полное удаление данных: восстановление копии сейчас недоступно."
        }
        return null
    }

    suspend fun inspectRecoveryBackup(
        context: Context,
        uri: Uri,
        password: CharArray?,
    ): Result<BackupPreviewInfo> {
        recoveryReplacementClosedReason()?.let { return Result.failure(IllegalStateException(it)) }
        val manager = backupRestoreManager
            ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return withContext(Dispatchers.IO) {
            runCatching {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalArgumentException("Не удалось открыть выбранный файл резервной копии.")
                stream.use { manager.inspectBackup(it, 0L, password).getOrThrow() }
            }
        }
    }

    internal suspend fun inspectRecoveryBackupDirect(
        inputStream: InputStream,
        password: CharArray? = null,
    ): Result<BackupPreviewInfo> {
        recoveryReplacementClosedReason()?.let { return Result.failure(IllegalStateException(it)) }
        val manager = backupRestoreManager
            ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return manager.inspectBackup(inputStream, 0L, password)
    }

    suspend fun restoreRecoveryBackup(
        context: Context,
        uri: Uri,
        password: CharArray?,
    ): Result<BackupManifest> {
        recoveryReplacementClosedReason()?.let { return Result.failure(IllegalStateException(it)) }
        val manager = backupRestoreManager
            ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return performRecoveryBackupRestore {
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalArgumentException("Не удалось открыть выбранный файл резервной копии.")
                stream.use {
                    manager.restoreBackup(
                        inputStream = it,
                        isWorkoutActiveOrPaused = false,
                        password = password,
                        replacePendingJournal = true,
                    )
                }
            }
        }
    }

    internal suspend fun restoreRecoveryBackupDirect(
        inputStream: InputStream,
        password: CharArray? = null,
    ): Result<BackupManifest> {
        recoveryReplacementClosedReason()?.let { return Result.failure(IllegalStateException(it)) }
        val manager = backupRestoreManager
            ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return performRecoveryBackupRestore {
            manager.restoreBackup(
                inputStream = inputStream,
                isWorkoutActiveOrPaused = false,
                password = password,
                replacePendingJournal = true,
            )
        }
    }

    private suspend fun performRecoveryBackupRestore(
        action: suspend () -> Result<BackupManifest>,
    ): Result<BackupManifest> {
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            return Result.failure(
                IllegalStateException("Завершите или остановите тренировку перед восстановлением данных.")
            )
        }
        if (restoreRecoveryJob?.isActive == true) {
            return Result.failure(IllegalStateException("Дождитесь завершения текущей операции восстановления."))
        }
        _restoreRecoveryState.value = RestoreRecoveryState.IN_PROGRESS
        _restoreRecoveryMessage.value = "Восстановление из выбранной резервной копии…"
        val result = try {
            action()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        if (result.isSuccess) {
            val manifest = result.getOrThrow()
            pendingRestoreUri = null
            pendingInspectUri = null
            pendingInspectSizeBytes = 0L
            pendingRestorePassword?.fill('\u0000')
            pendingRestorePassword = null
            _pendingRestorePreview.value = null
            _pendingBackupPasswordRequest.value = false
            _backupErrorMessage.value = null
            _restoreRecoveryIssue.value = RestoreRecoveryIssue.NONE
            _restoreRecoveryState.value = RestoreRecoveryState.COMPLETED
            _restoreRecoveryMessage.value = null
            val repo = persistenceRepository
            val story = storyRepository
            if (repo != null && story != null) {
                if (!userDataInitialized) {
                    loadInitialUserData(repo, story)
                } else {
                    refreshStateAfterExternalDataChange(reseedPlans = false, clearLog = false)
                }
            }
            val bookInfo = if (manifest.hasBook) ", с книгой" else ""
            _backupOperationBanner.value =
                "Данные восстановлены из выбранной копии от ${manifest.createdAtRu} (${manifest.workoutCount} тренировок$bookInfo)."
            appendLog(
                "RESTORE",
                "Данные восстановлены из выбранной резервной копии: тренировок=${manifest.workoutCount}, " +
                    "книга=${if (manifest.hasBook) "да" else "нет"}, аварийная=${if (manifest.isEmergency) "да" else "нет"}"
            )
        } else {
            val err = result.exceptionOrNull()
            if (err is kotlinx.coroutines.CancellationException) throw err
            appendLog("RESTORE_ERROR", "Ошибка восстановления выбранной копии: ${err?.javaClass?.simpleName}")
            // Приводим состояние к фактическому содержимому журналов после отката или сохранения прежнего журнала.
            val ready = try {
                performStartupRecovery()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                failRecovery(
                    "Не удалось проверить состояние журнала после неудачного восстановления: ${e.message ?: "неизвестный сбой"}."
                )
            }
            if (ready) {
                val repo = persistenceRepository
                val story = storyRepository
                if (repo != null && story != null && !userDataInitialized) {
                    loadInitialUserData(repo, story)
                }
                if (_restoreRecoveryState.value == RestoreRecoveryState.COMPLETED) {
                    _backupOperationBanner.value =
                        "Выбранную копию восстановить не удалось; прежнее состояние данных сохранено."
                }
            }
        }
        return result
    }

    suspend fun createRecoveryBackup(
        context: Context,
        uri: Uri,
        options: BackupCreationOptions,
    ): Result<BackupManifest> {
        if (_restoreRecoveryState.value != RestoreRecoveryState.REQUIRES_ATTENTION) {
            return Result.failure(IllegalStateException("Аварийное сохранение доступно только при восстановлении, требующем внимания."))
        }
        val manager = backupRestoreManager
            ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return withContext(Dispatchers.IO) {
            runCatching {
                val output = context.contentResolver.openOutputStream(uri, "w")
                    ?: throw IllegalArgumentException("Не удалось открыть выбранный файл для сохранения копии.")
                output.use { manager.createEmergencyBackup(it, options = options).getOrThrow() }
            }
        }
    }

    internal suspend fun createRecoveryBackupDirect(
        outputStream: OutputStream,
        options: BackupCreationOptions = BackupCreationOptions(),
    ): Result<BackupManifest> {
        if (_restoreRecoveryState.value != RestoreRecoveryState.REQUIRES_ATTENTION) {
            return Result.failure(IllegalStateException("Аварийное сохранение доступно только при восстановлении, требующем внимания."))
        }
        val manager = backupRestoreManager
            ?: return Result.failure(IllegalStateException("Менеджер резервного копирования не инициализирован"))
        return manager.createEmergencyBackup(outputStream, options = options)
    }

    /**
     * Полный сброс из состояния незавершённого восстановления. Использует существующий
     * возобновляемый механизм полного удаления и сохраняет локальную защиту входа.
     */
    suspend fun deleteAllDataAfterRecovery(authorized: Boolean): Result<String> {
        if (!authorized) {
            return Result.failure(IllegalStateException("Для полного сброса требуется системное подтверждение личности."))
        }
        if (_restoreRecoveryState.value != RestoreRecoveryState.REQUIRES_ATTENTION) {
            return Result.failure(IllegalStateException("Полный сброс доступен только при незавершённом восстановлении, требующем внимания."))
        }
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            return Result.failure(IllegalStateException("Нельзя удалять данные во время активной или приостановленной тренировки."))
        }
        if (restoreRecoveryJob?.isActive == true) {
            return Result.failure(IllegalStateException("Дождитесь завершения текущей операции."))
        }
        val manager = dataManagementManager
            ?: return Result.failure(IllegalStateException("Хранилище данных ещё не готово."))
        _restoreRecoveryState.value = RestoreRecoveryState.IN_PROGRESS
        _restoreRecoveryMessage.value = "Полное удаление локальных данных…"
        val result = try {
            manager.deleteCategory(DataCategory.ALL_LOCAL_DATA)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        if (result.isSuccess) {
            pendingRestoreUri = null
            pendingInspectUri = null
            pendingInspectSizeBytes = 0L
            pendingRestorePassword?.fill('\u0000')
            pendingRestorePassword = null
            _pendingRestorePreview.value = null
            _pendingBackupPasswordRequest.value = false
            dismissBackupBanners()
            backupRestoreManager?.cleanupTemporaryFiles()
            _restoreRecoveryIssue.value = RestoreRecoveryIssue.NONE
            _restoreRecoveryState.value = RestoreRecoveryState.COMPLETED
            _restoreRecoveryMessage.value = null
            _dataOperationMessage.value = result.getOrThrow()
            _dataOperationError.value = null
            appendLog("DATA_DELETE", "Полный сброс после аварийного восстановления завершён")
            val repo = persistenceRepository
            val story = storyRepository
            if (repo != null && story != null) {
                runCatching { refreshStateAfterExternalDataChange(reseedPlans = true, clearLog = true) }
                if (!userDataInitialized) {
                    runCatching { loadInitialUserData(repo, story) }
                }
            }
        } else {
            val err = result.exceptionOrNull()
            _restoreRecoveryIssue.value = RestoreRecoveryIssue.FULL_DELETION
            _restoreRecoveryState.value = RestoreRecoveryState.REQUIRES_ATTENTION
            _restoreRecoveryMessage.value =
                "Полное удаление данных выполнено не полностью: ${err?.message ?: "неизвестный сбой"}. " +
                    "Признак незавершённой очистки сохранён; повторите удаление данных."
            appendLog("DATA_DELETE_ERROR", "Ошибка полного сброса после аварийного восстановления: ${err?.javaClass?.simpleName}")
            val repo = persistenceRepository
            val story = storyRepository
            if (repo != null && story != null) {
                runCatching { refreshStateAfterExternalDataChange(reseedPlans = false, clearLog = false) }
            }
        }
        return result
    }

    /** Проверка запуска восстановления в изолированном тесте без перезапуска процесса. */
    internal suspend fun runStartupRecoveryForTests(): Boolean {
        val ready = performStartupRecovery()
        if (ready && !userDataInitialized) {
            val repo = persistenceRepository
            val story = storyRepository
            if (repo != null && story != null) loadInitialUserData(repo, story)
        }
        return ready
    }

    // --- Управление личными данными (этап 4.3) ---

    fun deleteUserData(category: DataCategory, authorized: Boolean) {
        recoveryBlockedReason()?.let {
            _dataOperationError.value = it
            _dataOperationMessage.value = null
            return
        }
        if (!authorized) {
            _dataOperationError.value = "Для удаления данных требуется системное подтверждение личности."
            _dataOperationMessage.value = null
            return
        }
        if (_dataOperationInProgress.value || _backupOperationInProgress.value) {
            _dataOperationError.value = "Дождитесь завершения текущей операции."
            _dataOperationMessage.value = null
            return
        }
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            _dataOperationError.value = "Нельзя удалять данные во время активной или приостановленной тренировки. Завершите или остановите подход."
            _dataOperationMessage.value = null
            return
        }
        val manager = dataManagementManager ?: run {
            _dataOperationError.value = "Хранилище данных ещё не готово."
            return
        }
        _dataOperationInProgress.value = true
        _dataOperationError.value = null
        _dataOperationMessage.value = null
        coordinatorScope.launch {
            try {
                val result = manager.deleteCategory(category)
                result.fold(
                    onSuccess = { message ->
                        _dataOperationMessage.value = message
                        _dataOperationError.value = null
                        appendLog("DATA_DELETE", "Выполнено удаление категории данных: ${category.id}")
                        if (category == DataCategory.ALL_LOCAL_DATA) {
                            pendingRestoreUri = null
                            pendingInspectUri = null
                            pendingInspectSizeBytes = 0L
                            pendingRestorePassword?.fill('\u0000')
                            pendingRestorePassword = null
                            _pendingRestorePreview.value = null
                            _pendingBackupPasswordRequest.value = false
                            dismissBackupBanners()
                            backupRestoreManager?.cleanupTemporaryFiles()
                        }
                        refreshStateAfterExternalDataChange(
                            reseedPlans = category == DataCategory.ALL_LOCAL_DATA,
                            clearLog = category == DataCategory.ALL_LOCAL_DATA,
                        )
                    },
                    onFailure = { err ->
                        _dataOperationError.value = "Не удалось выполнить удаление: ${err.message ?: "неизвестный сбой"}."
                        _dataOperationMessage.value = null
                        appendLog("DATA_DELETE_ERROR", "Ошибка удаления данных (${category.id}): ${err.javaClass.simpleName}")
                        refreshStateAfterExternalDataChange(reseedPlans = category == DataCategory.ALL_LOCAL_DATA, clearLog = false)
                    }
                )
            } finally {
                _dataOperationInProgress.value = false
            }
        }
    }

    fun dismissDataOperationBanners() {
        _dataOperationMessage.value = null
        _dataOperationError.value = null
    }

    private suspend fun refreshStateAfterExternalDataChange(reseedPlans: Boolean, clearLog: Boolean) {
        try {
            val repo = persistenceRepository
            if (repo != null) {
                if (reseedPlans) repo.ensureBuiltinPlansSeeded()
                val isDemo = isCurrentModeDemo()
                _dailySlots.value = repo.getOrCreateDailySlots(activeDateKey(), activePlanId(), isDemo)
                _demoCompletionsCount.value = repo.countDemoCompletions()
                _realCompletionsCount.value = repo.countRealCompletions()
                _weeklyOverview.value = repo.loadWeeklyOverview(
                    todayDateStr = timeProvider.currentLocalDate(),
                    selectedDateStr = _weeklyOverview.value.selectedDate.ifEmpty { null },
                    manualFrozenDates = _settings.value.frozenDates,
                )
                _freeTemplates.value = repo.getAllFreeTemplates()
                _customPrograms.value = repo.getAllCustomPrograms()
            }
            storyRepository?.let { storyRepo ->
                _storyState.value = storyRepo.loadReaderState()
            }
            if (clearLog) {
                _eventLog.value = emptyList()
                _audioDiagnostics.value = emptyList()
            }
        } catch (e: Exception) {
            appendLog("DATA_REFRESH_ERROR", "Не удалось обновить состояние после операции: ${e.javaClass.simpleName}")
        } finally {
            _dataRevision.value = _dataRevision.value + 1
            refreshHardwareStatus()
        }
    }

    private var checkpointJob: Job? = null

    @Synchronized
    private fun persistCheckpointAsync(snapshot: PhaseEngineSnapshot, trigger: CheckpointTrigger) {
        if (isRecoveryBlocked()) return
        val repo = persistenceRepository ?: return
        if (trigger == CheckpointTrigger.COMPLETE) {
            _lastCompletedSlotDifficulty.value = null
        }
        val previous = checkpointJob
        checkpointJob = coordinatorScope.launch {
            previous?.join()
            try {
                if (trigger == CheckpointTrigger.COMPLETE) {
                    val prevStreak = _weeklyOverview.value.currentStreakDays
                    val inserted = try {
                        repo.completeRunAtomically(snapshot)
                    } catch (failure: android.database.sqlite.SQLiteException) {
                        appendLog("DB_RETRY", "Повтор сохранения результата: ${failure.javaClass.simpleName}")
                        delay(500L)
                        repo.completeRunAtomically(snapshot)
                    }
                    if (inserted) {
                        appendLog(
                            "DB_COMMIT",
                            "Атомарный зачёт подхода сохранён в Room: slotId=${snapshot.slotId}, дата=${snapshot.startDate}, isDemo=${snapshot.isDemo}"
                        )
                    } else {
                        appendLog(
                            "DB_DEDUP",
                            "Повторный зачёт слота ${snapshot.slotId} заблокирован уникальным ограничением Room"
                        )
                    }

                    // Если завершено одно из 3 дополнительных упражнений (101, 102, 103) —
                    // закрываем его до тех пор, пока не будут пройдены остальные два в тройке.
                    if (snapshot.protocol.id.startsWith("free_slot_")) {
                        val completedPresetId = snapshot.protocol.id.removePrefix("free_slot_").toIntOrNull()
                        if (completedPresetId != null && completedPresetId in 101..103) {
                            val currentCycle = _settings.value.completedExtraPresetIdsCycle
                            val updatedCycle = currentCycle + completedPresetId
                            val allThreeIds = setOf(101, 102, 103)
                            val nextCycle = if (updatedCycle.containsAll(allThreeIds)) {
                                appendLog("TRIAD_CYCLE", "Все 3 дополнительных упражнения пройдены — цикл разблокирован заново")
                                emptySet()
                            } else {
                                appendLog("TRIAD_CYCLE", "Упражнение #$completedPresetId закрыто до завершения остальных (${updatedCycle.size}/3)")
                                updatedCycle
                            }
                            updateSettings { it.copy(completedExtraPresetIdsCycle = nextCycle) }
                        }
                    }

                    val isDemo = isCurrentModeDemo()
                    val slots = repo.getOrCreateDailySlots(
                        localDate = activeDateKey(),
                        planId = activePlanId(),
                        isDemo = isDemo
                    )
                    _dailySlots.value = slots
                    _demoCompletionsCount.value = repo.countDemoCompletions()
                    _realCompletionsCount.value = repo.countRealCompletions()
                    val updatedOverview = repo.loadWeeklyOverview(
                        todayDateStr = timeProvider.currentLocalDate(),
                        selectedDateStr = _weeklyOverview.value.selectedDate.ifEmpty { null },
                        manualFrozenDates = _settings.value.frozenDates
                    )
                    _weeklyOverview.value = updatedOverview
                    recomputeMuscleBalanceStateSuspend()
                    if (inserted && updatedOverview.currentStreakDays > prevStreak) {
                        val unlockedNow = updatedOverview.milestones.firstOrNull {
                            it.targetDays == updatedOverview.currentStreakDays
                        }
                        if (unlockedNow != null) {
                            _celebratedMilestone.value = unlockedNow
                            audioVibrationEngine?.playSignal(
                                signal = SignalType.GROUP_COMPLETED,
                                settings = _settings.value,
                                isSamplePreview = true
                            )
                        }
                    }

                    synchronized(this@BenchSessionCoordinator) {
                        val current = phaseEngine.currentSnapshot()
                        if (current.runId == snapshot.runId && current.status == RunStatus.COMPLETED) {
                            updatePeriodTransitionForCompletedSlot(slots.firstOrNull { it.slot.id == snapshot.slotId }, slots)
                        }
                    }
                } else {
                    repo.saveRunCheckpoint(snapshot)
                }
                _databaseErrorMessage.value = null
            } catch (e: Exception) {
                val errMsg = "Ошибка записи контрольной точки (${trigger.name}): ${e.javaClass.simpleName}"
                _databaseErrorMessage.value = errMsg
                appendLog("DB_ERR", errMsg)
            }
        }
    }

    private fun updatePeriodTransitionForCompletedSlot(
        completedDailySlot: DailySlotWithCompletion?,
        slots: List<DailySlotWithCompletion>
    ) {
        if (completedDailySlot != null) {
            val periodGroup = PlanGroup.fromCode(completedDailySlot.slot.groupCode)
            val periodSlots = slots.filter { PlanGroup.fromCode(it.slot.groupCode) == periodGroup }
            val nextIncompleteInPeriod = periodSlots.firstOrNull { !it.isCompleted }
            if (nextIncompleteInPeriod != null) {
                val completedCount = periodSlots.count { it.isCompleted }
                if (isSeries(phaseEngine.currentSnapshot().runId) && _settings.value.autoAdvancePeriodWorkouts) {
                    startPeriodAutoAdvanceCountdown(
                        periodGroup = periodGroup,
                        nextSlot = nextIncompleteInPeriod,
                        completedInPeriod = completedCount,
                        totalInPeriod = periodSlots.size
                    )
                } else {
                    autoAdvanceJob?.cancel()
                    autoAdvanceJob = null
                    val totalDelaySec = _settings.value.autoAdvanceDelaySeconds.coerceIn(5, 30)
                    _periodAutoAdvanceState.value = PeriodAutoAdvanceState(
                        isActive = false,
                        periodGroup = periodGroup,
                        nextSlot = nextIncompleteInPeriod,
                        remainingSeconds = totalDelaySec,
                        totalSeconds = totalDelaySec,
                        completedInPeriod = completedCount,
                        totalInPeriod = periodSlots.size
                    )
                }
            } else {
                clearPeriodAutoAdvanceState()
            }
        } else {
            clearPeriodAutoAdvanceState()
        }
    }

    fun refreshHardwareStatus() {
        val engine = audioVibrationEngine ?: return
        _hardwareStatus.value = engine.inspectHardwareStatus(_settings.value)
    }

    fun clearAudioDiagnostics() {
        audioVibrationEngine?.clearAudioDiagnostics()
    }

    private fun normalizeUpdatedSettings(
        previous: BenchSignalSettings,
        raw: BenchSignalSettings
    ): BenchSignalSettings {
        val prep = listOf(3, 5, 10, 15).minByOrNull { kotlin.math.abs(it - raw.preparationDurationSeconds) } ?: 3
        var s = raw.copy(
            preparationDurationSeconds = prep,
            vibrationCustomPulses = raw.vibrationCustomPulses.coerceIn(1, 4),
            vibrationCustomPulseMs = raw.vibrationCustomPulseMs.coerceIn(40, 200),
            vibrationCustomGapMs = raw.vibrationCustomGapMs.coerceIn(40, 100),
            vibrationCustomAmplitudePercent = raw.vibrationCustomAmplitudePercent.coerceIn(1, 100)
        )
        // Совместимость со старыми вызовами updateSettings(copy(vibrationEnabled=...)).
        if (s.vibrationEnabled != previous.vibrationEnabled) {
            s = s.copy(
                vibrationContractionEnabled = s.vibrationEnabled,
                vibrationRelaxationEnabled = s.vibrationEnabled
            )
        }
        if (s.transitionVibrationEnabled != previous.transitionVibrationEnabled) {
            s = s.copy(
                vibrationPreparationEnabled = s.transitionVibrationEnabled,
                vibrationTransitionEnabled = s.transitionVibrationEnabled,
                vibrationCompletionEnabled = s.transitionVibrationEnabled
            )
        }
        return s
    }

    fun updateSettings(transform: (BenchSignalSettings) -> BenchSignalSettings) {
        if (isRecoveryBlocked()) return
        val previous = _settings.value
        val updated = normalizeUpdatedSettings(previous, transform(previous))
        if (previous.isRealProgramEnabled != updated.isRealProgramEnabled &&
            _engineSnapshot.value.isActiveOrPaused
        ) {
            appendLog("PLAN", "Переключение режима программы заблокировано на время активного подхода")
            return
        }

        _settings.value = updated
        phaseEngine.isMetronomeEnabled = updated.metronomeEnabled
        phaseEngine.preparationDurationMs = updated.preparationDurationSeconds * 1_000L
        refreshHardwareStatus()

        if (previous.soundPack != updated.soundPack || previous.metronomeTickStyle != updated.metronomeTickStyle) {
            val activeNote = if (_engineSnapshot.value.isActiveOrPaused) {
                " (применится со следующего запуска подхода)"
            } else {
                ""
            }
            appendLog(
                "SOUND_PACK",
                "Выбран набор «${updated.soundPack.titleRu}», метроном «${updated.metronomeTickStyle.titleRu}»$activeNote"
            )
        }

        if (previous.isRealProgramEnabled != updated.isRealProgramEnabled) {
            refreshDailySlotsAsync()
        }

        if (previous.autoAdvancePeriodWorkouts != updated.autoAdvancePeriodWorkouts) {
            if (!updated.autoAdvancePeriodWorkouts) {
                autoAdvanceJob?.cancel()
                autoAdvanceJob = null
                if (_periodAutoAdvanceState.value.isActive) {
                    _periodAutoAdvanceState.value = _periodAutoAdvanceState.value.copy(isActive = false)
                    appendLog("POCKET_AUTO", "Автопереход отключён — доступен ручной запуск следующего упражнения")
                }
            } else if (_engineSnapshot.value.status == RunStatus.COMPLETED && isSeries(_engineSnapshot.value.runId)) {
                val currentAuto = _periodAutoAdvanceState.value
                val nextSlot = currentAuto.nextSlot
                if (nextSlot != null && !nextSlot.isCompleted) {
                    startPeriodAutoAdvanceCountdown(
                        periodGroup = currentAuto.periodGroup,
                        nextSlot = nextSlot,
                        completedInPeriod = currentAuto.completedInPeriod,
                        totalInPeriod = currentAuto.totalInPeriod
                    )
                }
            }
        }

        val prefs = preferencesRepository
        if (prefs != null) {
            coordinatorScope.launch {
                try {
                    prefs.updateSettings(updated)
                } catch (e: Exception) {
                    appendLog("PREFS_ERR", "Не удалось сохранить настройки: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    fun stopSamplePreview() {
        audioVibrationEngine?.stopSamplePlayback()
    }

    private var vibrationPreviewJob: Job? = null

    fun playVibrationPreview(signal: SignalType = SignalType.CONTRACTION) {
        if (_engineSnapshot.value.isActiveOrPaused) return
        val settings = _settings.value
        val event = VibrationEvent.forSignal(signal) ?: return
        if (!settings.vibrationMasterEnabled || !settings.isVibrationEventEnabled(event)) {
            appendLog("VIBRATION_PREVIEW_SKIP", "Вибрация события «${event.titleRu}» выключена")
            return
        }
        stopVibrationPreview()
        audioVibrationEngine?.playVibrationPreview(signal, settings)
    }

    /** Проверка последовательности событий вибрации; максимум один проход без повторов. */
    fun playVibrationSequencePreview() {
        if (_engineSnapshot.value.isActiveOrPaused) return
        val settings = _settings.value
        if (!settings.vibrationMasterEnabled) return
        vibrationPreviewJob?.cancel()
        vibrationPreviewJob = coordinatorScope.launch {
            for (event in VibrationEvent.entries) {
                if (!settings.isVibrationEventEnabled(event)) continue
                if (_engineSnapshot.value.isActiveOrPaused) break
                audioVibrationEngine?.playVibrationPreview(event.signal, settings)
                delay(900L)
            }
        }
    }

    fun stopVibrationPreview() {
        vibrationPreviewJob?.cancel()
        vibrationPreviewJob = null
        audioVibrationEngine?.stopVibrationPreview()
    }

    fun playSampleSignal(signal: SignalType, packOverride: SoundPack? = null) {
        if (_engineSnapshot.value.isActiveOrPaused) {
            appendLog(
                "SAMPLE_SKIP",
                "Прослушивание образцов отключено на время активной тренировки, чтобы не мешать командам подхода"
            )
            return
        }
        val currentSettings = _settings.value
        if (!currentSettings.soundEnabled) {
            appendLog("SAMPLE_SKIP", "Звук тренировок выключен — образец не воспроизводится")
            return
        }
        val previewPack = packOverride ?: currentSettings.soundPack
        refreshHardwareStatus()
        appendLog(
            "SAMPLE",
            "Образец «${signal.labelRu}» (набор «${previewPack.titleRu}»)"
        )
        audioVibrationEngine?.playSignal(
            signal = signal,
            settings = currentSettings,
            packOverride = previewPack,
            isSamplePreview = true,
            soundAllowed = true,
            vibrationAllowed = false
        )
    }

    @Synchronized
    fun selectProtocol(protocol: DemoProtocolConfig) {
        val currentStatus = phaseEngine.currentSnapshot().status
        if (currentStatus == RunStatus.COMPLETED || currentStatus == RunStatus.STOPPED) {
            clearPeriodAutoAdvanceState()
            phaseEngine.resetToIdle()
        }
        if (phaseEngine.selectProtocolIfIdle(protocol)) {
            _engineSnapshot.value = phaseEngine.currentSnapshot()
        }
    }

    @Synchronized
    fun selectDailySlot(slotWithCompletion: DailySlotWithCompletion) {
        val repo = persistenceRepository ?: return
        val currentStatus = phaseEngine.currentSnapshot().status
        if (currentStatus == RunStatus.COMPLETED || currentStatus == RunStatus.STOPPED) {
            clearPeriodAutoAdvanceState()
            phaseEngine.resetToIdle()
        }
        val proto = repo.slotToProtocolConfig(slotWithCompletion.slot)
        if (phaseEngine.selectProtocolIfIdle(proto)) {
            _engineSnapshot.value = phaseEngine.currentSnapshot()
            appendLog("SLOT", "Выбран слот плана: ${slotWithCompletion.slot.titleRu}")
        }
    }

    fun updateMandatorySlotRepetitions(
        targetSlot: com.example.data.DailySlotEntity,
        newRepetitions: Int,
        scope: com.example.data.MandatoryRepetitionsSaveScope
    ) {
        updateMandatorySlotParameters(
            targetSlot = targetSlot,
            newContractionMs = targetSlot.contractionMs,
            newRelaxationMs = targetSlot.relaxationMs,
            newRepetitions = newRepetitions,
            newSetsCount = targetSlot.setsCount,
            newRestBetweenSetsMs = targetSlot.restBetweenSetsMs,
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
        if (isRecoveryBlocked()) return
        val repo = persistenceRepository ?: return
        val clampedContractionMs = newContractionMs.coerceIn(1_000L, 120_000L)
        val clampedRelaxationMs = newRelaxationMs.coerceIn(1_000L, 120_000L)
        val clampedReps = newRepetitions.coerceIn(1, 500)
        val clampedSets = newSetsCount.coerceIn(1, 20)
        val clampedRestBetweenSetsMs = newRestBetweenSetsMs.coerceIn(0L, 180_000L)

        // Синхронное оптимистичное обновление в памяти, чтобы мгновенный запуск из диалога использовал новые параметры
        val suffix = targetSlot.assignmentId.substringAfterLast('_')
        val isAllPeriods = scope == com.example.data.MandatoryRepetitionsSaveScope.TODAY_ALL_PERIODS ||
            scope == com.example.data.MandatoryRepetitionsSaveScope.PERMANENT_ALL_PERIODS
        fun matchesType(assignmentId: String, titleRu: String): Boolean {
            return if (suffix in listOf("fast", "slow", "endurance")) {
                assignmentId.endsWith("_$suffix")
            } else {
                assignmentId == targetSlot.assignmentId || titleRu == targetSlot.titleRu
            }
        }
        val optimisticSlots = _dailySlots.value.map { item ->
            val s = item.slot
            if (matchesType(s.assignmentId, s.titleRu) && (isAllPeriods || s.groupCode == targetSlot.groupCode)) {
                item.copy(
                    slot = s.copy(
                        contractionMs = clampedContractionMs,
                        relaxationMs = clampedRelaxationMs,
                        repetitions = clampedReps,
                        setsCount = clampedSets,
                        restBetweenSetsMs = clampedRestBetweenSetsMs
                    )
                )
            } else {
                item
            }
        }
        _dailySlots.value = optimisticSlots
        if (!phaseEngine.currentSnapshot().isActiveOrPaused) {
            val currentId = phaseEngine.currentSnapshot().protocol.id
            val updatedSlot = optimisticSlots.firstOrNull { it.slot.id == currentId }?.slot
                ?: optimisticSlots.firstOrNull { it.slot.id == targetSlot.id }?.slot
            if (updatedSlot != null) {
                val proto = repo.slotToProtocolConfig(updatedSlot)
                synchronized(this@BenchSessionCoordinator) {
                    if (phaseEngine.selectProtocolIfIdle(proto)) {
                        _engineSnapshot.value = phaseEngine.currentSnapshot()
                    }
                }
            }
        }

        coordinatorScope.launch {
            try {
                val isDemo = isCurrentModeDemo()
                val planId = activePlanId()
                repo.updateMandatorySlotParameters(
                    targetSlot = targetSlot,
                    newContractionMs = clampedContractionMs,
                    newRelaxationMs = clampedRelaxationMs,
                    newRepetitions = clampedReps,
                    newSetsCount = clampedSets,
                    newRestBetweenSetsMs = clampedRestBetweenSetsMs,
                    scope = scope,
                    planId = planId,
                    isDemo = isDemo
                )
                val slots = repo.getOrCreateDailySlots(
                    localDate = activeDateKey(),
                    planId = planId,
                    isDemo = isDemo
                )
                _dailySlots.value = slots
                if (!phaseEngine.currentSnapshot().isActiveOrPaused) {
                    val currentId = phaseEngine.currentSnapshot().protocol.id
                    val updatedSlot = slots.firstOrNull { it.slot.id == currentId }?.slot
                        ?: slots.firstOrNull { it.slot.id == targetSlot.id }?.slot
                    if (updatedSlot != null) {
                        val proto = repo.slotToProtocolConfig(updatedSlot)
                        synchronized(this@BenchSessionCoordinator) {
                            if (phaseEngine.selectProtocolIfIdle(proto)) {
                                _engineSnapshot.value = phaseEngine.currentSnapshot()
                            }
                        }
                    }
                }
                appendLog(
                    "SLOT_EDIT",
                    "Изменены параметры «${targetSlot.titleRu}»: $clampedSets подх. × $clampedReps повт. (${clampedContractionMs / 1000}с/${clampedRelaxationMs / 1000}с, ${scope.titleRu})"
                )
            } catch (e: Exception) {
                appendLog("SLOT_EDIT_ERR", "Не удалось сохранить параметры: ${e.javaClass.simpleName}")
            }
        }
    }

    @Synchronized
    fun startDemoSession(series: Boolean = false): Boolean {
        if (isRecoveryBlocked()) return false
        if (phaseEngine.currentSnapshot().isActiveOrPaused) return false
        val statusBeforeStart = phaseEngine.currentSnapshot().status
        val autoNextCandidate = _periodAutoAdvanceState.value.nextSlot
        clearPeriodAutoAdvanceState()
        if (statusBeforeStart == RunStatus.COMPLETED || statusBeforeStart == RunStatus.STOPPED) {
            phaseEngine.resetToIdle()
        }
        if (_isZeroSlotDemoMode.value && _dailySlots.value.isEmpty()) {
            appendLog("WARN", "Сегодня день без тренировок (0 подходов в плане). Запуск подхода не требуется.")
            return false
        }

        val currentProto = phaseEngine.currentSnapshot().protocol
        val exactSlot = _dailySlots.value.firstOrNull { it.slot.id == currentProto.id }
        val matchingSlot = if (exactSlot != null && !exactSlot.isCompleted) {
            exactSlot
        } else if (statusBeforeStart == RunStatus.COMPLETED && autoNextCandidate != null && !autoNextCandidate.isCompleted) {
            autoNextCandidate
        } else if (statusBeforeStart == RunStatus.COMPLETED && exactSlot != null && exactSlot.isCompleted) {
            val group = PlanGroup.fromCode(exactSlot.slot.groupCode)
            _dailySlots.value.firstOrNull { PlanGroup.fromCode(it.slot.groupCode) == group && !it.isCompleted }
                ?: _dailySlots.value.firstOrNull { !it.isCompleted }
                ?: exactSlot
        } else {
            exactSlot ?: _dailySlots.value.firstOrNull { !it.isCompleted }
        }

        if (matchingSlot != null && matchingSlot.isCompleted) {
            appendLog(
                "GUARD",
                "Слот «${matchingSlot.slot.titleRu}» уже выполнен сегодня. Повторный запуск заблокирован (ТЗ п. 5, 9)."
            )
            _engineSnapshot.value = phaseEngine.currentSnapshot()
            return false
        }

        if (matchingSlot != null && matchingSlot.slot.id != currentProto.id) {
            val repo = persistenceRepository
            if (repo != null) {
                phaseEngine.selectProtocolIfIdle(repo.slotToProtocolConfig(matchingSlot.slot))
            }
        }

        refreshHardwareStatus()
        val hw = _hardwareStatus.value
        if (_settings.value.soundEnabled && (!hw.isSilentOrVibrateRinger || hw.isHeadphonesConnected)) {
            audioVibrationEngine?.requestSessionAudioFocus(_settings.value.duckOtherApps)
        }

        val slotIdToUse = matchingSlot?.slot?.id ?: phaseEngine.currentSnapshot().protocol.id
        val isDemoSlot = matchingSlot?.slot?.isDemo ?: false
        // The checkpoint already persists the run ID. Legacy IDs restore as single workouts.
        val runId = (if (series) SERIES_PREFIX else "run_") + UUID.randomUUID()
        val startDate = timeProvider.currentLocalDate()
        val zoneId = timeProvider.currentZoneId()
        val currentSettings = _settings.value
        _lastCompletedSlotDifficulty.value = null

        val started = phaseEngine.start(
            runId = runId,
            slotId = slotIdToUse,
            startDate = startDate,
            zoneId = zoneId,
            isDemo = isDemoSlot,
            soundPackSnapshot = currentSettings.soundPack,
            metronomeStyleSnapshot = currentSettings.metronomeTickStyle
        )
        _engineSnapshot.value = phaseEngine.currentSnapshot()
        return started
    }

    // --- Продвинутый конструктор тренировок (управление и запуск) ---

    fun saveCustomProgram(program: com.example.domain.CustomWorkoutProgram) {
        if (isRecoveryBlocked()) return
        val repo = persistenceRepository ?: return
        coordinatorScope.launch {
            repo.saveCustomProgram(program)
            _customPrograms.value = repo.getAllCustomPrograms()
            recomputeMuscleBalanceStateSuspend()
            appendLog("PROGRAM", "Сохранена программа конструктора: «${program.title}» (${program.blocks.size} блоков)")
        }
    }

    fun deleteCustomProgram(id: String) {
        if (isRecoveryBlocked()) return
        val repo = persistenceRepository ?: return
        coordinatorScope.launch {
            repo.deleteCustomProgram(id)
            _customPrograms.value = repo.getAllCustomPrograms()
            recomputeMuscleBalanceStateSuspend()
            appendLog("PROGRAM", "Удалена программа конструктора (ID: $id)")
        }
    }

    fun duplicateCustomProgram(program: com.example.domain.CustomWorkoutProgram) {
        val copy = program.copy(
            id = UUID.randomUUID().toString(),
            title = "${program.title} (Копия)",
            createdAtEpochMs = timeProvider.currentWallTimeMs(),
            updatedAtEpochMs = timeProvider.currentWallTimeMs()
        )
        saveCustomProgram(copy)
    }

    fun reorderCustomPrograms(reordered: List<com.example.domain.CustomWorkoutProgram>) {
        if (isRecoveryBlocked()) return
        val repo = persistenceRepository ?: return
        coordinatorScope.launch {
            reordered.forEachIndexed { index, prog ->
                repo.saveCustomProgram(prog, sortOrder = index)
            }
            _customPrograms.value = reordered
            appendLog("PROGRAM", "Обновлён порядок программ конструктора")
        }
    }

    @Synchronized
    fun startCustomProgramSession(program: com.example.domain.CustomWorkoutProgram): Boolean {
        if (isRecoveryBlocked()) return false
        clearPeriodAutoAdvanceState()
        val currentStatus = phaseEngine.currentSnapshot().status
        if (currentStatus == RunStatus.COMPLETED || currentStatus == RunStatus.STOPPED) {
            phaseEngine.resetToIdle()
        }
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            appendLog(
                "GUARD",
                "Нельзя запустить программу: уже активна другая попытка (${phaseEngine.currentSnapshot().status})"
            )
            return false
        }
        if (program.blocks.isEmpty()) {
            appendLog("GUARD", "Нельзя запустить пустую программу: добавьте хотя бы один блок")
            return false
        }

        refreshHardwareStatus()
        val hw = _hardwareStatus.value
        if (_settings.value.soundEnabled && (!hw.isSilentOrVibrateRinger || hw.isHeadphonesConnected)) {
            audioVibrationEngine?.requestSessionAudioFocus(_settings.value.duckOtherApps)
        }

        val runId = "prog_run_${UUID.randomUUID()}"
        val startDate = timeProvider.currentLocalDate()
        val zoneId = timeProvider.currentZoneId()
        val currentSettings = _settings.value
        val isDemoRun = false
        _lastCompletedSlotDifficulty.value = null

        val started = phaseEngine.startCustomProgram(
            program = program,
            runId = runId,
            startDate = startDate,
            zoneId = zoneId,
            soundPackSnapshot = currentSettings.soundPack,
            metronomeStyleSnapshot = currentSettings.metronomeTickStyle,
            isDemo = isDemoRun
        )
        _engineSnapshot.value = phaseEngine.currentSnapshot()
        if (started) {
            appendLog(
                "PROGRAM_START",
                "Запущена программа конструктора «${program.title}» (${program.blocks.size} блоков, ${program.formattedTotalDuration()})"
            )
        }
        return started
    }

    fun saveFreeTemplate(template: FreeIntervalTemplateEntity) {
        if (isRecoveryBlocked()) return
        val repo = persistenceRepository ?: return
        coordinatorScope.launch {
            repo.saveFreeTemplate(template)
            _freeTemplates.value = repo.getAllFreeTemplates()
            recomputeMuscleBalanceStateSuspend()
            appendLog(
                "TEMPLATE",
                "Сохранён шаблон «${template.name}» (слот ${template.slotIndex}: ${template.targetDurationMinutes}м ${template.targetDurationSeconds}с, удержание ${template.contractionSec}с, расслабление ${template.relaxationSec}с)"
            )
        }
    }

    @Synchronized
    fun startFreeSession(
        template: FreeIntervalTemplateEntity,
        setsCountOverride: Int? = null,
        restBetweenSetsMsOverride: Long? = null
    ): Boolean {
        if (isRecoveryBlocked()) return false
        clearPeriodAutoAdvanceState()
        val currentStatus = phaseEngine.currentSnapshot().status
        if (currentStatus == RunStatus.COMPLETED || currentStatus == RunStatus.STOPPED) {
            phaseEngine.resetToIdle()
        }
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            appendLog(
                "GUARD",
                "Нельзя запустить свободный подход: уже активна или приостановлена другая попытка (${phaseEngine.currentSnapshot().status})"
            )
            return false
        }
        if (!template.isValid) {
            appendLog("GUARD", "Попытка запуска незаполненного или некорректного шаблона «${template.name}» заблокирована")
            return false
        }
        if (template.slotIndex in 101..103 && template.slotIndex in _settings.value.completedExtraPresetIdsCycle) {
            appendLog(
                "GUARD",
                "Упражнение «${template.name}» уже пройдено и закрыто до завершения остальных двух упражнений цикла"
            )
            return false
        }

        refreshHardwareStatus()
        val hw = _hardwareStatus.value
        if (_settings.value.soundEnabled && (!hw.isSilentOrVibrateRinger || hw.isHeadphonesConnected)) {
            audioVibrationEngine?.requestSessionAudioFocus(_settings.value.duckOtherApps)
        }

        val savedExtraConfig = if (template.slotIndex in 101..103) {
            _settings.value.customExtraPresetConfigs[template.slotIndex]
        } else null
        val effectiveSets = (setsCountOverride ?: savedExtraConfig?.setsCount ?: 1).coerceIn(1, 20)
        val effectiveRestBetweenSetsMs = (
            restBetweenSetsMsOverride ?: ((savedExtraConfig?.restBetweenSetsSec ?: 15) * 1000L)
        ).coerceIn(0L, 180_000L)

        val proto = DemoProtocolConfig(
            id = "free_slot_${template.slotIndex}",
            titleRu = "Мои интервалы · ${template.name}",
            contractionMs = template.contractionSec * 1000L,
            relaxationMs = template.relaxationSec * 1000L,
            repetitions = template.calculatedCycles,
            isLastInGroup = true,
            group = PlanGroup.MORNING,
            setsCount = effectiveSets,
            restBetweenSetsMs = effectiveRestBetweenSetsMs
        )

        val runId = "free_run_${UUID.randomUUID()}"
        val slotId = "free_${template.slotIndex}_${UUID.randomUUID()}"
        val startDate = timeProvider.currentLocalDate()
        val zoneId = timeProvider.currentZoneId()
        val currentSettings = _settings.value
        val isDemoRun = false
        _lastCompletedSlotDifficulty.value = null

        val started = phaseEngine.start(
            protocol = proto,
            runId = runId,
            slotId = slotId,
            startDate = startDate,
            zoneId = zoneId,
            isDemo = isDemoRun,
            isFreeMode = true,
            soundPackSnapshot = currentSettings.soundPack,
            metronomeStyleSnapshot = currentSettings.metronomeTickStyle
        )
        _engineSnapshot.value = phaseEngine.currentSnapshot()
        if (started) {
            appendLog(
                "FREE_START",
                "Запущен свободный подход «${template.name}» (${proto.setsCount} подх. × ${proto.repetitions} циклов по ${template.contractionSec}с/${template.relaxationSec}с, demo=$isDemoRun)"
            )
        }
        return started
    }

    /**
     * Экстренный 60-секундный микро-протокол «⚡ Блиц-спасение серии (60 сек)»:
     * 30 быстрых циклов по 1 с сжатия / 1 с отдыха (ровно 60 секунд).
     * Записывается как реальная завершённая тренировка за сегодня и мгновенно зажигает звено серии.
     */
    @Synchronized
    fun startStreakRescueBlitzSession(): Boolean {
        if (isRecoveryBlocked()) return false
        clearPeriodAutoAdvanceState()
        val currentStatus = phaseEngine.currentSnapshot().status
        if (currentStatus == RunStatus.COMPLETED || currentStatus == RunStatus.STOPPED) {
            phaseEngine.resetToIdle()
        }
        if (phaseEngine.currentSnapshot().isActiveOrPaused) {
            appendLog(
                "GUARD",
                "Нельзя запустить блиц-спасение серии: уже активна другая попытка (${phaseEngine.currentSnapshot().status})"
            )
            return false
        }

        refreshHardwareStatus()
        val hw = _hardwareStatus.value
        if (_settings.value.soundEnabled && (!hw.isSilentOrVibrateRinger || hw.isHeadphonesConnected)) {
            audioVibrationEngine?.requestSessionAudioFocus(_settings.value.duckOtherApps)
        }

        val proto = DemoProtocolConfig(
            id = "streak_rescue_blitz_60s",
            titleRu = "⚡ Блиц-спасение серии (60 сек)",
            contractionMs = 1_000L,
            relaxationMs = 1_000L,
            repetitions = 30,
            isLastInGroup = true,
            group = PlanGroup.EVENING
        )

        val runId = "blitz_run_${UUID.randomUUID()}"
        val slotId = "blitz_60s_${UUID.randomUUID()}"
        val startDate = timeProvider.currentLocalDate()
        val zoneId = timeProvider.currentZoneId()
        val currentSettings = _settings.value
        _lastCompletedSlotDifficulty.value = null

        val started = phaseEngine.start(
            protocol = proto,
            runId = runId,
            slotId = slotId,
            startDate = startDate,
            zoneId = zoneId,
            isDemo = false,
            isFreeMode = true,
            soundPackSnapshot = currentSettings.soundPack,
            metronomeStyleSnapshot = currentSettings.metronomeTickStyle
        )
        _engineSnapshot.value = phaseEngine.currentSnapshot()
        if (started) {
            appendLog(
                "BLITZ_START",
                "Запущен 60-секундный протокол «Блиц-спасение серии» (30 циклов по 1с/1с)"
            )
        }
        return started
    }

    fun triggerMilestoneSalute(milestone: com.example.data.StreakMilestoneInfo) {
        _celebratedMilestone.value = milestone
        if (!_engineSnapshot.value.isRunningOrPreparing) {
            refreshHardwareStatus()
            audioVibrationEngine?.playSignal(
                signal = SignalType.GROUP_COMPLETED,
                settings = _settings.value,
                isSamplePreview = true
            )
        }
        appendLog(
            "MILESTONE_SALUTE",
            "Салют жетона рубежа: ${milestone.badgeEmoji} «${milestone.titleRu}» (${milestone.targetDays} дн.)"
        )
    }

    fun dismissMilestoneSalute() {
        _celebratedMilestone.value = null
    }

    @Synchronized
    fun onServiceTick(): PhaseEngineSnapshot {
        val snap = phaseEngine.tick()
        _engineSnapshot.value = snap
        return snap
    }

    /** Проверяет, что команда из уведомления относится к текущей попытке, а не к прошлой сессии. */
    fun isCurrentRunId(runId: String): Boolean =
        phaseEngine.currentSnapshot().runId == runId

    @Synchronized
    fun pauseSession(reason: String = "Пауза нажата вручную", runId: String? = null): PhaseEngineSnapshot {
        if (runId != null && !isCurrentRunId(runId)) return phaseEngine.currentSnapshot()
        val snap = phaseEngine.pause(reason)
        _engineSnapshot.value = snap
        audioVibrationEngine?.abandonSessionAudioFocus()
        return snap
    }

    @Synchronized
    fun onExternalInterruption(reason: String): PhaseEngineSnapshot {
        val snap = phaseEngine.interrupt(reason)
        _engineSnapshot.value = snap
        audioVibrationEngine?.abandonSessionAudioFocus()
        return snap
    }

    @Synchronized
    fun resumeSession(runId: String? = null): Boolean {
        if (runId != null && !isCurrentRunId(runId)) return false
        refreshHardwareStatus()
        val hw = _hardwareStatus.value
        if (_settings.value.soundEnabled && (!hw.isSilentOrVibrateRinger || hw.isHeadphonesConnected)) {
            audioVibrationEngine?.requestSessionAudioFocus(_settings.value.duckOtherApps)
        }
        val resumed = phaseEngine.resume()
        _engineSnapshot.value = phaseEngine.currentSnapshot()
        return resumed
    }

    /**
     * Запрос остановки: переводит активную/подготовительную тренировку на паузу и показывает
     * подтверждение «Завершить без зачёта?». Обычный выход из приложения тоже проходит через него.
     */
    @Synchronized
    fun requestStopWithConfirmation(runId: String? = null): PhaseEngineSnapshot {
        if (runId != null && !isCurrentRunId(runId)) return phaseEngine.currentSnapshot()
        val snap = phaseEngine.requestStop()
        _engineSnapshot.value = snap
        audioVibrationEngine?.abandonSessionAudioFocus()
        return snap
    }

    @Synchronized
    fun cancelStopConfirmation(runId: String? = null): PhaseEngineSnapshot {
        if (runId != null && !isCurrentRunId(runId)) return phaseEngine.currentSnapshot()
        val snap = phaseEngine.cancelStopDialog()
        _engineSnapshot.value = snap
        return snap
    }

    @Synchronized
    fun confirmStopWithoutCredit(runId: String? = null): PhaseEngineSnapshot {
        if (runId != null && !isCurrentRunId(runId)) return phaseEngine.currentSnapshot()
        val snap = phaseEngine.confirmStop()
        _engineSnapshot.value = snap
        if (snap.status == RunStatus.STOPPED) audioVibrationEngine?.abandonSessionAudioFocus()
        return snap
    }

    @Synchronized
    fun completeSessionEarly(): PhaseEngineSnapshot {
        val snap = phaseEngine.completeEarly()
        _engineSnapshot.value = snap
        if (snap.status == RunStatus.COMPLETED) {
            audioVibrationEngine?.abandonSessionAudioFocus()
        }
        return snap
    }

    @Synchronized
    fun resetToIdle(): PhaseEngineSnapshot {
        val nextCandidate = _periodAutoAdvanceState.value.nextSlot
        clearPeriodAutoAdvanceState()
        var snap = phaseEngine.resetToIdle()
        val repo = persistenceRepository
        if (repo != null) {
            val currentSlot = _dailySlots.value.firstOrNull { it.slot.id == snap.protocol.id }
            if (currentSlot != null && currentSlot.isCompleted) {
                val group = PlanGroup.fromCode(currentSlot.slot.groupCode)
                val nextIncomplete = (nextCandidate?.takeIf { !it.isCompleted })
                    ?: _dailySlots.value.firstOrNull {
                        PlanGroup.fromCode(it.slot.groupCode) == group && !it.isCompleted
                    }
                    ?: _dailySlots.value.firstOrNull { !it.isCompleted }
                if (nextIncomplete != null) {
                    val nextProto = repo.slotToProtocolConfig(nextIncomplete.slot)
                    if (phaseEngine.selectProtocolIfIdle(nextProto)) {
                        snap = phaseEngine.currentSnapshot()
                    }
                }
            }
        }
        _engineSnapshot.value = snap
        audioVibrationEngine?.abandonSessionAudioFocus()
        return snap
    }

    private fun startPeriodAutoAdvanceCountdown(
        periodGroup: PlanGroup,
        nextSlot: DailySlotWithCompletion,
        completedInPeriod: Int,
        totalInPeriod: Int
    ) {
        autoAdvanceJob?.cancel()
        val totalDelaySec = _settings.value.autoAdvanceDelaySeconds.coerceIn(5, 30)
        _periodAutoAdvanceState.value = PeriodAutoAdvanceState(
            isActive = true,
            periodGroup = periodGroup,
            nextSlot = nextSlot,
            remainingSeconds = totalDelaySec,
            totalSeconds = totalDelaySec,
            completedInPeriod = completedInPeriod,
            totalInPeriod = totalInPeriod
        )
        appendLog(
            "POCKET_AUTO",
            "Автопереход к «${nextSlot.slot.titleRu}» (${periodGroup.titleRu}) через $totalDelaySec с"
        )

        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (isRobolectric) {
            return
        }

        autoAdvanceJob = coordinatorScope.launch {
            var rem = totalDelaySec
            while (rem > 0) {
                delay(1_000L)
                if (!_periodAutoAdvanceState.value.isActive) return@launch
                if (_engineSnapshot.value.isActiveOrPaused) {
                    clearPeriodAutoAdvanceState()
                    return@launch
                }
                rem -= 1
                _periodAutoAdvanceState.value = _periodAutoAdvanceState.value.copy(
                    remainingSeconds = rem
                )
                if (rem in 1..3) {
                    val settings = _settings.value
                    val soundAllowed = settings.soundPreparationEnabled
                    val vibrationAllowed = settings.vibrationMasterEnabled && settings.vibrationPreparationEnabled
                    if (soundAllowed || vibrationAllowed) {
                        audioVibrationEngine?.playSignal(
                            signal = SignalType.PREP_TICK,
                            settings = settings,
                            isSamplePreview = false,
                            soundAllowed = soundAllowed,
                            vibrationAllowed = vibrationAllowed
                        )
                    }
                }
            }
            if (_periodAutoAdvanceState.value.isActive) {
                triggerPeriodAutoAdvanceNow(automatic = true)
            }
        }
    }

    @Synchronized
    fun cancelPeriodAutoAdvance() {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = null
        val current = _periodAutoAdvanceState.value
        if (current.isActive) {
            _periodAutoAdvanceState.value = current.copy(isActive = false)
            appendLog("POCKET_AUTO", "Автопереход к следующему упражнению периода отменён")
        }
    }

    private fun clearPeriodAutoAdvanceState() {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = null
        if (_periodAutoAdvanceState.value.isActive || _periodAutoAdvanceState.value.nextSlot != null) {
            _periodAutoAdvanceState.value = PeriodAutoAdvanceState(isActive = false)
        }
    }

    @Synchronized
    fun triggerPeriodAutoAdvanceNow(automatic: Boolean = false): Boolean {
        if (automatic && !_periodAutoAdvanceState.value.isActive) return false
        val currentAuto = _periodAutoAdvanceState.value
        val previous = phaseEngine.currentSnapshot()
        if (previous.status != RunStatus.COMPLETED) return false
        val targetSlot = _dailySlots.value.firstOrNull {
            it.slot.id == currentAuto.nextSlot?.slot?.id && !it.isCompleted
        } ?: return false
        clearPeriodAutoAdvanceState()
        if (phaseEngine.currentSnapshot().status == RunStatus.COMPLETED ||
            phaseEngine.currentSnapshot().status == RunStatus.STOPPED
        ) {
            phaseEngine.resetToIdle()
            _engineSnapshot.value = phaseEngine.currentSnapshot()
        }
        selectDailySlot(targetSlot)
        val started = startDemoSession(series = isSeries(previous.runId))
        if (started) {
            appendLog(
                "POCKET_AUTO",
                "Запущено следующее упражнение периода: «${targetSlot.slot.titleRu}»"
            )
            appContext?.let { ctx ->
                try {
                    BenchTimerService.sendCommand(ctx, BenchTimerService.ACTION_START_FREE)
                } catch (_: Exception) {
                }
            }
        }
        return started
    }

    fun setWakeLockHeld(held: Boolean) {
        if (_isWakeLockHeld.value != held) {
            _isWakeLockHeld.value = held
            appendLog(
                "WAKELOCK",
                if (held) "PARTIAL_WAKE_LOCK захвачен на время активных фаз" else "PARTIAL_WAKE_LOCK освобождён"
            )
        }
    }

    fun setServiceForeground(active: Boolean) {
        if (_isServiceForeground.value != active) {
            _isServiceForeground.value = active
            appendLog(
                "FGS",
                if (active) "Foreground Service (specialUse) активен" else "Foreground Service остановлен"
            )
        }
    }

    fun appendLog(category: String, message: String) {
        val entry = BenchEventLogEntry(
            id = logIdCounter.getAndIncrement(),
            elapsedMs = SystemClock.elapsedRealtime(),
            category = category,
            message = message
        )
        val current = _eventLog.value
        _eventLog.value = (listOf(entry) + current).take(80)
    }

    fun clearLog() {
        _eventLog.value = emptyList()
        appendLog("LOG", "Журнал событий очищен пользователем")
    }

    // --- Управление «100 Плитками Внутренней Опоры» (Психология) ---

    fun unlockNextPsychologyTileNow() {
        val today = timeProvider.currentLocalDate()
        updateSettings { current ->
            val nextCount = (current.unlockedPsychologyTilesCount + 1).coerceIn(1, 100)
            current.copy(
                unlockedPsychologyTilesCount = nextCount,
                lastPsychologyUnlockDate = today
            )
        }
        appendLog("PSYCH_TILE", "Открыта следующая плитка психологии (#${_settings.value.unlockedPsychologyTilesCount})")
    }

    fun pinPsychologyTile(tileNumber: Int) {
        updateSettings { current ->
            current.copy(pinnedPsychologyTileNumber = tileNumber.coerceIn(1, 100))
        }
        appendLog("PSYCH_PIN", "Закреплена на Главной плитка психологии #$tileNumber")
    }

    fun toggleFavoritePsychologyTile(tileNumber: Int) {
        updateSettings { current ->
            val updatedFavs = if (current.favoritePsychologyTiles.contains(tileNumber)) {
                current.favoritePsychologyTiles - tileNumber
            } else {
                current.favoritePsychologyTiles + tileNumber
            }
            current.copy(favoritePsychologyTiles = updatedFavs)
        }
    }

    fun markPsychologyTileRead(tileNumber: Int) {
        updateSettings { current ->
            if (current.readPsychologyTiles.contains(tileNumber)) {
                current
            } else {
                current.copy(readPsychologyTiles = current.readPsychologyTiles + tileNumber)
            }
        }
    }
}
