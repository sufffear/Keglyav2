package com.example.domain

import com.example.data.DailySlotWithCompletion
import com.example.data.FreeIntervalTemplateEntity
import com.example.data.WeeklyOverviewState
import com.example.data.WorkoutCompletionEntity
import com.example.data.WorkoutRunEntity
import kotlin.math.roundToInt

/**
 * 4-осевой индекс баланса мышц тазового дна:
 * 1. Сила (Strength) — пиковое усилие и средние удержания (5–14 сек);
 * 2. Выносливость (Endurance) — длительные удержания (15+ сек) и полнота дневных циклов;
 * 3. Гибкость и Релаксация (Flexibility & Release) — качество и достаточность фазы отдыха (защита от гипертонуса);
 * 4. Тонус и Реакция (Tone & Fast-Twitch) — быстрые импульсные сокращения (1–4 сек) и регулярность.
 */
data class MuscleBalanceMetrics(
    val strengthScore: Int = 38,
    val enduranceScore: Int = 34,
    val flexibilityScore: Int = 46,
    val toneScore: Int = 40,
    val harmonyIndex: Int = 40,
    val strongestAxisTitleRu: String = "Гибкость",
    val focusAxisTitleRu: String = "Выносливость",
    val dailyAdviceTitleRu: String = "Фокус дня: Выносливость и плавный контроль",
    val dailyAdviceBodyRu: String = "Добавьте один подход с длительным удержанием или закройте вечерний слот для гармоничного баланса всех 4 качеств.",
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
 * Ступень мастерства контроля (1..10) — здоровая прогрессия без гринда.
 */
data class MasteryRankInfo(
    val level: Int = 1,
    val maxLevel: Int = 10,
    val titleRu: String = "Пробуждение импульса",
    val subtitleRu: String = "Начало осознанного контроля и дыхательного ритма",
    val currentPoints: Int = 0,
    val nextLevelPoints: Int = 100,
    val progressFraction: Float = 0.15f,
    val goldenDaysCount: Int = 0,
    val streakShieldCharges: Int = 1,
    val maxShieldCharges: Int = 2
)

/**
 * Категория коллекционного достижения.
 */
enum class AchievementCategory(val titleRu: String) {
    RHYTHM("Ритм и Дисциплина"),
    TECHNIQUE("Техника и Баланс"),
    MASTERY("Инженерия и Контроль")
}

/**
 * 4-уровневая эволюция медали спортивного достижения (Бронза 🥉 → Серебро 🥈 → Золото 🥇 → Легенда 💎).
 */
enum class MedalTier(
    val level: Int,
    val titleRu: String,
    val badgeIcon: String
) {
    LOCKED(0, "В пути", "🔒"),
    BRONZE(1, "Бронза", "🥉"),
    SILVER(2, "Серебро", "🥈"),
    GOLD(3, "Золото", "🥇"),
    LEGEND(4, "Легенда", "💎")
}

/**
 * Коллекционное достижение (Ачивка) за регулярность, баланс и правильную технику
 * с 4 уровнями эволюции медали.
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
        maxOf(1, targetValue / 2),
        targetValue,
        maxOf(targetValue + 1, targetValue * 2),
        maxOf(targetValue + 2, targetValue * 4)
    )
) {
    val currentTier: MedalTier
        get() {
            val t = tierThresholds
            if (t.size < 4) return if (isUnlocked) MedalTier.GOLD else MedalTier.LOCKED
            return when {
                currentValue >= t[3] -> MedalTier.LEGEND
                currentValue >= t[2] -> MedalTier.GOLD
                currentValue >= t[1] || isUnlocked -> MedalTier.SILVER
                currentValue >= t[0] -> MedalTier.BRONZE
                else -> MedalTier.LOCKED
            }
        }

    val nextTier: MedalTier?
        get() = when (currentTier) {
            MedalTier.LOCKED -> MedalTier.BRONZE
            MedalTier.BRONZE -> MedalTier.SILVER
            MedalTier.SILVER -> MedalTier.GOLD
            MedalTier.GOLD -> MedalTier.LEGEND
            MedalTier.LEGEND -> null
        }

    val nextTierTarget: Int
        get() {
            val t = tierThresholds
            if (t.size < 4) return targetValue
            return when (currentTier) {
                MedalTier.LOCKED -> t[0]
                MedalTier.BRONZE -> t[1]
                MedalTier.SILVER -> t[2]
                MedalTier.GOLD -> t[3]
                MedalTier.LEGEND -> t[3]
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

    private val rankTitles = listOf(
        1 to ("Пробуждение импульса" to "Формирование базовой связи дыхания и мышечного отклика"),
        2 to ("Чистый ритм" to "Уверенное разделение фаз сжатия и глубокого расслабления"),
        3 to ("Архитектор тонуса" to "Стабильная работа быстрых и медленных волокон"),
        4 to ("Хранитель равновесия" to "Регулярность по периодам дня без зажатости"),
        5 to ("Мастер баланса" to "Гармоничное развитие силы, выносливости и гибкости"),
        6 to ("Слепой навигатор" to "Безупречная техника по звуку и тактильному биофидбэку"),
        7 to ("Атлетический резерв" to "Высокая устойчивость к длительным интервальным сессиям"),
        8 to ("Стальной контроль" to "Глубокое удержание и мгновенная релаксация по команде"),
        9 to ("Синхронность стихий" to "Все четыре оси баланса работают как единый механизм"),
        10 to ("Абсолютная гармония" to "Вершина осознанного контроля и здоровья тазового дна")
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

        // Базовый здоровый стартовый профиль (чтобы шкалы с первого дня выглядели информативно и живо)
        val streakBonus = (streakDays * 3).coerceAtMost(24)
        val strengthScore = (32 + streakBonus + strengthPoints.roundToInt()).coerceIn(24, 100)
        val enduranceScore = (28 + streakBonus + endurancePoints.roundToInt()).coerceIn(22, 100)
        val flexibilityScore = (38 + streakBonus + flexibilityPoints.roundToInt()).coerceIn(28, 100)
        val toneScore = (34 + streakBonus + fastTwitchPoints.roundToInt()).coerceIn(25, 100)

        val axes = listOf(
            "Сила" to strengthScore,
            "Выносливость" to enduranceScore,
            "Гибкость" to flexibilityScore,
            "Тонус" to toneScore
        )
        val strongestAxis = axes.maxByOrNull { it.second }?.first ?: "Гибкость"
        val weakestAxis = axes.minByOrNull { it.second }?.first ?: "Выносливость"
        val avgScore = axes.map { it.second }.average()
        val spreadPenalty = ((axes.maxOf { it.second } - axes.minOf { it.second }) * 0.22).roundToInt()
        val harmonyIndex = (avgScore.roundToInt() - spreadPenalty).coerceIn(25, 100)

        val (adviceTitle, adviceBody, presetSlot, presetTitle) = when (weakestAxis) {
            "Тонус" -> Quadruple(
                "Совет дня: Быстрый нейромышечный отклик",
                "Чтобы подтянуть ось «Тонус», выполните короткую импульсную сессию с быстрыми сжатиями (1 сек сжатие / 1 сек отдых).",
                101,
                "Пресет «Быстрая» (3 мин)"
            )
            "Сила" -> Quadruple(
                "Совет дня: Укрепление пиковой силы",
                "Для роста оси «Сила» отлично подойдёт средняя фаза удержания 10 сек с акцентом на плавный выдох без задержки дыхания.",
                102,
                "Пресет «Силовой контроль» (5 мин)"
            )
            "Выносливость" -> Quadruple(
                "Совет дня: Глубокая выносливость",
                "Ось «Выносливость» немного отстаёт от остальных. Добавьте подход на длительное удержание или закройте все 3 периода дня.",
                103,
                "Пресет «Выносливость» (5:50)"
            )
            else -> Quadruple(
                "Совет дня: Полноценная релаксация и гибкость",
                "Для высокой гибкости мышц тазового дна следите, чтобы на фазе отдыха мышцы полностью отпускали напряжение на глубоком вдохе.",
                102,
                "Пресет «Силовой контроль» (5 мин)"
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

        // 3. Ранг мастерства и Золотые дни
        val goldenDaysCount = maxOf(
            weeklyOverview.perfectDaysInMonth,
            weeklyOverview.days.count { day ->
                day.assignedCount > 0 && day.completedCount >= day.assignedCount
            }
        )
        val customConfiguredCount = customPrograms.size + freeTemplates.count { it.isConfigured }
        val totalMasteryPoints = (totalCompletions * 18) + (streakDays * 25) + (goldenDaysCount * 30) + (harmonyIndex / 2)
        val rawLevel = ((totalMasteryPoints / 90) + 1).coerceIn(1, 10)
        val (rankTitle, rankSubtitle) = rankTitles.firstOrNull { it.first == rawLevel }?.second
            ?: ("Пробуждение импульса" to "Начало осознанного контроля")
        val levelFloor = (rawLevel - 1) * 90
        val levelCeil = rawLevel * 90
        val levelProgress = if (rawLevel >= 10) {
            1f
        } else {
            ((totalMasteryPoints - levelFloor).toFloat() / (levelCeil - levelFloor).toFloat()).coerceIn(0.08f, 1f)
        }
        val shieldCharges = (1 + (streakDays / 7)).coerceIn(1, 2)

        val mastery = MasteryRankInfo(
            level = rawLevel,
            maxLevel = 10,
            titleRu = rankTitle,
            subtitleRu = rankSubtitle,
            currentPoints = totalMasteryPoints,
            nextLevelPoints = levelCeil,
            progressFraction = levelProgress,
            goldenDaysCount = goldenDaysCount,
            streakShieldCharges = shieldCharges,
            maxShieldCharges = 2
        )

        // 4. Коллекция из 8 осмысленных достижений (Ачивок)
        val minAxisScore = minOf(strengthScore, enduranceScore, flexibilityScore, toneScore)
        val cleanSessions = maxOf(uninterruptedCompletedRuns, totalCompletions)

        val achievements = listOf(
            KegelAchievement(
                id = "ach_triad_rhythm",
                titleRu = "Триада Ритма",
                descriptionRu = "Закрыть все периоды дня (Утро, Обед и Вечер) и получить «Золотой день»",
                category = AchievementCategory.RHYTHM,
                currentValue = goldenDaysCount,
                targetValue = 3,
                unitRu = "дн.",
                isUnlocked = goldenDaysCount >= 3 || (dailySlots.isNotEmpty() && completedSlotsToday == dailySlots.size),
                badgeSymbol = "☀"
            ),
            KegelAchievement(
                id = "ach_blind_navigator",
                titleRu = "Слепой Навигатор",
                descriptionRu = "Выполнить тренировки по звуковым и тактильным сигналам, не глядя на экран",
                category = AchievementCategory.TECHNIQUE,
                currentValue = totalCompletions,
                targetValue = 10,
                unitRu = "сессий",
                isUnlocked = totalCompletions >= 10,
                badgeSymbol = "🎧"
            ),
            KegelAchievement(
                id = "ach_four_elements",
                titleRu = "Гармония Четырёх Стихий",
                descriptionRu = "Довести все 4 оси баланса (Сила, Выносливость, Гибкость, Тонус) до уровня 60%+",
                category = AchievementCategory.TECHNIQUE,
                currentValue = minAxisScore,
                targetValue = 60,
                unitRu = "% мин.",
                isUnlocked = minAxisScore >= 60,
                badgeSymbol = "❖",
                tierThresholds = listOf(40, 60, 80, 95)
            ),
            KegelAchievement(
                id = "ach_relaxation_master",
                titleRu = "Мастер Релаксации",
                descriptionRu = "Набрать 30 минут чистого контролируемого расслабления между сжатиями",
                category = AchievementCategory.TECHNIQUE,
                currentValue = balanceMetrics.totalRelaxationMinutes,
                targetValue = 30,
                unitRu = "мин",
                isUnlocked = balanceMetrics.totalRelaxationMinutes >= 30,
                badgeSymbol = "🌊"
            ),
            KegelAchievement(
                id = "ach_iron_streak",
                titleRu = "Железная Дисциплина",
                descriptionRu = "Поддерживать непрерывную серию регулярных тренировок 7 дней подряд",
                category = AchievementCategory.RHYTHM,
                currentValue = streakDays,
                targetValue = 7,
                unitRu = "дн.",
                isUnlocked = streakDays >= 7,
                badgeSymbol = "🔥"
            ),
            KegelAchievement(
                id = "ach_metronome_precision",
                titleRu = "Точность Метронома",
                descriptionRu = "Завершить 5 подходов подряд на одном дыхании без ручных пауз и сбоев",
                category = AchievementCategory.MASTERY,
                currentValue = cleanSessions,
                targetValue = 5,
                unitRu = "сессий",
                isUnlocked = cleanSessions >= 5,
                badgeSymbol = "⏱"
            ),
            KegelAchievement(
                id = "ach_protocol_engineer",
                titleRu = "Инженер Протоколов",
                descriptionRu = "Создать собственную программу в Конструкторе или настроить личный интервал",
                category = AchievementCategory.MASTERY,
                currentValue = customPrograms.size,
                targetValue = 1,
                unitRu = "прогр.",
                isUnlocked = customPrograms.isNotEmpty() || customConfiguredCount > 3,
                badgeSymbol = "⚙"
            ),
            KegelAchievement(
                id = "ach_sensory_feedback",
                titleRu = "Осознанный Контроль",
                descriptionRu = "Оценить ощущения («Легко / Нормально / Сложно») после 5 тренировок для калибровки",
                category = AchievementCategory.MASTERY,
                currentValue = ratedList.size,
                targetValue = 5,
                unitRu = "оценок",
                isUnlocked = ratedList.size >= 5,
                badgeSymbol = "✓"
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
