package com.example.domain

import com.example.data.DailySlotWithCompletion
import com.example.data.FreeIntervalTemplateEntity
import com.example.data.WeeklyOverviewState
import com.example.data.WorkoutCompletionEntity
import com.example.data.WorkoutRunEntity
import kotlin.math.roundToInt

/**
 * 4-осевой индекс баланса мышц тазового дна:
 * считается строго по реальным завершённым сессиям (0% при отсутствии данных).
 */
data class MuscleBalanceMetrics(
    val strengthScore: Int = 0,
    val enduranceScore: Int = 0,
    val flexibilityScore: Int = 0,
    val toneScore: Int = 0,
    val harmonyIndex: Int = 0,
    val strongestAxisTitleRu: String = "—",
    val focusAxisTitleRu: String = "Сила",
    val dailyAdviceTitleRu: String = "Начните с первой тренировки",
    val dailyAdviceBodyRu: String = "После первой завершённой сессии здесь появится распределение нагрузки по 4 направлениям.",
    val recommendedExtraPresetSlotIndex: Int = 102,
    val recommendedExtraPresetTitleRu: String = "Силовой контроль (5 мин)",
    val totalRelaxationMinutes: Int = 0,
    val totalContractionMinutes: Int = 0,
    val evaluatedSessionsCount: Int = 0
)

/**
 * Мягкая адаптация нагрузки на основе последних оценок сложности («Легко / Нормально / Сложно»).
 */
enum class AdaptationStatus {
    OPTIMAL_RHYTHM,
    READY_TO_PROGRESS,
    GENTLE_RECOVERY,
    AWAITING_FEEDBACK
}

data class LoadAdaptationRecommendation(
    val status: AdaptationStatus = AdaptationStatus.AWAITING_FEEDBACK,
    val badgeRu: String = "Калибровка",
    val titleRu: String = "Оценивайте ощущения после подхода",
    val descriptionRu: String = "Нажмите «Легко», «Нормально» или «Сложно» после завершения тренировки — приложение подскажет оптимальный режим без перегрузки.",
    val actionLabelRu: String = "Открыть пресет «Силовой контроль»",
    val targetPresetSlotIndex: Int = 102,
    val ratedSessionsCount: Int = 0,
    val easyCount: Int = 0,
    val normalCount: Int = 0,
    val hardCount: Int = 0
)

/**
 * Этап привычки (1..5) — считается исключительно по реальным дням практики.
 */
data class MasteryRankInfo(
    val level: Int = 1,
    val maxLevel: Int = 5,
    val titleRu: String = "Старт",
    val subtitleRu: String = "Знакомство с ритмом",
    val currentPoints: Int = 0,
    val nextLevelPoints: Int = 3,
    val progressFraction: Float = 0f,
    val goldenDaysCount: Int = 0,
    val streakShieldCharges: Int = 0,
    val maxShieldCharges: Int = 3
)

/**
 * Направление знака практики.
 */
enum class AchievementCategory(val titleRu: String) {
    RHYTHM("Ритм"),
    TECHNIQUE("Баланс"),
    MASTERY("Точность")
}

/**
 * 3 спокойных уровня знака практики (без эмодзи и лишней мишуры).
 */
enum class MedalTier(
    val level: Int,
    val titleRu: String,
    val badgeIcon: String
) {
    LOCKED(0, "В пути", "○○○"),
    BRONZE(1, "Базовый", "●○○"),
    SILVER(2, "Уверенный", "●●○"),
    GOLD(3, "Эталон", "●●●")
}

/**
 * Честный знак практики по реальной измеримой метрике (3 уровня: Базовый / Уверенный / Эталон).
 */
