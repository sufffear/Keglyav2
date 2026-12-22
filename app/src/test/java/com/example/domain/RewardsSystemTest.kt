package com.example.domain

import com.example.data.WeeklyDaySummary
import com.example.data.WeeklyOverviewState
import com.example.data.WorkoutCompletionEntity
import com.example.data.WorkoutRunEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardsSystemTest {

    @Test
    fun `empty history reports honest zero scores and stage one`() {
        val state = MuscleBalanceEvaluator.evaluate(
            dailySlots = emptyList(),
            weeklyOverview = WeeklyOverviewState(availableFreezeShields = 2, maxFreezeShields = 3),
            completedRuns = emptyList(),
            completions = emptyList(),
            freeTemplates = emptyList(),
            customPrograms = emptyList()
        )
        assertEquals(0, state.balance.strengthScore)
        assertEquals(0, state.balance.enduranceScore)
        assertEquals(0, state.balance.flexibilityScore)
        assertEquals(0, state.balance.toneScore)
        assertEquals(0, state.balance.harmonyIndex)
        assertEquals("—", state.balance.strongestAxisTitleRu)
        assertEquals(1, state.mastery.level)
        assertEquals(5, state.mastery.maxLevel)
        assertEquals("Старт", state.mastery.titleRu)
        assertEquals(0, state.unlockedAchievementsCount)
        assertEquals(6, state.achievements.size)
        // Unified shield count from WeeklyOverviewState
        assertEquals(2, state.mastery.streakShieldCharges)
        assertEquals(3, state.mastery.maxShieldCharges)
    }

    @Test
    fun `interrupted runs do not count toward clean execution mark`() {
        val runs = (1..5).map { idx ->
            WorkoutRunEntity(
                id = "run_$idx",
                slotId = "slot_$idx",
                status = RunStatus.COMPLETED.name,
                startedAtEpochMs = idx * 1000L,
                startDate = "2026-12-22",
                zoneId = "UTC",
                planVersion = 2,
                titleRu = "Test",
                groupCode = "MORNING",
                contractionMs = 5_000L,
                relaxationMs = 5_000L,
                repetitions = 10,
                isLastInGroup = false,
                soundPackIdSnapshot = "default",
                metronomeStyleIdSnapshot = "default",
                confirmedActiveMs = 100_000L,
                currentRepetition = 10,
                currentPhase = "RELAXATION",
                phaseRemainingMs = 0L,
                checkpointWallEpochMs = idx * 1000L + 100_000L,
                bootSessionId = "boot_1",
                interruptionReason = "user_pause",
                isDemo = false
            )
        }
        val completions = (1..5).map { idx ->
            WorkoutCompletionEntity(
                runId = "run_$idx",
                slotId = "slot_$idx",
                localDate = "2026-12-22",
                completedAtEpochMs = idx * 1000L + 100_000L,
                optionalDifficulty = null,
                isDemo = false
            )
        }
        val state = MuscleBalanceEvaluator.evaluate(
            dailySlots = emptyList(),
            weeklyOverview = WeeklyOverviewState(currentStreakDays = 1),
            completedRuns = runs,
            completions = completions,
            freeTemplates = emptyList(),
            customPrograms = emptyList()
        )
        val clean = state.achievements.first { it.id == "ach_clean_run" }
        assertEquals(0, clean.currentValue)
        assertFalse(clean.isUnlocked)
        assertEquals(MedalTier.LOCKED, clean.currentTier)
    }

    @Test
    fun `habit stages advance strictly by real active days`() {
        fun stageForDays(activeDays: Int): Pair<Int, String> {
            val days = (1..activeDays).map {
                WeeklyDaySummary(
                    localDate = "2026-11-${it.toString().padStart(2, '0')}",
                    shortLabelRu = "Пн",
                    dayOfMonthLabel = it.toString(),
                    isToday = it == activeDays,
                    completedCount = 1,
                    assignedCount = 3,
                    plannedCompletedCount = 1,
                    freeCompletedCount = 0,
                    completedTitlesRu = listOf("Тренировка")
                )
            }
            val state = MuscleBalanceEvaluator.evaluate(
                dailySlots = emptyList(),
                weeklyOverview = WeeklyOverviewState(
                    days = days,
                    calendarDaysByDate = days.associateBy { it.localDate },
                    currentStreakDays = activeDays
                ),
                completedRuns = emptyList(),
                completions = emptyList(),
                freeTemplates = emptyList(),
                customPrograms = emptyList()
            )
            return state.mastery.level to state.mastery.titleRu
        }
        assertEquals(1 to "Старт", stageForDays(2))
        assertEquals(2 to "Вход в ритм", stageForDays(3))
        assertEquals(3 to "Опора", stageForDays(7))
        assertEquals(4 to "Устойчивость", stageForDays(21))
        assertEquals(5 to "Мастерство", stageForDays(60))
    }

    @Test
    fun `medal tiers follow three calm thresholds`() {
        val ach = KegelAchievement(
            id = "ach_relax_time",
            titleRu = "Глубина отдыха",
            descriptionRu = "Test",
            category = AchievementCategory.TECHNIQUE,
            currentValue = 0,
            targetValue = 15,
            unitRu = "мин",
            isUnlocked = false,
            badgeSymbol = "",
            tierThresholds = listOf(15, 60, 180)
        )
        assertEquals(MedalTier.LOCKED, ach.currentTier)
        assertEquals(MedalTier.BRONZE, ach.copy(currentValue = 15, isUnlocked = true).currentTier)
        assertEquals(MedalTier.SILVER, ach.copy(currentValue = 60, isUnlocked = true).currentTier)
        assertEquals(MedalTier.GOLD, ach.copy(currentValue = 180, isUnlocked = true).currentTier)
        assertTrue(ach.copy(currentValue = 180, isUnlocked = true).nextTier == null)
    }
}
