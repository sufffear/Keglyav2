package com.example

import com.example.data.DailySlotEntity
import com.example.data.DailySlotWithCompletion
import com.example.domain.DemoProtocolConfig
import com.example.domain.PhaseEngine
import com.example.domain.RunStatus
import com.example.domain.SignalType
import com.example.ui.seriesDurationSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreparationDurationTest {

    @Test fun preparationDurationsChangeCountdownAndRingWithoutCountingActiveTime() {
        listOf(3, 5, 10, 15).forEach { seconds ->
            var now = 100_000L
            val signals = mutableListOf<SignalType>()
            val engine = PhaseEngine(
                clock = { now },
                onSignal = { signal, _, _ -> signals.add(signal) },
                preparationDurationMs = seconds * 1_000L,
            )
            val proto = DemoProtocolConfig(
                id = "prep_$seconds",
                titleRu = "Подготовка $seconds",
                contractionMs = 1_000L,
                relaxationMs = 1_000L,
                repetitions = 2,
            )
            assertTrue(engine.start(proto))
            val start = engine.currentSnapshot()
            assertEquals(seconds * 1_000L, start.preparationDurationMs)
            assertEquals(seconds * 1_000L, start.prepRemainingMs)
            assertEquals(1f, start.computeVisualRingProgress(now), 0.001f)
            assertEquals(seconds * 1_000L, start.computeVisualRemainingMs(now))

            // Половина подготовки: кольцо и остаток согласованы, активное время ещё не начисляется.
            val half = now + seconds * 500L
            assertEquals(seconds * 500L, start.computeVisualRemainingMs(half))
            assertEquals(0.5f, start.computeVisualRingProgress(half), 0.01f)
            assertEquals(0L, start.confirmedActiveMs)

            // Тикаем по секундам до запуска фазы: три сигнала подготовки, активное время 0.
            for (i in 1..seconds) {
                now += 1_000L
                engine.tick()
                assertEquals(0L, engine.currentSnapshot().confirmedActiveMs)
            }
            val running = engine.currentSnapshot()
            assertEquals(RunStatus.RUNNING, running.status)
            assertEquals(0L, running.confirmedActiveMs)
            assertEquals("Три сигнала подготовки для $seconds с", 3, signals.count { it == SignalType.PREP_TICK })
            assertEquals(SignalType.CONTRACTION, signals.last())
        }
    }

    @Test fun changingSettingForNextRunDoesNotShortenAlreadyStartedPreparation() {
        var now = 0L
        val engine = PhaseEngine(clock = { now }, preparationDurationMs = 10_000L)
        val proto = DemoProtocolConfig(
            id = "p", titleRu = "P", contractionMs = 1_000L, relaxationMs = 1_000L, repetitions = 1,
        )
        engine.start(proto)
        // Меняем настройку для будущего запуска, но текущая подготовка сохраняет снимок 10 с.
        engine.preparationDurationMs = 3_000L
        assertEquals(10_000L, engine.currentSnapshot().prepRemainingMs)
        repeat(3) {
            now += 1_000L
            engine.tick()
        }
        assertEquals(RunStatus.PREPARING, engine.currentSnapshot().status)
        assertEquals(7_000L, engine.currentSnapshot().prepRemainingMs)
    }

    @Test fun seriesDurationUsesConfiguredPreparationSeconds() {
        fun slot(index: Int) = DailySlotWithCompletion(
            slot = DailySlotEntity(
                id = "s$index",
                dailyPlanId = "plan",
                localDate = "2026-12-19",
                assignmentId = "a$index",
                groupCode = "MORNING",
                sortOrder = index,
                titleRu = "Упражнение $index",
                contractionMs = 1_000L,
                relaxationMs = 1_000L,
                repetitions = 10,
                isLastInGroup = index == 1,
                isDemo = false,
            ),
            completion = null,
        )
        val slots = listOf(slot(0), slot(1))
        val with3 = seriesDurationSeconds(slots, delaySeconds = 12, preparationSeconds = 3)
        val with10 = seriesDurationSeconds(slots, delaySeconds = 12, preparationSeconds = 10)
        // 2 слота × 10 повторов × 2 с = 40 с + 2 подготовки + 12 с перерыва.
        assertEquals(40 + 6 + 12, with3)
        assertEquals(40 + 20 + 12, with10)
    }
}
