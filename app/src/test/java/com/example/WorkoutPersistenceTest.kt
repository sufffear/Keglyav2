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
}


