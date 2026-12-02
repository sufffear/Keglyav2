package com.example

import com.example.domain.*
import org.junit.Assert.*
import org.junit.Test

class WorkoutReliabilityTest {
    private class Clock : MonotonicClock {
        var now = 0L
        override fun elapsedRealtimeMs() = now
    }
    private val clock = Clock()
    private val signals = mutableListOf<SignalType>()
    private val engine = PhaseEngine(clock, onSignal = { signal, _, _ -> signals += signal })
    private val protocol = DemoProtocolConfig("test", "Тест", 1000, 1000, 2, true, PlanGroup.MORNING)
    private fun advance(ms: Long) { repeat((ms / 50).toInt()) { clock.now += 50; engine.tick() } }
    private fun custom() = CustomWorkoutProgram(title = "Программа", blocks = listOf(
        WorkoutBlock(contractionSec = 1, relaxationSec = 1, repetitions = 1)))

    @Test fun normalWorkoutAfterCustomUsesItsOwnRepetitions() {
        engine.startCustomProgram(custom())
        advance(5000)
        assertEquals(RunStatus.COMPLETED, engine.currentSnapshot().status)
        engine.start(protocol)
        advance(5000)
        assertEquals(RunStatus.RUNNING, engine.currentSnapshot().status)
        assertEquals(2, engine.currentSnapshot().currentRepetition)
        advance(2000)
        assertEquals(RunStatus.COMPLETED, engine.currentSnapshot().status)
        assertEquals(4000L, engine.currentSnapshot().confirmedActiveMs)
    }
    @Test fun repeatedConstructorAttemptsHaveDistinctCreditIds() {
        val program = custom()
        engine.startCustomProgram(program, runId = "first")
        val firstSlot = engine.currentSnapshot().slotId
        advance(5000)
        engine.startCustomProgram(program, runId = "second")
        assertNotEquals(firstSlot, engine.currentSnapshot().slotId)
    }
    @Test fun pauseDoesNotCountWaitingOrResumePreparation() {
        engine.start(protocol)
        advance(3500)
        engine.pause()
        clock.now += 100000
        engine.tick()
        assertEquals(500L, engine.currentSnapshot().confirmedActiveMs)
        assertTrue(engine.resume())
        advance(3000)
        assertEquals(500L, engine.currentSnapshot().confirmedActiveMs)
        advance(500)
        assertEquals(PhaseType.RELAXATION, engine.currentSnapshot().currentPhase)
    }
    @Test fun schedulerGapInterruptsWithoutAwardingMissedTime() {
        engine.start(protocol)
        advance(3500)
        signals.clear()
        clock.now += 10000
        engine.tick()
        assertEquals(RunStatus.INTERRUPTED, engine.currentSnapshot().status)
        assertEquals(500L, engine.currentSnapshot().confirmedActiveMs)
        assertEquals(listOf(SignalType.PAUSED), signals)
    }
    @Test fun completionHappensOnceAndRejectsStaleStopCommand() {
        engine.start(protocol)
        advance(7000)
        val completed = engine.currentSnapshot()
        engine.confirmStop()
        advance(5000)
        assertEquals(completed, engine.currentSnapshot())
        assertEquals(1, signals.count { it == SignalType.GROUP_COMPLETED })
    }
    @Test fun rapidSecondStartAndCancelledStopDoNotRestartWorkout() {
        engine.start(protocol)
        assertFalse(engine.start(protocol))
        advance(3500)
        engine.requestStop()
        engine.cancelStopDialog()
        assertEquals(RunStatus.PAUSED, engine.currentSnapshot().status)
        engine.confirmStop()
        assertEquals(RunStatus.PAUSED, engine.currentSnapshot().status)
    }

    @Test fun mandatoryProtocolSupportsUpTo500Repetitions() {
        val highRepProtocol = DemoProtocolConfig(
            id = "real_v2_morning_fast",
            titleRu = "Быстрые сокращения",
            contractionMs = 1_000L,
            relaxationMs = 1_000L,
            repetitions = 500,
            isLastInGroup = false,
            group = PlanGroup.MORNING
        )
        assertTrue(engine.selectProtocolIfIdle(highRepProtocol))
        assertTrue(engine.start(highRepProtocol))
        assertEquals(500, engine.currentSnapshot().totalRepetitions)
    }

