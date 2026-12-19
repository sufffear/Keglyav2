package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AdaptationStatus
import com.example.domain.KegelAchievement
import com.example.domain.LoadAdaptationRecommendation
import com.example.domain.MasteryRankInfo
import com.example.domain.MedalTier
import com.example.domain.MuscleBalanceAndMasteryState
import com.example.domain.MuscleBalanceMetrics
import com.example.domain.SignalType
import com.example.ui.theme.LocalVelarisPalette
import com.example.ui.theme.VelarisPalette

/**
 * Компактный виджет 4-осевого Индекса баланса мышц и ранга мастерства для экрана «Главная».
 * Позволяет сразу увидеть состояние 4 качеств (Сила, Выносливость, Гибкость, Тонус)
 * и перейти к подробной аналитике и достижениям в 1 касание.
 */
@Composable
fun CompactMuscleBalanceHomeWidget(
    state: MuscleBalanceAndMasteryState,
    onOpenFullBalance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val balance = state.balance
    val mastery = state.mastery

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.32f), RoundedCornerShape(20.dp))
            .clickable { onOpenFullBalance() }
            .testTag("home_muscle_balance_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(palette.heroGradientStart, palette.heroGradientEnd)
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(palette.primaryAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timeline,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Индекс баланса мышц",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Ступень ${mastery.level}/${mastery.maxLevel} · ${mastery.titleRu}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.primaryAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "Гармония ${balance.harmonyIndex}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 4 компактные плашки: Сила · Выносливость · Гибкость · Тонус
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiniBalanceAxisChip(
                    label = "Сила",
                    score = balance.strengthScore,
                    accent = palette.phaseHoldAccent,
                    modifier = Modifier.weight(1f)
                )
                MiniBalanceAxisChip(
                    label = "Выносл.",
                    score = balance.enduranceScore,
                    accent = palette.primaryAccent,
                    modifier = Modifier.weight(1f)
                )
                MiniBalanceAxisChip(
                    label = "Гибкость",
                    score = balance.flexibilityScore,
                    accent = palette.phaseRelaxAccent,
                    modifier = Modifier.weight(1f)
                )
                MiniBalanceAxisChip(
                    label = "Тонус",
                    score = balance.toneScore,
                    accent = palette.secondaryAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Фокус: ${balance.focusAxisTitleRu} · Наград: ${state.unlockedAchievementsCount}/${state.achievements.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Подробнее →",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primaryAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MiniBalanceAxisChip(
    label: String,
    score: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$score%",
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = accent,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            color = accent,
            trackColor = palette.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
        )
    }
}

/**
 * Полноценный экран «Баланс и Достижения» (заменяющий старую вкладку Шанталь).
 * Содержит:
 * 1) Карточку Ступени Мастерства Контроля (1..10) + заряд «Щита серии»;
 * 2) 4-осевой Индекс баланса мышц (Сила, Выносливость, Гибкость, Тонус) с советом дня и запуском пресета;
 * 3) Мягкую адаптацию нагрузки по оценкам сложности («Легко / Нормально / Сложно»);
 * 4) Коллекцию осмысленных достижений (Ачивок) без перетренированности;
 * 5) Творческий концепт и интерактивный стенд «Умные часы (Wear OS Companion)» с тестом тактильных импульсов.
 */
@Composable
fun VelarisProgressAndMasteryScreen(
    state: MuscleBalanceAndMasteryState,
    isSessionLocked: Boolean,
    currentStreakDays: Int,
    onStartRecommendedPreset: (Int) -> Unit,
    onOpenWorkoutPlan: () -> Unit,
    onPlaySampleTone: (SignalType) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    var achievementFilter by rememberSaveable { mutableStateOf("all") }
    var isWearConceptExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("progress_mastery_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Карточка Ступени Мастерства Контроля (1..10)
        MasteryRankHeroCard(
            mastery = state.mastery,
            harmonyIndex = state.balance.harmonyIndex,
            currentStreakDays = currentStreakDays,
            unlockedAchievementsCount = state.unlockedAchievementsCount,
            totalAchievementsCount = state.achievements.size,
            palette = palette
        )

        // 2. Карточка 4-осевого Индекса баланса мышц (Сила · Выносливость · Гибкость · Тонус)
        FourAxisMuscleBalanceCard(
            balance = state.balance,
            isSessionLocked = isSessionLocked,
            onStartRecommendedPreset = onStartRecommendedPreset,
            palette = palette
        )

        // 3. Карточка «Мягкая адаптация нагрузки»
        SmartLoadAdaptationCard(
            adaptation = state.adaptation,
            isSessionLocked = isSessionLocked,
            onStartPreset = onStartRecommendedPreset,
            onOpenPlan = onOpenWorkoutPlan,
            palette = palette
        )

        // 4. Коллекция Достижений (Ачивки за качество, ритм и технику)
        AchievementsCollectionCard(
            achievements = state.achievements,
            selectedFilter = achievementFilter,
            onSelectFilter = { achievementFilter = it },
            palette = palette
        )

        // 5. Творческий концепт: Перенос на умные часы (Wear OS Wrist Haptic Biofeedback)
        WearOsSmartwatchConceptCard(
            expanded = isWearConceptExpanded,
            onToggleExpand = { isWearConceptExpanded = !isWearConceptExpanded },
            onTestContractionPulse = { onPlaySampleTone(SignalType.CONTRACTION) },
            onTestRelaxationWave = { onPlaySampleTone(SignalType.RELAXATION) },
            palette = palette
        )
    }
}

@Composable
private fun MasteryRankHeroCard(
    mastery: MasteryRankInfo,
    harmonyIndex: Int,
    currentStreakDays: Int,
    unlockedAchievementsCount: Int,
    totalAchievementsCount: Int,
    palette: VelarisPalette
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, palette.primaryAccent.copy(alpha = 0.42f), RoundedCornerShape(22.dp))
            .testTag("mastery_rank_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(palette.heroGradientStart, palette.heroGradientEnd)
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(palette.buttonGradientStart, palette.buttonGradientEnd)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${mastery.level}",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = palette.onPrimaryAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "СТУПЕНЬ МАСТЕРСТВА ${mastery.level} ИЗ ${mastery.maxLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = mastery.titleRu,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = mastery.subtitleRu,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val progressLabel: @Composable () -> Unit = {
                    Text(
                        text = "Прогресс ступени",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                val progressValue: @Composable () -> Unit = {
                    Text(
                        text = if (mastery.level >= mastery.maxLevel && mastery.currentPoints >= mastery.nextLevelPoints) {
                            "${mastery.currentPoints} ед. ритма · МАКСИМУМ ★"
                        } else {
                            "${mastery.currentPoints} / ${mastery.nextLevelPoints} ед. ритма"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (compactWorkoutLayout()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        progressLabel()
                        progressValue()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        progressLabel()
                        progressValue()
                    }
                }
                LinearProgressIndicator(
                    progress = { mastery.progressFraction },
                    color = palette.primaryAccent,
                    trackColor = palette.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            // 3 показателя: Гармония · Золотые дни · Щит серии
            val masteryPills: @Composable (Boolean) -> Unit = { fullWidth ->
                val pillModifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier.weight(1f)
                MasteryStatPill(
                    label = "Индекс гармонии",
                    value = "$harmonyIndex%",
                    accent = palette.primaryAccent,
                    modifier = pillModifier
                )
                MasteryStatPill(
                    label = "Золотые дни",
                    value = "${mastery.goldenDaysCount}",
                    accent = palette.warningAccent,
                    modifier = pillModifier
                )
                MasteryStatPill(
                    label = "Щит серии",
                    value = "${mastery.streakShieldCharges}/${mastery.maxShieldCharges} (Серия $currentStreakDays)",
                    accent = palette.successAccent,
                    modifier = pillModifier
                )
            }
            if (compactWorkoutLayout()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { masteryPills(true) }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) { masteryPills(false) }
            }
        }
    }
}

@Composable
private fun MasteryStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = accent,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FourAxisMuscleBalanceCard(
    balance: MuscleBalanceMetrics,
    isSessionLocked: Boolean,
    onStartRecommendedPreset: (Int) -> Unit,
    palette: VelarisPalette
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.32f), RoundedCornerShape(22.dp))
            .testTag("four_axis_balance_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val axisTitle: @Composable () -> Unit = {
                Column {
                    Text(
                        text = "Индекс баланса мышц (4 оси)",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Сила · Выносливость · Гибкость · Тонус",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
            val leaderBadge: @Composable () -> Unit = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.secondaryAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "Лидер: ${balance.strongestAxisTitleRu}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            if (compactWorkoutLayout()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    axisTitle()
                    leaderBadge()
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) { axisTitle() }
                    Spacer(modifier = Modifier.width(8.dp))
                    leaderBadge()
                }
            }

            MuscleAxisDetailRow(
                title = "1. Сила (Пиковое усилие)",
                subtitle = "Средние удержания 5–14 с и ступенчатая нагрузка",
                score = balance.strengthScore,
                accent = palette.phaseHoldAccent,
                testTag = "axis_strength"
            )
            MuscleAxisDetailRow(
                title = "2. Выносливость (Длительный резерв)",
                subtitle = "Удержания 15–30+ с и закрытие всех периодов дня",
                score = balance.enduranceScore,
                accent = palette.primaryAccent,
                testTag = "axis_endurance"
            )
            MuscleAxisDetailRow(
                title = "3. Гибкость и Релаксация (Защита от зажатости)",
                subtitle = "Полноценное расслабление на вдохе между сжатиями",
                score = balance.flexibilityScore,
                accent = palette.phaseRelaxAccent,
                testTag = "axis_flexibility"
            )
            MuscleAxisDetailRow(
                title = "4. Тонус и Реакция (Быстрые волокна)",
                subtitle = "Короткие импульсные сокращения 1–3 с и скорость отклика",
                score = balance.toneScore,
                accent = palette.secondaryAccent,
                testTag = "axis_tone"
            )

            // Блок «Совет дня» для выравнивания отстающей оси
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
                    .testTag("balance_daily_advice_box")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = balance.dailyAdviceTitleRu,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = balance.dailyAdviceBodyRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Button(
                        onClick = { onStartRecommendedPreset(balance.recommendedExtraPresetSlotIndex) },
                        enabled = !isSessionLocked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent,
                            disabledContainerColor = palette.disabledContainer,
                            disabledContentColor = palette.disabledContent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("btn_start_balance_preset")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Запустить: ${balance.recommendedExtraPresetTitleRu}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MuscleAxisDetailRow(
    title: String,
    subtitle: String,
    score: Int,
    accent: Color,
    testTag: String
) {
    val palette = LocalVelarisPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated.copy(alpha = 0.7f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$score%",
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            color = accent,
            trackColor = palette.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun SmartLoadAdaptationCard(
    adaptation: LoadAdaptationRecommendation,
    isSessionLocked: Boolean,
    onStartPreset: (Int) -> Unit,
    onOpenPlan: () -> Unit,
    palette: VelarisPalette
) {
    val badgeAccent = when (adaptation.status) {
        AdaptationStatus.OPTIMAL_RHYTHM -> palette.successAccent
        AdaptationStatus.READY_TO_PROGRESS -> palette.primaryAccent
        AdaptationStatus.GENTLE_RECOVERY -> palette.warningAccent
        AdaptationStatus.AWAITING_FEEDBACK -> palette.secondaryAccent
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, badgeAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .testTag("smart_load_adaptation_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = badgeAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Мягкая адаптация нагрузки",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = adaptation.badgeRu,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = adaptation.titleRu,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = adaptation.descriptionRu,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            if (adaptation.ratedSessionsCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MasteryStatPill(
                        label = "Легко",
                        value = "${adaptation.easyCount}",
                        accent = palette.successAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MasteryStatPill(
                        label = "Нормально",
                        value = "${adaptation.normalCount}",
                        accent = palette.primaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MasteryStatPill(
                        label = "Сложно",
                        value = "${adaptation.hardCount}",
                        accent = palette.warningAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val actionPresetButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                FilledTonalButton(
                    onClick = { onStartPreset(adaptation.targetPresetSlotIndex) },
                    enabled = !isSessionLocked,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.selectedContainer,
                        contentColor = palette.primaryAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = buttonModifier
                        .heightIn(min = 44.dp)
                        .testTag("btn_adaptation_preset")
                ) {
                    Text(
                        text = adaptation.actionLabelRu,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
            val openPlanButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                OutlinedButton(
                    onClick = onOpenPlan,
                    shape = RoundedCornerShape(12.dp),
                    modifier = buttonModifier
                        .heightIn(min = 44.dp)
                        .testTag("btn_adaptation_open_plan")
                ) {
                    Text(
                        text = "К плану дня",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
            if (compactWorkoutLayout()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    actionPresetButton(Modifier.fillMaxWidth())
                    openPlanButton(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    actionPresetButton(Modifier.weight(1.3f))
                    openPlanButton(Modifier.weight(0.9f))
                }
            }
        }
    }
}

@Composable
private fun AchievementsCollectionCard(
    achievements: List<KegelAchievement>,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    palette: VelarisPalette
) {
    val unlockedCount = achievements.count { it.isUnlocked }
    val filteredList = when (selectedFilter) {
        "unlocked" -> achievements.filter { it.isUnlocked }
        "in_progress" -> achievements.filter { !it.isUnlocked }
        else -> achievements
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.32f), RoundedCornerShape(22.dp))
            .testTag("achievements_collection_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Достижения и Награды",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Открыто $unlockedCount из ${achievements.size} · Без гонки на износ",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // Фильтры: Все | Открытые | В процессе
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceElevated)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AchievementFilterTab(
                    label = "Все (${achievements.size})",
                    selected = selectedFilter == "all",
                    onClick = { onSelectFilter("all") },
                    testTag = "ach_filter_all",
                    modifier = Modifier.weight(1f)
                )
                AchievementFilterTab(
                    label = "Открытые ($unlockedCount)",
                    selected = selectedFilter == "unlocked",
                    onClick = { onSelectFilter("unlocked") },
                    testTag = "ach_filter_unlocked",
                    modifier = Modifier.weight(1f)
                )
                AchievementFilterTab(
                    label = "В работе (${achievements.size - unlockedCount})",
                    selected = selectedFilter == "in_progress",
                    onClick = { onSelectFilter("in_progress") },
                    testTag = "ach_filter_progress",
                    modifier = Modifier.weight(1f)
                )
            }

            if (filteredList.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedFilter == "unlocked") {
                            "Завершите сегодняшние подходы или создайте программу в Конструкторе, чтобы открыть первые значки."
                        } else {
                            "Все достижения этой категории уже открыты!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                filteredList.forEach { ach ->
                    AchievementItemCard(achievement = ach, palette = palette)
                }
            }
        }
    }
}

@Composable
private fun AchievementFilterTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) palette.primaryAccent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.onPrimaryAccent else palette.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AchievementItemCard(
    achievement: KegelAchievement,
    palette: VelarisPalette
) {
    val borderAccent = if (achievement.isUnlocked) palette.successAccent else palette.outline.copy(alpha = 0.28f)
    val bg = if (achievement.isUnlocked) palette.selectedContainer.copy(alpha = 0.55f) else palette.surfaceElevated

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(
                width = if (achievement.isUnlocked) 1.5.dp else 1.dp,
                color = borderAccent,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(12.dp)
            .testTag("achievement_card_${achievement.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (achievement.isUnlocked) palette.successAccent.copy(alpha = 0.20f)
                            else palette.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = achievement.badgeSymbol,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (achievement.isUnlocked) palette.successAccent else palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = achievement.titleRu,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (achievement.isUnlocked) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Открыто",
                                tint = palette.successAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = achievement.category.titleRu,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (achievement.currentTier != MedalTier.LOCKED) palette.successAccent.copy(alpha = 0.18f) else palette.surfaceVariant
            ) {
                Text(
                    text = "${achievement.currentTier.badgeIcon} ${achievement.currentValue}/${achievement.nextTierTarget} ${achievement.unitRu}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (achievement.currentTier != MedalTier.LOCKED) palette.successAccent else palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Text(
            text = achievement.descriptionRu,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        // 4 ступени эволюции медали: Бронза 🥉 → Серебро 🥈 → Золото 🥇 → Легенда 💎
        if (achievement.tierThresholds.size >= 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tiers = listOf(
                    MedalTier.BRONZE to achievement.tierThresholds[0],
                    MedalTier.SILVER to achievement.tierThresholds[1],
                    MedalTier.GOLD to achievement.tierThresholds[2],
                    MedalTier.LEGEND to achievement.tierThresholds[3]
                )
                tiers.forEach { (tier, target) ->
                    val reached = achievement.currentValue >= target || (tier == MedalTier.SILVER && achievement.isUnlocked)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (reached) palette.primaryAccent.copy(alpha = 0.16f) else palette.surface,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${tier.badgeIcon} $target",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (reached) palette.primaryAccent else palette.textSecondary,
                            fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }
        }

        LinearProgressIndicator(
            progress = { achievement.progressFraction },
            color = if (achievement.isUnlocked) palette.successAccent else palette.primaryAccent,
            trackColor = palette.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

/**
 * Творческий концепт и интерактивное превью переноса Velaris на умные часы (Wear OS Companion).
 * Включает:
 * - макет круглого циферблата часов с кольцом фазы и тактильным индикатором;
 * - тест обоих рисунков вибрации («3 восходящих импульса» на Сжатие и «1 плавная волна» на Отдых);
 * - описание автономного режима часов (Wear OS Tile + Wrist Haptic Biofeedback).
 */
@Composable
private fun WearOsSmartwatchConceptCard(
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onTestContractionPulse: () -> Unit,
    onTestRelaxationWave: () -> Unit,
    palette: VelarisPalette
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.32f), RoundedCornerShape(20.dp))
            .testTag("wear_os_concept_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(16.dp)
                    .testTag("wear_os_concept_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(palette.primaryAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Watch,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Концепт для умных часов (Wear OS)",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Тактильный гид на запястье · Нажмите для превью и теста вибрации",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Свернуть" else "Раскрыть",
                    tint = palette.textSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = palette.outline.copy(alpha = 0.25f))

                    // Интерактивный макет круглого экрана часов Wear OS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0A1216))
                                .border(3.dp, palette.primaryAccent.copy(alpha = 0.65f), CircleShape)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 7.dp.toPx()
                                val d = size.minDimension - stroke
                                val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
                                drawArc(
                                    color = Color(0xFF1E2D36),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(d, d),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = palette.phaseHoldAccent,
                                    startAngle = -90f,
                                    sweepAngle = 245f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(d, d),
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "СЖАТЬ ▲",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.phaseHoldAccent,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "08 с",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Выдох · 2/3",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Как работает на часах:",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "• Старт в 1 тап с циферблата (Complication) или плитки (Wear Tile) без телефона в руках.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Text(
                                text = "• Вибромотор на запястье передаёт фазу вслепую: 3 восходящих импульса на сжатии и 1 плавную волну на отдыхе.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    Text(
                        text = "Протестировать тактильный и звуковой рисунок для часов / кармана:",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onTestContractionPulse,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.phaseHoldAccent.copy(alpha = 0.18f),
                                contentColor = palette.phaseHoldAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("btn_test_watch_contraction")
                        ) {
                            Icon(Icons.Default.Vibration, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Сжатие (3 имп. ▲)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        FilledTonalButton(
                            onClick = onTestRelaxationWave,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.phaseRelaxAccent.copy(alpha = 0.18f),
                                contentColor = palette.phaseRelaxAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("btn_test_watch_relaxation")
                        ) {
                            Icon(Icons.Default.Vibration, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Отдых (1 волна ▼)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