data class KegelAchievement(
    val id: String,
    val titleRu: String,
    val descriptionRu: String,
    val category: AchievementCategory,
    val currentValue: Int,
    val targetValue: Int,
    val unitRu: String,
    val isUnlocked: Boolean,
    val badgeSymbol: String,
    val tierThresholds: List<Int> = listOf(
        targetValue,
        maxOf(targetValue + 1, targetValue * 2),
        maxOf(targetValue + 2, targetValue * 4)
    )
) {
    val currentTier: MedalTier
        get() {
            val t = tierThresholds
            if (t.size < 3) return if (isUnlocked) MedalTier.BRONZE else MedalTier.LOCKED
            return when {
                currentValue >= t[2] -> MedalTier.GOLD
                currentValue >= t[1] -> MedalTier.SILVER
                currentValue >= t[0] || isUnlocked -> MedalTier.BRONZE
                else -> MedalTier.LOCKED
            }
        }

    val nextTier: MedalTier?
        get() = when (currentTier) {
            MedalTier.LOCKED -> MedalTier.BRONZE
            MedalTier.BRONZE -> MedalTier.SILVER
            MedalTier.SILVER -> MedalTier.GOLD
            MedalTier.GOLD -> null
        }

    val nextTierTarget: Int
        get() {
            val t = tierThresholds
            if (t.size < 3) return targetValue
            return when (currentTier) {
                MedalTier.LOCKED -> t[0]
                MedalTier.BRONZE -> t[1]
                MedalTier.SILVER -> t[2]
                MedalTier.GOLD -> t[2]
            }
        }

    val progressFraction: Float
        get() {
            val target = nextTierTarget
            return if (target <= 0) 1f else (currentValue.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        }
}

/**
 * Полное состояние экрана «Баланс и Достижения» (и виджета на Главной).
 */
data class MuscleBalanceAndMasteryState(
    val balance: MuscleBalanceMetrics = MuscleBalanceMetrics(),
    val adaptation: LoadAdaptationRecommendation = LoadAdaptationRecommendation(),
    val mastery: MasteryRankInfo = MasteryRankInfo(),
    val achievements: List<KegelAchievement> = emptyList()
) {
    val unlockedAchievementsCount: Int
        get() = achievements.count { it.isUnlocked }
}

/**
 * Вычислитель 4-осевого индекса баланса мышц, рангов мастерства, адаптации нагрузки и ачивок.
 * Работает детерминированно по реальной истории тренировок Room (`WorkoutRunEntity`, `WorkoutCompletionEntity`)
 * и текущему недельному обзору.
 */
object MuscleBalanceEvaluator {

    private data class StageDef(
        val level: Int,
        val minDays: Int,
        val nextDays: Int,
        val titleRu: String,
        val subtitleRu: String
    )

    private val habitStages = listOf(
        StageDef(1, 0, 3, "Старт", "Знакомство с ритмом"),
        StageDef(2, 3, 7, "Вход в ритм", "Первая устойчивая привычка"),
        StageDef(3, 7, 21, "Опора", "Стабильная регулярность"),
        StageDef(4, 21, 60, "Устойчивость", "Практика стала частью дня"),
        StageDef(5, 60, 60, "Мастерство", "Осознанный контроль и стабильность")
    )

    fun evaluate(
        dailySlots: List<DailySlotWithCompletion>,
        weeklyOverview: WeeklyOverviewState,
        completedRuns: List<WorkoutRunEntity>,
        completions: List<WorkoutCompletionEntity>,
        freeTemplates: List<FreeIntervalTemplateEntity>,
        customPrograms: List<CustomWorkoutProgram>
    ): MuscleBalanceAndMasteryState {
        val completedSlotsToday = dailySlots.count { it.isCompleted }
        val totalCompletions = maxOf(completions.size, weeklyOverview.days.sumOf { it.completedCount }, completedSlotsToday)
        val streakDays = weeklyOverview.currentStreakDays

        // Сопоставляем завершённые подходы с параметрами их фаз
        val runById = completedRuns.associateBy { it.id }
        val runBySlotId = completedRuns.associateBy { it.slotId }

        var fastTwitchPoints = 0.0
        var strengthPoints = 0.0
        var endurancePoints = 0.0
        var flexibilityPoints = 0.0
        var totalContractionSec = 0L
        var totalRelaxationSec = 0L
        var uninterruptedCompletedRuns = 0

        if (completions.isNotEmpty() || completedRuns.isNotEmpty()) {
            val effectiveRuns = if (completions.isNotEmpty()) {
                completions.mapNotNull { comp ->
                    runById[comp.runId] ?: runBySlotId[comp.slotId]
                }.ifEmpty { completedRuns.filter { it.status == RunStatus.COMPLETED.name } }
            } else {
                completedRuns.filter { it.status == RunStatus.COMPLETED.name }
            }

            effectiveRuns.forEach { run ->
                val cSec = (run.contractionMs / 1000L).coerceAtLeast(1L)
                val rSec = (run.relaxationMs / 1000L).coerceAtLeast(1L)
                val reps = run.repetitions.coerceAtLeast(1)
                val sets = run.setsCount.coerceIn(1, 20)
                val interSetTotalMs = (sets - 1).coerceAtLeast(0) * run.restBetweenSetsMs.coerceAtLeast(0L)
                val plannedTotalMs = ((run.contractionMs + run.relaxationMs) * reps * sets) + interSetTotalMs
                val actualActiveMs = if (run.confirmedActiveMs in 1L until plannedTotalMs) {
                    run.confirmedActiveMs
                } else {
                    plannedTotalMs
                }
                val pureHoldMs = computePureHoldMs(
                    confirmedActiveMs = actualActiveMs,
                    contractionMs = run.contractionMs,
                    relaxationMs = run.relaxationMs,
                    repetitions = reps,
                    setsCount = sets,
                    restBetweenSetsMs = run.restBetweenSetsMs
                )
                val pureRelaxMs = (actualActiveMs - pureHoldMs).coerceAtLeast(0L)

                totalContractionSec += pureHoldMs / 1000L
                totalRelaxationSec += pureRelaxMs / 1000L
                if (run.interruptionReason.isNullOrBlank()) {
                    uninterruptedCompletedRuns++
                }

                // 1. Тонус и реакция (быстрые волокна 1..4 сек)
                when {
                    cSec <= 2L -> {
                        fastTwitchPoints += 14.0
                        strengthPoints += 4.0
                    }
                    cSec in 3L..5L -> {
                        fastTwitchPoints += 10.0
                        strengthPoints += 8.0
                    }
                    cSec in 6L..14L -> {
                        strengthPoints += 14.0
                        endurancePoints += 8.0
                        fastTwitchPoints += 4.0
                    }
                    else -> {
                        endurancePoints += 15.0
                        strengthPoints += 9.0
                    }
                }

                // 3. Гибкость и релаксация (качество фазы отдыха)
                val relaxRatio = rSec.toDouble() / cSec.toDouble()
                flexibilityPoints += when {
                    relaxRatio >= 1.0 -> 13.5
                    relaxRatio >= 0.5 -> 10.0
                    else -> 7.0
                }
            }
        }

        // Учитываем также выполненные сегодня слоты, если список runs ещё пуст
        dailySlots.filter { it.isCompleted }.forEach { item ->
            val cSec = (item.slot.contractionMs / 1000L).coerceAtLeast(1L)
            val rSec = (item.slot.relaxationMs / 1000L).coerceAtLeast(1L)
            when {
                cSec <= 2L -> fastTwitchPoints += 6.0
                cSec in 3L..12L -> strengthPoints += 6.0
                else -> endurancePoints += 7.0
            }
            if (rSec >= cSec) flexibilityPoints += 6.0 else flexibilityPoints += 4.0
        }

        // Честный расчёт без фиктивных стартовых процентов: 0%, пока нет выполненных сессий
        val hasRealData = totalCompletions > 0 || strengthPoints > 0.0 || endurancePoints > 0.0 || flexibilityPoints > 0.0 || fastTwitchPoints > 0.0
        val streakBonus = (streakDays * 2).coerceAtMost(16)
        val strengthScore = if (!hasRealData) 0 else (streakBonus + strengthPoints.roundToInt()).coerceIn(0, 100)
        val enduranceScore = if (!hasRealData) 0 else (streakBonus + endurancePoints.roundToInt()).coerceIn(0, 100)
        val flexibilityScore = if (!hasRealData) 0 else (streakBonus + flexibilityPoints.roundToInt()).coerceIn(0, 100)
        val toneScore = if (!hasRealData) 0 else (streakBonus + fastTwitchPoints.roundToInt()).coerceIn(0, 100)

        val axes = listOf(
            "Сила" to strengthScore,
            "Выносливость" to enduranceScore,
            "Гибкость" to flexibilityScore,
            "Тонус" to toneScore
        )
        val strongestAxis = if (!hasRealData) "—" else axes.maxByOrNull { it.second }?.first ?: "—"
        val weakestAxis = if (!hasRealData) "Сила" else axes.minByOrNull { it.second }?.first ?: "Сила"
        val avgScore = if (!hasRealData) 0.0 else axes.map { it.second }.average()
        val spreadPenalty = if (!hasRealData) 0 else ((axes.maxOf { it.second } - axes.minOf { it.second }) * 0.2).roundToInt()
        val harmonyIndex = if (!hasRealData) 0 else (avgScore.roundToInt() - spreadPenalty).coerceIn(0, 100)

        val (adviceTitle, adviceBody, presetSlot, presetTitle) = if (!hasRealData) {
            Quadruple(
                "Начните с первой тренировки",
                "После первой завершённой сессии здесь появится честный баланс по 4 направлениям.",
                101,
                "Быстрая (3 мин)"
            )
        } else when (weakestAxis) {
            "Тонус" -> Quadruple(
                "Акцент дня: быстрые импульсы",
                "Добавьте короткую импульсную сессию (1 с сжатие / 1 с отдых), чтобы выровнять тонус.",
                101,
                "Быстрая (3 мин)"
            )
            "Сила" -> Quadruple(
                "Акцент дня: средние удержания",
                "Подойдёт сессия с удержанием 10 с и плавным выдохом без задержки дыхания.",
                102,
                "Силовой контроль (5 мин)"
            )
            "Выносливость" -> Quadruple(
                "Акцент дня: длительные удержания",
                "Добавьте подход на длительное удержание или закройте оставшийся период дня.",
                103,
                "Выносливость (5:50)"
            )
            else -> Quadruple(
                "Акцент дня: полное расслабление",
                "Следите, чтобы на фазе отдыха напряжение полностью уходило на спокойном вдохе.",
                102,
                "Силовой контроль (5 мин)"
            )
        }

        val overviewPureHoldSec = weeklyOverview.totalHoldSecondsAllTime.toLong()
        val overviewPureRelaxSec = (weeklyOverview.totalWorkoutSecondsAllTime - weeklyOverview.totalHoldSecondsAllTime)
            .coerceAtLeast(0)
            .toLong()
        val resolvedContractionSec = maxOf(totalContractionSec, overviewPureHoldSec)
        val resolvedRelaxationSec = maxOf(totalRelaxationSec, overviewPureRelaxSec)

        val balanceMetrics = MuscleBalanceMetrics(
            strengthScore = strengthScore,
            enduranceScore = enduranceScore,
            flexibilityScore = flexibilityScore,
            toneScore = toneScore,
            harmonyIndex = harmonyIndex,
            strongestAxisTitleRu = strongestAxis,
            focusAxisTitleRu = weakestAxis,
            dailyAdviceTitleRu = adviceTitle,
            dailyAdviceBodyRu = adviceBody,
            recommendedExtraPresetSlotIndex = presetSlot,
            recommendedExtraPresetTitleRu = presetTitle,
            totalRelaxationMinutes = (resolvedRelaxationSec / 60L).toInt(),
            totalContractionMinutes = (resolvedContractionSec / 60L).toInt(),
            evaluatedSessionsCount = totalCompletions
        )

        // 2. Мягкая адаптация нагрузки по оценкам сложности
        val ratedList = completions.mapNotNull { WorkoutDifficulty.fromCode(it.optionalDifficulty) }
        val recentRatings = ratedList.takeLast(6)
        val easyCount = ratedList.count { it == WorkoutDifficulty.EASY }
        val normalCount = ratedList.count { it == WorkoutDifficulty.NORMAL }
        val hardCount = ratedList.count { it == WorkoutDifficulty.HARD }

        val recentEasy = recentRatings.count { it == WorkoutDifficulty.EASY }
        val recentHard = recentRatings.count { it == WorkoutDifficulty.HARD }

        val adaptation = when {
            ratedList.isEmpty() -> LoadAdaptationRecommendation(
                status = AdaptationStatus.AWAITING_FEEDBACK,
                badgeRu = "Умная калибровка",
                titleRu = "Адаптация под ваше самочувствие",
                descriptionRu = "После завершения подхода отмечайте «Легко», «Нормально» или «Сложно» — алгоритм подберёт оптимальный акцент без перетренированности.",
                actionLabelRu = "Попробовать «Силовой контроль»",
                targetPresetSlotIndex = 102,
                ratedSessionsCount = 0
            )
            recentHard >= 2 -> LoadAdaptationRecommendation(
                status = AdaptationStatus.GENTLE_RECOVERY,
                badgeRu = "Бережный режим",
                titleRu = "Рекомендуем мягкий тонус и релаксацию",
                descriptionRu = "Последние подходы ощущались тяжело. Сегодня лучше сделать упор на полное расслабление между короткими импульсами без длинных задержек.",
                actionLabelRu = "Запустить лёгкий пресет «Быстрая»",
                targetPresetSlotIndex = 101,
                ratedSessionsCount = ratedList.size,
                easyCount = easyCount,
                normalCount = normalCount,
                hardCount = hardCount
            )
            recentEasy >= 3 -> LoadAdaptationRecommendation(
                status = AdaptationStatus.READY_TO_PROGRESS,
                badgeRu = "Готовность к росту",
                titleRu = "Мышцы легко справляются с базовой нагрузкой",
                descriptionRu = "Вы отметили $recentEasy подходов как «Легко». При желании можно добавить 1 продвинутый подход на глубокую выносливость.",
                actionLabelRu = "Запустить пресет «Выносливость»",
                targetPresetSlotIndex = 103,
                ratedSessionsCount = ratedList.size,
                easyCount = easyCount,
                normalCount = normalCount,
                hardCount = hardCount
            )
            else -> LoadAdaptationRecommendation(
                status = AdaptationStatus.OPTIMAL_RHYTHM,
                badgeRu = "Оптимальная зона",
                titleRu = "Нагрузка идеально сбалансирована",
                descriptionRu = "Ваши оценки показывают здоровый рабочий тонус без перегрузки. Продолжайте текущий ритм «Утро · Обед · Вечер».",
                actionLabelRu = "Дополнительный «Силовой контроль»",
                targetPresetSlotIndex = 102,
                ratedSessionsCount = ratedList.size,
                easyCount = easyCount,
                normalCount = normalCount,
                hardCount = hardCount
            )
        }

        // 3. Этап привычки по реальным дням практики + единый счётчик щитов из WeeklyOverviewState
        val fullDaysCount = maxOf(
            weeklyOverview.perfectDaysInMonth,
            weeklyOverview.days.count { day ->
                day.assignedCount > 0 && day.completedCount >= day.assignedCount
            },
            if (dailySlots.isNotEmpty() && completedSlotsToday == dailySlots.size) 1 else 0
        )
        val activeDaysFromCalendar = weeklyOverview.calendarDaysByDate.values.count { it.completedCount > 0 }
        val activeDaysCount = maxOf(
            activeDaysFromCalendar,
            weeklyOverview.days.count { it.completedCount > 0 },
            streakDays,
            if (completedSlotsToday > 0) 1 else 0
        )
        val stage = habitStages.lastOrNull { activeDaysCount >= it.minDays } ?: habitStages.first()
        val stageProgress = if (stage.level >= habitStages.size) {
            1f
        } else {
            val span = (stage.nextDays - stage.minDays).coerceAtLeast(1)
            ((activeDaysCount - stage.minDays).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

        val mastery = MasteryRankInfo(
            level = stage.level,
            maxLevel = habitStages.size,
            titleRu = stage.titleRu,
            subtitleRu = stage.subtitleRu,
            currentPoints = activeDaysCount,
            nextLevelPoints = stage.nextDays,
            progressFraction = stageProgress,
            goldenDaysCount = fullDaysCount,
            streakShieldCharges = weeklyOverview.availableFreezeShields,
            maxShieldCharges = weeklyOverview.maxFreezeShields.coerceAtLeast(1)
        )

        // 4. 6 честных знаков практики (только реальные метрики, без багованных подстановок)
        val achievements = listOf(
            KegelAchievement(
                id = "ach_full_day",
                titleRu = "Полный день",
                descriptionRu = "Закрыты все периоды дня (Утро, Обед и Вечер).",
                category = AchievementCategory.RHYTHM,
                currentValue = fullDaysCount,
                targetValue = 1,
                unitRu = "дн.",
                isUnlocked = fullDaysCount >= 1,
                badgeSymbol = "",
                tierThresholds = listOf(1, 7, 30)
            ),
            KegelAchievement(
                id = "ach_streak",
                titleRu = "Непрерывная серия",
                descriptionRu = "Регулярная практика без пропусков.",
                category = AchievementCategory.RHYTHM,
                currentValue = streakDays,
                targetValue = 3,
                unitRu = "дн.",
                isUnlocked = streakDays >= 3,
                badgeSymbol = "",
                tierThresholds = listOf(3, 14, 30)
            ),
            KegelAchievement(
                id = "ach_clean_run",
                titleRu = "Чистое выполнение",
                descriptionRu = "Завершённые сессии без прерываний.",
                category = AchievementCategory.MASTERY,
                currentValue = uninterruptedCompletedRuns,
                targetValue = 5,
                unitRu = "сессий",
                isUnlocked = uninterruptedCompletedRuns >= 5,
                badgeSymbol = "",
                tierThresholds = listOf(5, 20, 60)
            ),
            KegelAchievement(
                id = "ach_relax_time",
                titleRu = "Глубина отдыха",
                descriptionRu = "Суммарное время контролируемого расслабления.",
                category = AchievementCategory.TECHNIQUE,
                currentValue = balanceMetrics.totalRelaxationMinutes,
                targetValue = 15,
                unitRu = "мин",
                isUnlocked = balanceMetrics.totalRelaxationMinutes >= 15,
                badgeSymbol = "",
                tierThresholds = listOf(15, 60, 180)
            ),
            KegelAchievement(
                id = "ach_rated_sessions",
                titleRu = "Осознанная нагрузка",
                descriptionRu = "Оценка ощущений после тренировки для калибровки.",
                category = AchievementCategory.TECHNIQUE,
                currentValue = ratedList.size,
                targetValue = 5,
                unitRu = "оценок",
                isUnlocked = ratedList.size >= 5,
                badgeSymbol = "",
                tierThresholds = listOf(5, 15, 40)
            ),
            KegelAchievement(
                id = "ach_custom_protocol",
                titleRu = "Свой протокол",
                descriptionRu = "Программы, собранные в Конструкторе.",
                category = AchievementCategory.MASTERY,
                currentValue = customPrograms.size,
                targetValue = 1,
                unitRu = "прогр.",
                isUnlocked = customPrograms.isNotEmpty(),
                badgeSymbol = "",
                tierThresholds = listOf(1, 3, 5)
            )
        )

        return MuscleBalanceAndMasteryState(
            balance = balanceMetrics,
            adaptation = adaptation,
            mastery = mastery,
            achievements = achievements
        )
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
