package com.velaris.wear

import com.example.domain.CheckpointTrigger
import com.example.domain.DemoProtocolConfig
import com.example.domain.MonotonicClock
import com.example.domain.PhaseEngine
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.SoundPack
import com.example.domain.MetronomeTickStyle
import com.example.domain.PhaseType
import com.example.domain.RunStatus
import com.example.domain.SignalType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

internal val watchPrograms = listOf(
    DemoProtocolConfig("fast", "Быстрые сокращения", 1_000, 1_000, 100),
    DemoProtocolConfig("sustained", "Длительные удержания", 25_000, 10_000, 10),
    DemoProtocolConfig("long", "Длинные удержания", 45_000, 15_000, 10)
)

internal data class CompletedWorkout(
    val id: String,
    val completedAtMs: Long,
    val title: String,
    val durationMs: Long
)

internal data class WorkoutScreenState(
    val status: RunStatus = RunStatus.IDLE,
    val phase: PhaseType = PhaseType.CONTRACTION,
    val seconds: Long = 0,
    val cycle: Int = 0,
    val cycles: Int = 0,
    val confirmingStop: Boolean = false,
    val historyError: Boolean = false,
    val saving: Boolean = false,
    val phaseDurationMs: Long = 0,
    val phaseRemainingMs: Long = 0,
    val snapshotTimeMs: Long = 0,
    val remainingSeconds: Long = 0
)

