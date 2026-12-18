package com.velaris.wear

import com.example.domain.PhaseType
import com.example.domain.RunStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutSessionTest {
    private var now = 0L
    private val saved = mutableListOf<CompletedWorkout>()
    private val cues = mutableListOf<WorkoutCue>()
    private var cancellations = 0
    private var metronomeEnabled = false
    private val beats = mutableListOf<Long>()
    private val tactileBeats = mutableListOf<Pair<Long, WorkoutCue>>()
    private val session = WorkoutSession(
        clock = { now },
        wallTimeMs = { 1_800_000_000_000 },
        save = { saved.add(it) },
        cue = { cues.add(it) },
        cancelCue = { cancellations++ },
        metronomeTick = { beats.add(now) },
        metronomeEnabled = { metronomeEnabled },
        tactileRhythm = { tactileBeats.add(now to it) }
    )
    private val state get() = session.state.value

    @Test
    fun metronomeFollowsActiveTimeAndPhaseCuesTakeTheBeat() {
        metronomeEnabled = true
        val program = watchPrograms[0].copy(contractionMs = 3_000, relaxationMs = 1_000, repetitions = 1)
        session.start(program)
        assertEquals(4L, state.remainingSeconds)
        advance(2_999)
        assertTrue(beats.isEmpty())
        advance(1)
        advance(1_000)
        assertEquals(listOf(4_000L), beats)
        assertEquals(3L, state.remainingSeconds)
        advance(250)
        session.pause()
        advance(10_000)
        assertEquals(listOf(4_000L), beats)
        assertEquals(3L, state.remainingSeconds)
        session.resume()
        assertEquals(750L, session.delayToNextUpdate(now))
        advance(750)
        assertEquals(listOf(4_000L, 15_000L), beats)
        advance(1_000)
        assertEquals(PhaseType.RELAXATION, state.phase)
        assertEquals(1L, state.remainingSeconds)
        advance(1_000)
        assertEquals(0L, state.remainingSeconds)
        assertEquals(listOf(4_000L, 15_000L), beats)
        assertEquals(listOf(WorkoutCue.CONTRACTION, WorkoutCue.RELAXATION, WorkoutCue.COMPLETED), cues)
    }

    @Test
    fun fastWorkoutUsesOnlyPhaseCuesWhenEveryBoundaryIsABeat() {
        metronomeEnabled = true
        session.start(watchPrograms.first().copy(repetitions = 2))
        advance(3_000)
        repeat(4) { advance(1_000) }
        assertTrue(beats.isEmpty())
        assertTrue(tactileBeats.isEmpty())
        assertEquals(5, cues.size)
    }

    @Test
    fun tactileRhythmRepeatsEachFiveActiveSecondsWithADifferentPatternPerPhase() {
        session.start(watchPrograms[1].copy(repetitions = 1))
        advance(3_000)
        repeat(23) { advance(1_000) }
        advance(500)
        session.pause()
        advance(10_000)
        assertEquals(
            listOf(8_000L, 13_000L, 18_000L, 23_000L).map { it to WorkoutCue.CONTRACTION_RHYTHM },
            tactileBeats
        )
        session.resume()
        advance(500)
        repeat(11) { advance(1_000) }
        assertEquals(43_000L to WorkoutCue.RELAXATION_RHYTHM, tactileBeats.last())
        assertEquals(5, tactileBeats.size)
        assertEquals(listOf(WorkoutCue.CONTRACTION, WorkoutCue.RELAXATION, WorkoutCue.COMPLETED), cues)
    }

    @Test
    fun lateTactileBeatsAreSkippedInsteadOfReplayed() {
        session.start(watchPrograms[1])
        advance(3_000)
        advance(6_000)
        assertTrue(tactileBeats.isEmpty())
        repeat(4) { advance(1_000) }
        assertEquals(listOf(13_000L to WorkoutCue.CONTRACTION_RHYTHM), tactileBeats)
    }

    @Test
    fun presetsCompleteEveryCycleIncludingFinalRestAndSaveOnce() {
        val expected = listOf(
            listOf(100L, 1_000L, 1_000L, 200_000L),
            listOf(10L, 25_000L, 10_000L, 350_000L),
            listOf(10L, 45_000L, 15_000L, 600_000L)
        )
        assertEquals(3, watchPrograms.size)
        watchPrograms.zip(expected).forEachIndexed { index, (program, values) ->
            val (cycles, contraction, rest, duration) = values
            assertEquals(cycles, program.repetitions.toLong())
            assertEquals(contraction, program.contractionMs)
            assertEquals(rest, program.relaxationMs)
            assertEquals(duration, program.totalActiveDurationMs)
            val startedAt = now
            session.start(program)
            cues.clear()
            for (seconds in 3L downTo 1L) {
                assertEquals(RunStatus.PREPARING, state.status)
                assertEquals(seconds, state.seconds)
                advance(1_000)
            }
            assertEquals(listOf(WorkoutCue.CONTRACTION), cues)
            repeat(cycles.toInt()) { repetition ->
                assertEquals(repetition + 1, state.cycle)
                assertEquals(RunStatus.RUNNING, state.status)
                assertEquals(PhaseType.CONTRACTION, state.phase)
                advance(contraction)
                assertEquals(PhaseType.RELAXATION, state.phase)
                assertEquals(repetition + 1, state.cycle)
                assertEquals(rest / 1_000, state.seconds)
                advance(rest - 1)
                assertEquals(RunStatus.RUNNING, state.status)
                assertEquals(index, saved.size)
                advance(1)
            }
            assertEquals(duration + 3_000, now - startedAt)
            assertEquals(RunStatus.COMPLETED, state.status)
            advance(1_000)
            advance(1_000)
            assertEquals(List(cycles.toInt()) { listOf(WorkoutCue.CONTRACTION, WorkoutCue.RELAXATION) }.flatten() + WorkoutCue.COMPLETED, cues)
            assertEquals(index + 1, saved.size)
            assertEquals(program.titleRu, saved.last().title)
            assertEquals(duration, saved.last().durationMs)
            assertEquals(1_800_000_000_000L, saved.last().completedAtMs)
        }
        assertEquals(3, saved.map { it.id }.distinct().size)
    }

    @Test
    fun pauseFreezesPhaseAndContinuesFromExactRemainderWithoutCue() {
        session.start(watchPrograms.first())
        advance(3_000)
        now += 370
        session.pause()
        assertEquals(RunStatus.PAUSED, state.status)
        assertEquals(1, cancellations)
        advance(60_000)
        assertEquals(listOf(WorkoutCue.CONTRACTION), cues)
        session.start(watchPrograms.last())
        assertEquals(100, state.cycles)
        session.resume()
        assertEquals(RunStatus.RUNNING, state.status)
        advance(629)
        assertEquals(PhaseType.CONTRACTION, state.phase)
        advance(1)
        assertEquals(PhaseType.RELAXATION, state.phase)
        assertEquals(listOf(WorkoutCue.CONTRACTION, WorkoutCue.RELAXATION), cues)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun cancelledStopDuringCountdownResumesCountdownAndRequiresConfirmationAgain() {
        session.start(watchPrograms.first())
        advance(1_200)
        session.requestStop()
        assertEquals(RunStatus.PAUSED, state.status)
        assertTrue(state.confirmingStop)
        session.resume()
        assertEquals(RunStatus.PAUSED, state.status)
        session.cancelStop()
        assertFalse(state.confirmingStop)
        advance(1_000)
        session.resume()
        advance(1_799)
        assertEquals(RunStatus.PREPARING, state.status)
        assertTrue(cues.isEmpty())
        advance(1)
        assertEquals(RunStatus.RUNNING, state.status)
        session.confirmStop()
        assertEquals(RunStatus.RUNNING, state.status)
        session.requestStop()
        session.confirmStop()
        assertEquals(RunStatus.STOPPED, state.status)
        assertEquals(listOf(WorkoutCue.CONTRACTION), cues)
        advance(1_000_000)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun missedPhaseInterruptsWithoutBacklogOrHistory() {
        session.start(watchPrograms.first())
        advance(3_000)
        advance(2_050)
        assertEquals(RunStatus.INTERRUPTED, state.status)
        assertEquals(listOf(WorkoutCue.CONTRACTION, WorkoutCue.INTERRUPTED), cues)
        assertEquals(1, cancellations)
        session.resume()
        advance(1_000_000)
        assertEquals(RunStatus.INTERRUPTED, state.status)
        assertEquals(listOf(WorkoutCue.CONTRACTION, WorkoutCue.INTERRUPTED), cues)
        assertTrue(saved.isEmpty())
        session.dismissResult()
        assertEquals(RunStatus.IDLE, state.status)
    }

    @Test
    fun lateFinalTickStillCreditsTheWorkoutWhenAllPhaseCuesWereDelivered() {
        val program = watchPrograms.first().copy(repetitions = 1)
        session.start(program)
        advance(3_000)
        advance(1_000)
        assertEquals(PhaseType.RELAXATION, state.phase)
        advance(3_000)
        assertEquals(RunStatus.COMPLETED, state.status)
        assertEquals(listOf(WorkoutCue.CONTRACTION, WorkoutCue.RELAXATION, WorkoutCue.COMPLETED), cues)
        assertEquals(program.totalActiveDurationMs, saved.single().durationMs)
    }

    @Test
    fun serviceLossAndFreshProcessDoNotResumeOrCreditAnAttempt() {
        session.start(watchPrograms.first())
        advance(3_000)
        session.pause()
        session.serviceEnded()
        assertEquals(RunStatus.INTERRUPTED, state.status)
        advance(1_000_000)
        assertTrue(saved.isEmpty())
        val restarted = WorkoutSession({ now }, { 0L }, { saved.add(it) }, {}, {})
        assertEquals(RunStatus.IDLE, restarted.state.value.status)
    }

    private fun advance(ms: Long) {
        now += ms
        session.tick()
    }

    @Test
    fun retryAfterWriteFailureKeepsOriginalIdAndBlocksEarlyDismiss() {
        val attempts = mutableListOf<CompletedWorkout>()
        lateinit var complete: () -> Unit
        val run = WorkoutSession({ now }, { now }, { attempts.add(it); attempts.size > 1 }, {}, {},
            saveAsync = { write, done -> complete = { done(write()) } })
        run.start(watchPrograms.first().copy(repetitions = 1))
        for (ms in listOf(3000L, 1000L, 1000L)) {
            now += ms
            run.tick()
        }
        run.dismissResult()
        assertTrue(run.state.value.saving)
        complete()
        assertTrue(run.state.value.historyError)
        run.retrySave()
        complete()
        assertFalse(run.state.value.historyError)
        assertEquals(2, attempts.size)
        assertEquals(attempts.first(), attempts.last())
    }
}