    @Test fun rapid1s1sPhaseSwitchingEmitsAllTransitionsCleanly() {
        val fast10 = DemoProtocolConfig(
            id = "fast_10",
            titleRu = "Быстрые 10",
            contractionMs = 1_000L,
            relaxationMs = 1_000L,
            repetitions = 10,
            isLastInGroup = false,
            group = PlanGroup.MORNING
        )
        signals.clear()
        assertTrue(engine.start(fast10))
        // 3s подготовка + 10 * (1s сжатие + 1s отдых) = 23s
        advance(23_000L)
        assertEquals(RunStatus.COMPLETED, engine.currentSnapshot().status)
        assertEquals(10, signals.count { it == SignalType.CONTRACTION })
        assertEquals(10, signals.count { it == SignalType.RELAXATION })
        assertEquals(1, signals.count { it == SignalType.SET_COMPLETED })
    }

    @Test fun multiSetProtocolExecutesInterSetRestAndCompletesAllSets() {
        val multiSet = DemoProtocolConfig(
            id = "multi_set_test",
            titleRu = "Два подхода",
            contractionMs = 1_000L,
            relaxationMs = 1_000L,
            repetitions = 2,
            setsCount = 2,
            restBetweenSetsMs = 2_000L,
            isLastInGroup = true,
            group = PlanGroup.MORNING
        )
        signals.clear()
        assertTrue(engine.start(multiSet))

        // 3s подготовка + 2 повтора * (1s + 1s) = 7s -> переход в отдых между подходами 1 и 2
        advance(7_000L)
        val interSetSnap = engine.currentSnapshot()
        assertEquals(RunStatus.RUNNING, interSetSnap.status)
        assertTrue(interSetSnap.isInterSetRest)
        assertEquals(1, interSetSnap.currentSet)
        assertEquals(2, interSetSnap.totalSets)
        assertEquals("Отдых между подходами", interSetSnap.headlineCommandRu)
        assertEquals(1, signals.count { it == SignalType.SET_COMPLETED })

        // Проходит 2s отдыха между подходами -> начало 2-го подхода, 1-й повтор, фаза сжатия
        advance(2_000L)
        val set2Start = engine.currentSnapshot()
        assertFalse(set2Start.isInterSetRest)
        assertEquals(2, set2Start.currentSet)
        assertEquals(1, set2Start.currentRepetition)
        assertEquals(PhaseType.CONTRACTION, set2Start.currentPhase)

        // Ещё 4s второго подхода (2 повтора по 2s) -> полное завершение упражнения
        advance(4_000L)
        val finished = engine.currentSnapshot()
        assertEquals(RunStatus.COMPLETED, finished.status)
        assertEquals(10_000L, finished.confirmedActiveMs)
        assertEquals(4_000L, finished.confirmedHoldMs)
        assertEquals(1, signals.count { it == SignalType.GROUP_COMPLETED })
    }

    @Test fun pureContractionTimeExcludesRelaxationAndInterSetRest() {
        val proto = DemoProtocolConfig(
            id = "pure_hold_check",
            titleRu = "Проверка чистого сжатия",
            contractionMs = 3_000L,
            relaxationMs = 5_000L,
            repetitions = 2,
            setsCount = 2,
            restBetweenSetsMs = 10_000L,
            isLastInGroup = false,
            group = PlanGroup.MORNING
        )
        assertTrue(engine.start(proto))

        // 3s подготовка + 3s первой фазы сжатия
        advance(6_000L)
        assertEquals(3_000L, engine.currentSnapshot().confirmedActiveMs)
        assertEquals(3_000L, engine.currentSnapshot().confirmedHoldMs)
        assertEquals(PhaseType.RELAXATION, engine.currentSnapshot().currentPhase)

        // 5s фазы отдыха: общее активное время растёт до 8s, но чистое сжатие остаётся ровно 3s
        advance(5_000L)
        assertEquals(8_000L, engine.currentSnapshot().confirmedActiveMs)
        assertEquals(3_000L, engine.currentSnapshot().confirmedHoldMs)
        assertEquals(5_000L, engine.currentSnapshot().confirmedRelaxationMs)

        // 2-й повтор 1-го подхода: 3s сжатие + 5s отдых
        advance(8_000L)
        assertEquals(16_000L, engine.currentSnapshot().confirmedActiveMs)
        assertEquals(6_000L, engine.currentSnapshot().confirmedHoldMs)
        assertTrue(engine.currentSnapshot().isInterSetRest)

        // 10s отдыха между подходами: активное время растёт до 26s, чистое сжатие остаётся 6s
        advance(10_000L)
        assertEquals(26_000L, engine.currentSnapshot().confirmedActiveMs)
        assertEquals(6_000L, engine.currentSnapshot().confirmedHoldMs)

        // Досрочное завершение: в зачёт чистого сжатия идёт ровно 6s (без 10s отдыха в повторах и 10s между подходами)
        val completedEarly = engine.completeEarly()
        assertEquals(RunStatus.COMPLETED, completedEarly.status)
        assertEquals(26_000L, completedEarly.confirmedActiveMs)
        assertEquals(6_000L, completedEarly.confirmedHoldMs)
    }
}


