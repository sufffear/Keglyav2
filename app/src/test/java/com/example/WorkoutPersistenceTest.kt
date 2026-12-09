package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class WorkoutPersistenceTest {
    private lateinit var db: VelarisDatabase
    private lateinit var repo: WorkoutPersistenceRepository
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), VelarisDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = WorkoutPersistenceRepository(db.velarisDao(), SystemTimeProvider())
    }
    @After fun close() { db.close() }
    private fun snapshot() = PhaseEngineSnapshot(runId = "run", slotId = "slot", startDate = "2026-11-07",
        status = RunStatus.RUNNING, confirmedActiveMs = 1000, isDemo = false)

    @Test fun extraWorkoutsAwardHalfEnergyAndDemoAwardsNone() = runBlocking {
        val main = snapshot().copy(status = RunStatus.COMPLETED)
        repo.completeRunAtomically(main)
        assertEquals(10, db.velarisDao().observeWorkoutEnergy().first())
        val extra = main.copy(runId = "extra", slotId = "extra", isFreeMode = true)
        repo.completeRunAtomically(extra)
        repo.completeRunAtomically(extra)
        assertEquals(15, db.velarisDao().observeWorkoutEnergy().first())
        repo.completeRunAtomically(main.copy(runId = "demo", slotId = "demo", isDemo = true))
        assertEquals(15, db.velarisDao().observeWorkoutEnergy().first())
    }
    @Test fun extraPresetsMatchAgreedIntervals() {
        assertEquals(listOf(90, 20, 10), ExtraWorkoutPresets.all.map { it.calculatedCycles })
        assertEquals(listOf(180, 300, 350), ExtraWorkoutPresets.all.map { it.actualDurationSec })
        assertTrue(ExtraWorkoutPresets.all.all { it.isValid })
    }

    @Test fun lateCheckpointCannotUndoCompletionOrDuplicateReward() = runBlocking {
        val running = snapshot()
        repo.saveRunCheckpoint(running)
        val done = running.copy(status = RunStatus.COMPLETED, confirmedActiveMs = 12345, phaseRemainingMs = 0)
        assertTrue(repo.completeRunAtomically(done))
        repo.saveRunCheckpoint(running)
        assertFalse(repo.completeRunAtomically(done))
        assertEquals(RunStatus.COMPLETED.name, db.velarisDao().getRunById("run")!!.status)
        assertEquals(12345L, db.velarisDao().getRunById("run")!!.confirmedActiveMs)
        assertEquals(1, repo.countRealCompletions())
    }
    @Test fun olderActiveTimeCannotOverwriteNewerCheckpoint() = runBlocking {
        repo.saveRunCheckpoint(snapshot().copy(confirmedActiveMs = 2000))
        repo.saveRunCheckpoint(snapshot())
        assertEquals(2000L, db.velarisDao().getRunById("run")!!.confirmedActiveMs)
    }
    @Test fun recoveryNeverAwardsOfflineTimeOrStartsAutomatically() = runBlocking {
        repo.saveRunCheckpoint(snapshot())
        val restored = repo.recoverInterruptedRunAfterProcessDeath()!!
        assertEquals(RunStatus.INTERRUPTED.name, restored.status)
        assertEquals(1000L, restored.confirmedActiveMs)
        assertEquals(0, repo.countRealCompletions())
    }
    @Test fun constructorRecoversAtSameStepInSecondBlock() = runBlocking {
        var now = 0L
        val clock = MonotonicClock { now }
        val original = PhaseEngine(clock)
        val program = CustomWorkoutProgram(title = "Test", blocks = listOf(
            WorkoutBlock(name = "First", contractionSec = 1, relaxationSec = 1, repetitions = 1),
            WorkoutBlock(name = "Second", contractionSec = 4, relaxationSec = 2, repetitions = 1)
        ))
        original.startCustomProgram(program)
        repeat(110) { now += 50; original.tick() }
        val before = original.currentSnapshot()
        repo.saveRunCheckpoint(before)
        val saved = requireNotNull(repo.recoverInterruptedRunAfterProcessDeath())
        val restarted = PhaseEngine(clock)
        val restored = restarted.restoreInterruptedFromCheckpoint(
            runId = saved.id, slotId = saved.slotId, startDate = saved.startDate, zoneId = saved.zoneId,
            protocol = before.protocol, soundPackSnapshot = before.soundPackSnapshot,
            metronomeStyleSnapshot = before.metronomeStyleSnapshot, confirmedActiveMs = saved.confirmedActiveMs,
            currentRepetition = saved.currentRepetition, currentPhase = PhaseType.valueOf(saved.currentPhase),
            phaseRemainingMs = saved.phaseRemainingMs, interruptionReason = "test",
            customBlocks = CustomProgramJsonParser.deserializeBlocks(requireNotNull(saved.customBlocksJson)),
            customStepIndex = requireNotNull(saved.customStepIndex)
        )
        assertEquals("Second", restored.currentBlockName)
        assertEquals(3500L, restored.phaseRemainingMs)
        assertEquals(before.confirmedHoldMs, restored.confirmedHoldMs)
        assertTrue(restarted.resume())
        repeat(130) { now += 50; restarted.tick() }
        assertEquals(PhaseType.RELAXATION, restarted.currentSnapshot().currentPhase)
        assertEquals(2000L, restarted.currentSnapshot().phaseRemainingMs)
        repeat(40) { now += 50; restarted.tick() }
        assertEquals(RunStatus.COMPLETED, restarted.currentSnapshot().status)
    }

    @Test fun legacyConstructorCheckpointCannotResumeAsRegularWorkout() = runBlocking {
        repo.saveRunCheckpoint(snapshot().copy(slotId = "prog_custom_run"))
        assertNull(repo.recoverInterruptedRunAfterProcessDeath())
        assertEquals(RunStatus.STOPPED.name, db.velarisDao().getRunById("run")!!.status)
        assertEquals(0, repo.countRealCompletions())
    }

    @Test fun updateMandatorySlotParametersPersistsAllFieldsAcrossPeriods() = runBlocking {
        val slots = repo.getOrCreateDailySlots(
            localDate = "2026-11-07",
            planId = WorkoutPersistenceRepository.REAL_PLAN_STANDARD_3,
            isDemo = false
        )
        val target = slots.first { it.slot.groupCode == PlanGroup.MORNING.code && it.slot.assignmentId.endsWith("_fast") }.slot

        repo.updateMandatorySlotParameters(
            targetSlot = target,
            newContractionMs = 3_000L,
            newRelaxationMs = 2_000L,
            newRepetitions = 40,
            newSetsCount = 3,
            newRestBetweenSetsMs = 10_000L,
            scope = MandatoryRepetitionsSaveScope.PERMANENT_ALL_PERIODS,
            planId = WorkoutPersistenceRepository.REAL_PLAN_STANDARD_3,
            isDemo = false
        )

        val updated = repo.getOrCreateDailySlots(
            localDate = "2026-11-07",
            planId = WorkoutPersistenceRepository.REAL_PLAN_STANDARD_3,
            isDemo = false
        )
        val morningFast = updated.first { it.slot.groupCode == PlanGroup.MORNING.code && it.slot.assignmentId.endsWith("_fast") }.slot
        val noonFast = updated.first { it.slot.groupCode == PlanGroup.NOON.code && it.slot.assignmentId.endsWith("_fast") }.slot
        val eveningFast = updated.first { it.slot.groupCode == PlanGroup.EVENING.code && it.slot.assignmentId.endsWith("_fast") }.slot

        listOf(morningFast, noonFast, eveningFast).forEach { slot ->
            assertEquals(3_000L, slot.contractionMs)
            assertEquals(2_000L, slot.relaxationMs)
            assertEquals(40, slot.repetitions)
            assertEquals(3, slot.setsCount)
            assertEquals(10_000L, slot.restBetweenSetsMs)
            // 3 * (40 * 5000) + 2 * 10000 = 620_000L
            assertEquals(620_000L, slot.totalActiveDurationMs)
        }
    }

    @Test fun statisticsHoldSecondsStrictlyExcludeRelaxationAndInterSetRest() = runBlocking {
        // 1. Полное выполнение тренировки: 10 повторов * (4с сжатие + 6с отдых) = 100с всего (40с чистого сжатия + 60с отдыха)
        val fullProto = DemoProtocolConfig(
            id = "slot_full_hold_test",
            titleRu = "Полный сет",
            contractionMs = 4_000L,
            relaxationMs = 6_000L,
            repetitions = 10,
            setsCount = 1
        )
        val fullSnap = PhaseEngineSnapshot(
            runId = "run_full_hold",
            slotId = "slot_full_hold_test",
            startDate = "2026-11-07",
            status = RunStatus.COMPLETED,
            protocol = fullProto,
            confirmedActiveMs = 100_000L,
            confirmedHoldMs = 40_000L,
            totalHoldDurationMs = 40_000L,
            totalActiveDurationMs = 100_000L,
            isDemo = false,
            isFreeMode = true
        )
        assertTrue(repo.completeRunAtomically(fullSnap))

        // 2. Досрочное завершение после 1 полного цикла (4с сжатие + 6с отдых = 10с активного времени из 100с)
        val earlySnap = fullSnap.copy(
            runId = "run_early_hold",
            slotId = "slot_early_hold_test",
            confirmedActiveMs = 10_000L,
            confirmedHoldMs = 4_000L
        )
        assertTrue(repo.completeRunAtomically(earlySnap))

        val overview = repo.loadWeeklyOverview(todayDateStr = "2026-11-07")
        // Чистое сжатие: 40с + 4с = 44с (фазы отдыха 60с + 6с НЕ входят в чистое сжатие!)
        assertEquals(44, overview.totalHoldSecondsInWeek)
        assertEquals(44, overview.totalHoldSecondsAllTime)
        // Общее время тренировок (с отдыхом): 100с + 10с = 110с
        assertEquals(110, overview.totalWorkoutSecondsInWeek)
        assertEquals(110, overview.totalWorkoutSecondsAllTime)
    }
}