// All calls come from the main thread. The activity and service share one session per process.
internal class WorkoutSession(
    clock: MonotonicClock,
    private val wallTimeMs: () -> Long,
    private val save: (CompletedWorkout) -> Boolean,
    private val cue: (WorkoutCue) -> Unit,
    private val cancelCue: () -> Unit,
    private val metronomeTick: () -> Unit = {},
    private val metronomeEnabled: () -> Boolean = { false },
    private val tactileRhythm: (WorkoutCue) -> Unit = {},
    private val checkpoint: (PhaseEngineSnapshot) -> Unit = {},
    private val discard: (String) -> Unit = {},
    private val saveAsync: ((() -> Boolean, (Boolean) -> Unit) -> Unit)? = null
) {
    private val mutableState = MutableStateFlow(WorkoutScreenState())
    val state = mutableState.asStateFlow()
    var onStateChanged: (() -> Unit)? = null
    private var historyError = false
    private var saving = false
    private var unsaved: CompletedWorkout? = null

    private val engine = PhaseEngine(
        clock = clock,
        schedulerDelayThresholdMs = Long.MAX_VALUE,
        maxPhaseLatenessMs = 300,
        resumeWithPreparation = false,
        onSignal = { signal, _, _ ->
            when (signal) {
                SignalType.CONTRACTION -> cue(WorkoutCue.CONTRACTION)
                SignalType.RELAXATION -> cue(WorkoutCue.RELAXATION)
                SignalType.METRONOME_TICK -> metronomeTick()
                SignalType.PAUSED -> cancelCue()
                else -> Unit
            }
        },
        onCheckpoint = { snapshot, trigger ->
            if (trigger == CheckpointTrigger.COMPLETE) {
                persist(CompletedWorkout(
                    id = checkNotNull(snapshot.runId),
                    completedAtMs = wallTimeMs(),
                    title = snapshot.protocol.titleRu,
                    durationMs = snapshot.totalActiveDurationMs
                ))
            } else if (trigger == CheckpointTrigger.STOP) {
                discard(requireNotNull(snapshot.runId))
            } else {
                checkpoint(snapshot)
            }
        }
    )

    private fun persist(workout: CompletedWorkout) {
        if (saveAsync == null) {
            historyError = !save(workout)
            return
        }
        saving = true
        historyError = false
        unsaved = workout
        saveAsync.invoke({ save(workout) }) { success ->
            saving = false
            historyError = !success
            if (success) unsaved = null
            publish(playTerminalCue = false)
        }
    }

    fun retrySave() {
        if (saving) return
        unsaved?.let { persist(it) }
        publish(playTerminalCue = false)
    }

    fun restore(saved: WatchCheckpoint) {
        if (state.value.status != RunStatus.IDLE) return
        engine.restoreInterruptedFromCheckpoint(
            saved.id, saved.program.id, "", "UTC", saved.program,
            SoundPack.SOFT, MetronomeTickStyle.SOFT, saved.elapsed,
            saved.repetition, saved.phase, saved.remaining, "Прервано системой"
        )
        publish(playTerminalCue = false)
    }

    fun continueInterrupted() {
        if (state.value.status != RunStatus.INTERRUPTED) return
        engine.isMetronomeEnabled = metronomeEnabled()
        engine.resume()
        publish()
    }

    fun start(program: DemoProtocolConfig): Boolean {
        if (saving || unsaved != null) return false
        engine.isMetronomeEnabled = metronomeEnabled()
        if (!engine.start(program, runId = UUID.randomUUID().toString())) return false
        historyError = false
        publish()
        return true
    }

    fun tick() {
        engine.isMetronomeEnabled = metronomeEnabled()
        val before = engine.currentSnapshot()
        val after = engine.tick()
        if (before.status == RunStatus.RUNNING && after.status == RunStatus.RUNNING &&
            before.currentPhase == after.currentPhase && before.currentRepetition == after.currentRepetition
        ) {
            val beforeMs = before.phaseDurationMs - before.phaseRemainingMs
            val afterMs = after.phaseDurationMs - after.phaseRemainingMs
            if (afterMs / 5_000 > beforeMs / 5_000 && afterMs % 5_000 <= 300) {
                tactileRhythm(
                    if (after.currentPhase == PhaseType.CONTRACTION) WorkoutCue.CONTRACTION_RHYTHM
                    else WorkoutCue.RELAXATION_RHYTHM
                )
            }
        }
        publish()
    }

    fun pause() {
        engine.tick()
        engine.pause()
        publish()
    }

    fun resume() {
        val snapshot = engine.currentSnapshot()
        if (snapshot.status == RunStatus.PAUSED && !snapshot.isStopDialogVisible) {
            engine.resume()
            publish()
        }
    }

    fun requestStop() {
        engine.tick()
        engine.requestStop()
        publish()
    }

    fun cancelStop() {
        engine.cancelStopDialog()
        publish()
    }

    fun confirmStop() {
        engine.confirmStop()
        publish()
    }

    fun serviceEnded() {
        engine.interrupt("Фоновый сервис остановлен системой", includePaused = true)
        publish(playTerminalCue = false)
    }

    fun dismissResult() {
        if (saving) return
        if (state.value.status == RunStatus.INTERRUPTED || unsaved != null) {
            discard(requireNotNull(engine.currentSnapshot().runId))
            unsaved = null
        }
        when (engine.currentSnapshot().status) {
            RunStatus.COMPLETED, RunStatus.STOPPED, RunStatus.INTERRUPTED -> {
                engine.resetToIdle()
                publish()
            }
            else -> Unit
        }
    }

    fun delayToNextUpdate(nowMs: Long): Long {
        val snapshot = engine.currentSnapshot()
        val remaining = if (snapshot.status == RunStatus.PREPARING) {
            snapshot.prepRemainingMs
        } else {
            snapshot.phaseRemainingMs
        }
        val untilDisplayChanges = (remaining - 1).coerceAtLeast(0) % 1_000 + 1
        return (snapshot.snapshotElapsedRealtimeMs + untilDisplayChanges - nowMs).coerceAtLeast(0)
    }

    private fun publish(playTerminalCue: Boolean = true) {
        val snapshot = engine.currentSnapshot()
        val remaining = if (snapshot.prepRemainingMs > 0) {
            snapshot.prepRemainingMs
        } else {
            snapshot.phaseRemainingMs
        }
        val previousStatus = mutableState.value.status
        if (playTerminalCue && snapshot.status != previousStatus) {
            when (snapshot.status) {
                RunStatus.COMPLETED -> cue(WorkoutCue.COMPLETED)
                RunStatus.INTERRUPTED -> cue(WorkoutCue.INTERRUPTED)
                else -> Unit
            }
        }
        mutableState.value = WorkoutScreenState(
            status = snapshot.status,
            phase = snapshot.currentPhase,
            seconds = (remaining + 999) / 1_000,
            cycle = snapshot.currentRepetition,
            cycles = snapshot.totalRepetitions,
            confirmingStop = snapshot.isStopDialogVisible,
            historyError = historyError,
            saving = saving,
            phaseDurationMs = snapshot.phaseDurationMs,
            phaseRemainingMs = remaining,
            snapshotTimeMs = snapshot.snapshotElapsedRealtimeMs,
            remainingSeconds = (snapshot.remainingActiveMs + 999) / 1_000
        )
        onStateChanged?.invoke()
    }
}
