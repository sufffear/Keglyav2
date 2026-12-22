package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StreakMilestoneInfo
import com.example.data.WeeklyDaySummary
import com.example.data.WeeklyOverviewState
import com.example.ui.theme.LocalVelarisPalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Переработанный блок статистики Velaris для Samsung S25 Ultra:
 * - Крупная, спокойная типографика без визуального шума и лишних рамок;
 * - Единый календарь с переключением месяцев (без переключателя «Неделя / Тепловая карта»);
 * - Каждая ячейка объединяет дату, интенсивность активности и число сессий без сложной легенды;
 * - По нажатию на день показывается краткий итог: обязательная программа, дополнительные занятия и время тренировки;
 * - Подробный список сессий вынесен ниже в раскрываемую историю занятий.
 */
@Composable
fun WeeklyOverviewCard(
    overview: WeeklyOverviewState,
    isWorkoutActiveOrPaused: Boolean = false,
    onSelectDay: (String) -> Unit,
    onToggleFreezeDate: (String) -> Unit = {},
    onStartStreakRescueBlitz: () -> Unit = {},
    celebratedMilestone: StreakMilestoneInfo? = null,
    onTriggerMilestoneSalute: (StreakMilestoneInfo) -> Unit = {},
    onDismissMilestoneSalute: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    var isHistoryExpanded by rememberSaveable { mutableStateOf(false) }
    var inspectedMilestoneDays by rememberSaveable { mutableStateOf<Int?>(null) }

    val todayDateStr = remember(overview.days) {
        overview.days.lastOrNull()?.localDate ?: LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    }
    val todayDate = remember(todayDateStr) {
        runCatching { LocalDate.parse(todayDateStr) }.getOrElse { LocalDate.now() }
    }
    val displayedYearMonth = remember(todayDate, monthOffset) {
        YearMonth.from(todayDate).plusMonths(monthOffset.toLong())
    }

    val selectedSummary: WeeklyDaySummary? = remember(overview, todayDateStr) {
        overview.selectedDaySummary ?: overview.days.lastOrNull()
    }

    val activeSaluteMilestone: StreakMilestoneInfo? = celebratedMilestone
        ?: overview.milestones.firstOrNull { it.targetDays == inspectedMilestoneDays }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            .testTag("weekly_overview_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Спокойная шапка статистики + Серия и Заморозка
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surfaceElevated.copy(alpha = 0.60f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("streak_motivation_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val statsBlock: @Composable () -> Unit = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Статистика и ритм",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Серия ${overview.currentStreakDays} дн.",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.testTag("streak_current_days_text")
                                )
                                Text(
                                    text = buildString {
                                        append(overview.rankTitleRu)
                                        if (overview.bestStreakDays > 0) {
                                            append(" · Рекорд ${overview.bestStreakDays} дн.")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        val freezeBadge: @Composable () -> Unit = {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = palette.secondaryAccent.copy(alpha = 0.12f),
                                modifier = Modifier.testTag("streak_freeze_shields_badge")
                            ) {
                                Text(
                                    text = "Щит ${overview.availableFreezeShields}/${overview.maxFreezeShields}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = palette.secondaryAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (compactWorkoutLayout()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                statsBlock()
                                freezeBadge()
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) { statsBlock() }
                                Spacer(modifier = Modifier.width(12.dp))
                                freezeBadge()
                            }
                        }
                    }

                    // 3 крупные спокойные плитки ключевых показателей без лишних рамок
                    val kpiTiles: @Composable (Boolean) -> Unit = { fullWidth ->
                        val tileModifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier.weight(1f)
                        StatKpiTile(
                            valueText = overview.totalRealCompletionsInWeek.toString(),
                            labelText = "За 7 дней",
                            accentColor = palette.primaryAccent,
                            modifier = tileModifier
                        )
                        StatKpiTile(
                            valueText = formatHoldDurationCompactRu(
                                if (overview.totalHoldSecondsInWeek > 0) overview.totalHoldSecondsInWeek else overview.totalHoldSecondsAllTime
                            ),
                            labelText = "Чистое сжатие",
                            accentColor = palette.secondaryAccent,
                            modifier = tileModifier
                        )
                        StatKpiTile(
                            valueText = overview.totalRealCompletionsAllTime.toString(),
                            labelText = "Всего сессий",
                            accentColor = palette.successAccent,
                            modifier = tileModifier
                        )
                    }
                    if (compactWorkoutLayout()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            kpiTiles(true)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            kpiTiles(false)
                        }
                    }

                    // Прогресс до следующего рубежа и компактная строка жетонов
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("streak_milestone_progress_row")
                    ) {
                        val remainingToMilestone = (overview.nextMilestoneDays - overview.currentStreakDays).coerceAtLeast(1)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Цель: «${overview.nextMilestoneTitleRu}» (${overview.nextMilestoneDays} дн.)",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ещё $remainingToMilestone дн.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.surface)
                        ) {
                            val barFill = overview.milestoneProgressFraction.coerceIn(0.06f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(barFill)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(palette.primaryAccent, palette.successAccent)
                                        )
                                    )
                            )
                        }

                        if (overview.milestones.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("milestone_tokens_showcase_section")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("milestone_tokens_showcase_row"),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    overview.milestones.forEach { badge ->
                                        val isInspected = activeSaluteMilestone?.targetDays == badge.targetDays
                                        val tokenBg = when {
                                            isInspected -> palette.selectedContainer
                                            badge.isUnlocked -> palette.successAccent.copy(alpha = 0.14f)
                                            badge.isCurrentTarget -> palette.primaryAccent.copy(alpha = 0.10f)
                                            else -> Color.Transparent
                                        }
                                        val labelColor = when {
                                            badge.isUnlocked -> palette.successAccent
                                            badge.isCurrentTarget -> palette.primaryAccent
                                            else -> palette.textSecondary
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(tokenBg)
                                                .clickable {
                                                    inspectedMilestoneDays = badge.targetDays
                                                    onTriggerMilestoneSalute(badge)
                                                }
                                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                                .testTag("milestone_token_${badge.targetDays}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "${badge.targetDays}",
                                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                                color = labelColor,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = if (badge.isUnlocked) "✓" else "дн.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = labelColor.copy(alpha = if (badge.isUnlocked) 1f else 0.72f),
                                                fontWeight = if (badge.isUnlocked) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Детали выбранного жетона (по клику)
                    if (activeSaluteMilestone != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("milestone_salute_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${activeSaluteMilestone.titleRu} · ${activeSaluteMilestone.targetDays} дн.",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (activeSaluteMilestone.isUnlocked) "Открыт ✓" else "Впереди",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (activeSaluteMilestone.isUnlocked) palette.successAccent else palette.primaryAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (activeSaluteMilestone.descriptionRu.isNotBlank()) {
                                    Text(
                                        text = activeSaluteMilestone.descriptionRu,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onTriggerMilestoneSalute(activeSaluteMilestone) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = 42.dp)
                                            .testTag("btn_play_milestone_salute")
                                    ) {
                                        Text(
                                            text = "Отметить веху",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.primaryAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            inspectedMilestoneDays = null
                                            onDismissMilestoneSalute()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .testTag("btn_close_milestone_salute")
                                    ) {
                                        Text(
                                            text = "Скрыть",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Спокойный блок задачи дня и быстрого 60-сек блица
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_motivation_quest_box")
                    ) {
                        val questTitle: @Composable () -> Unit = {
                            Text(
                                text = overview.dailyQuestTitleRu,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("daily_quest_title")
                            )
                        }
                        val questDelta: @Composable () -> Unit = {
                            Text(
                                text = overview.weekDeltaBadgeTextRu,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.secondaryAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("week_delta_badge")
                            )
                        }
                        if (compactWorkoutLayout()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("week_vs_prev_week_banner"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                questTitle()
                                questDelta()
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("week_vs_prev_week_banner"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) { questTitle() }
                                Spacer(modifier = Modifier.width(8.dp))
                                questDelta()
                            }
                        }

                        if (!isWorkoutActiveOrPaused) {
                            val isUrgentRescue = !overview.isTodayActiveInStreak
                            if (isUrgentRescue) {
                                Button(
                                    onClick = onStartStreakRescueBlitz,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = palette.onPrimaryAccent
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .testTag("btn_streak_rescue_blitz")
                                ) {
                                    Text(
                                        text = "Блиц-спасение серии · 60 сек",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                androidx.compose.material3.TextButton(
                                    onClick = onStartStreakRescueBlitz,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 40.dp)
                                        .testTag("btn_streak_rescue_blitz")
                                ) {
                                    Text(
                                        text = "Быстрый блиц-подход · 60 сек",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.primaryAccent,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!overview.hasAnyRealData) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceElevated.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_overview_empty_state")
                ) {
                    Text(
                        text = "Завершите первую тренировку — в календаре появятся выполненные сессии и время занятий.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // 2. Единый календарь с переключением месяцев (без переключателя «Неделя / Тепловая карта» и без сложной легенды)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceElevated.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("monthly_calendar_section")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Шапка календаря с крупными кнопками переключения месяцев (Samsung S25 Ultra: 44dp+ зоны касания)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("monthly_calendar_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surface,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    monthOffset = (monthOffset - 1).coerceAtLeast(-11)
                                }
                                .testTag("btn_calendar_prev_month")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "‹",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = monthOffset != 0) { monthOffset = 0 }
                        ) {
                            Text(
                                text = monthFullTitleRu(displayedYearMonth.monthValue, displayedYearMonth.year),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("monthly_calendar_title")
                            )
                            Text(
                                text = if (monthOffset == 0) {
                                    "Нажмите на день для итогов"
                                } else {
                                    "Нажмите, чтобы вернуться к текущему месяцу"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (monthOffset == 0) palette.textSecondary else palette.primaryAccent,
                                textAlign = TextAlign.Center
                            )
                        }

                        val canGoNext = monthOffset < 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (canGoNext) palette.surface else palette.surface.copy(alpha = 0.45f),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = canGoNext) {
                                    if (monthOffset < 0) monthOffset += 1
                                }
                                .testTag("btn_calendar_next_month")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "›",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (canGoNext) palette.textPrimary else palette.disabledContent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Сводная строка месяца + Переключатель 3 слоёв интерактивного Хитмапа
                    var heatmapLayerMode by rememberSaveable { mutableStateOf("STAGES") }
                    val summaryItems = listOf(
                        Triple("Активных: ${overview.activeDaysInMonth} дн.", palette.textPrimary, 1.1f),
                        Triple("★ Золотых: ${overview.perfectDaysInMonth}", palette.warningAccent, 1f),
                        Triple("Сжатие: ${formatHoldDurationCompactRu(overview.totalHoldSecondsInWeek)}", palette.primaryAccent, 1.1f)
                    )
                    if (compactWorkoutLayout()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface.copy(alpha = 0.85f))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("monthly_summary_metrics_strip"),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            summaryItems.forEach { (text, color, _) ->
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface.copy(alpha = 0.85f))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("monthly_summary_metrics_strip"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            summaryItems.forEach { (text, color, weight) ->
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(weight)
                                )
                            }
                        }
                    }

                    val heatmapModes = listOf(
                        "STAGES" to "Этапы",
                        "SECONDS" to "Секунды",
                        "INTENSITY" to "Интенс."
                    )
                    val heatmapModeItem: @Composable (Pair<String, String>, Modifier) -> Unit = { (modeKey, modeLabel), itemModifier ->
                        val isModeSelected = heatmapLayerMode == modeKey
                        Box(
                            modifier = itemModifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isModeSelected) palette.primaryAccent else Color.Transparent)
                                .clickable { heatmapLayerMode = modeKey }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                .testTag("heatmap_mode_$modeKey"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = modeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isModeSelected) palette.onPrimaryAccent else palette.textSecondary,
                                fontWeight = if (isModeSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    if (compactWorkoutLayout()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface)
                                .padding(4.dp)
                                .testTag("heatmap_layer_mode_row"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            heatmapModes.forEach { heatmapModeItem(it, Modifier.fillMaxWidth()) }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface)
                                .padding(4.dp)
                                .testTag("heatmap_layer_mode_row"),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            heatmapModes.forEach { heatmapModeItem(it, Modifier.weight(1f)) }
                        }
                    }

                    val compactCalendar = compactWorkoutLayout()
                    val calendarSpacing = if (compactCalendar) 2.dp else 6.dp
                    // Дни недели (Пн .. Вс)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(calendarSpacing)
                    ) {
                        listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { dayName ->
                            Text(
                                text = dayName,
                                style = if (compactCalendar) {
                                    MaterialTheme.typography.labelSmall
                                } else {
                                    MaterialTheme.typography.labelMedium
                                },
                                color = palette.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Сетка дней выбранного месяца (объединяет дату, интенсивность и количество сессий)
                    val firstDayOfMonth = remember(displayedYearMonth) { displayedYearMonth.atDay(1) }
                    val daysInMonth = remember(displayedYearMonth) { displayedYearMonth.lengthOfMonth() }
                    val leadingEmptyCells = remember(firstDayOfMonth) { firstDayOfMonth.dayOfWeek.value - 1 }
                    val totalCells = remember(leadingEmptyCells, daysInMonth) {
                        val raw = leadingEmptyCells + daysInMonth
                        val rem = raw % 7
                        if (rem == 0) raw else raw + (7 - rem)
                    }
                    val weeksCount = totalCells / 7

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stability_heatmap_grid"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (weekIdx in 0 until weeksCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(calendarSpacing)
                            ) {
                                for (dayOfWeekIdx in 0 until 7) {
                                    val cellIndex = weekIdx * 7 + dayOfWeekIdx
                                    val dayNumber = cellIndex - leadingEmptyCells + 1
                                    if (dayNumber !in 1..daysInMonth) {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(if (compactCalendar) 68.dp else 54.dp)
                                        )
                                    } else {
                                        val cellDate = displayedYearMonth.atDay(dayNumber)
                                        val cellDateKey = cellDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                        val dayData = overview.calendarDaysByDate[cellDateKey]
                                            ?: overview.heatmapDays.firstOrNull { it.localDate == cellDateKey }
                                            ?: WeeklyDaySummary(
                                                localDate = cellDateKey,
                                                shortLabelRu = dayOfWeekShortLabelRu(cellDate.dayOfWeek.value),
                                                dayOfMonthLabel = dayNumber.toString(),
                                                monthShortRu = monthGenitiveShortRu(cellDate.monthValue),
                                                isToday = cellDateKey == todayDateStr,
                                                completedCount = 0,
                                                assignedCount = 9,
                                                plannedCompletedCount = 0,
                                                freeCompletedCount = 0,
                                                completedTitlesRu = emptyList()
                                            )

                                        val isSelected = dayData.localDate == selectedSummary?.localDate
                                        val hasSessions = dayData.completedCount > 0

                                        val cellBg = when {
                                            dayData.intensityLevel >= 3 -> palette.successAccent.copy(alpha = 0.24f)
                                            dayData.intensityLevel == 2 -> palette.primaryAccent.copy(alpha = 0.17f)
                                            dayData.intensityLevel == 1 -> palette.primaryAccent.copy(alpha = 0.10f)
                                            dayData.isFrozen -> palette.secondaryAccent.copy(alpha = 0.14f)
                                            isSelected -> palette.selectedContainer.copy(alpha = 0.55f)
                                            else -> palette.surface.copy(alpha = 0.88f)
                                        }

                                        val isGoldenDay = dayData.closedPeriodsCount >= 3 ||
                                            (dayData.assignedCount > 0 && dayData.plannedCompletedCount >= dayData.assignedCount)

                                        val borderMod = when {
                                            isSelected -> Modifier.border(
                                                width = 2.dp,
                                                color = palette.selectedBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            isGoldenDay -> Modifier.border(
                                                width = 1.5.dp,
                                                color = palette.warningAccent.copy(alpha = 0.85f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            dayData.isToday -> Modifier.border(
                                                width = 1.5.dp,
                                                color = palette.primaryAccent.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            else -> Modifier
                                        }

                                        val sessionLabel = when {
                                            dayData.isFrozen && !hasSessions -> "❄️"
                                            heatmapLayerMode == "SECONDS" && dayData.holdSecondsTotal > 0 -> "${dayData.holdSecondsTotal}с"
                                            heatmapLayerMode == "SECONDS" && hasSessions -> "${dayData.completedCount}с"
                                            isGoldenDay -> "★ ${dayData.completedCount}"
                                            hasSessions -> "${dayData.completedCount}"
                                            else -> ""
                                        }

                                        val sessionLabelColor = when {
                                            isGoldenDay -> palette.warningAccent
                                            dayData.intensityLevel >= 3 -> palette.successAccent
                                            hasSessions -> palette.primaryAccent
                                            dayData.isFrozen -> palette.secondaryAccent
                                            else -> Color.Transparent
                                        }

                                        val barFraction = when {
                                            dayData.intensityLevel >= 3 -> 1f
                                            dayData.intensityLevel == 2 -> 0.66f
                                            dayData.intensityLevel == 1 -> 0.36f
                                            dayData.isFrozen -> 0.5f
                                            else -> 0f
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(if (compactCalendar) 68.dp else 54.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(cellBg)
                                                .then(borderMod)
                                                .clickable { onSelectDay(dayData.localDate) }
                                                .padding(vertical = 5.dp, horizontal = if (compactCalendar) 1.dp else 3.dp)
                                                .semantics {
                                                    contentDescription = "${dayData.shortLabelRu} ${dayData.dayOfMonthLabel}: сессий ${dayData.completedCount}"
                                                }
                                                .testTag("heatmap_day_${dayData.localDate}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = dayData.dayOfMonthLabel,
                                                style = if (compactCalendar) {
                                                    MaterialTheme.typography.labelMedium
                                                } else {
                                                    MaterialTheme.typography.bodyMedium
                                                },
                                                color = if (isSelected) palette.primaryAccent else palette.textPrimary,
                                                fontWeight = if (isSelected || dayData.isToday || hasSessions) FontWeight.ExtraBold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false
                                            )

                                            if (sessionLabel.isNotEmpty()) {
                                                Text(
                                                    text = sessionLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = sessionLabelColor,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.height(12.dp))
                                            }

                                            if (heatmapLayerMode == "STAGES") {
                                                // 3 мини-индикатора периодов дня: Утро · Обед · Вечер
                                                val filledStages = when {
                                                    dayData.closedPeriodsCount > 0 -> dayData.closedPeriodsCount.coerceIn(0, 3)
                                                    dayData.completedCount >= 3 -> 3
                                                    else -> dayData.completedCount.coerceIn(0, 3)
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(0.82f),
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    for (stageIdx in 1..3) {
                                                        val stageActive = stageIdx <= filledStages
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(3.dp)
                                                                .clip(RoundedCornerShape(999.dp))
                                                                .background(
                                                                    when {
                                                                        isGoldenDay && stageActive -> palette.warningAccent
                                                                        stageActive -> palette.successAccent
                                                                        dayData.isFrozen -> palette.secondaryAccent.copy(alpha = 0.55f)
                                                                        else -> palette.outline.copy(alpha = 0.18f)
                                                                    }
                                                                )
                                                        )
                                                    }
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(0.76f)
                                                        .height(3.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(
                                                            if (barFraction > 0f) {
                                                                palette.outline.copy(alpha = 0.18f)
                                                            } else {
                                                                Color.Transparent
                                                            }
                                                        )
                                                ) {
                                                    if (barFraction > 0f) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(barFraction)
                                                                .height(3.dp)
                                                                .clip(RoundedCornerShape(999.dp))
                                                                .background(
                                                                    when {
                                                                        dayData.intensityLevel >= 3 -> palette.successAccent
                                                                        dayData.isFrozen -> palette.secondaryAccent
                                                                        else -> palette.primaryAccent
                                                                    }
                                                                )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Краткий итог выбранного дня (Обязательная программа, Дополнительные занятия, Время тренировки)
            if (selectedSummary != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surfaceElevated.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_selected_day_details")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val dateSuffix = if (selectedSummary.monthShortRu.isNotBlank()) {
                            "${selectedSummary.dayOfMonthLabel} ${selectedSummary.monthShortRu}"
                        } else {
                            selectedSummary.dayOfMonthLabel
                        }
                        val dayHeader = if (selectedSummary.isToday) {
                            "Сегодня · ${selectedSummary.shortLabelRu}, $dateSuffix"
                        } else {
                            "${selectedSummary.shortLabelRu}, $dateSuffix"
                        }

                        val statusColor = when {
                            selectedSummary.completedCount > 0 -> palette.successAccent
                            selectedSummary.isFrozen -> palette.secondaryAccent
                            else -> palette.textSecondary
                        }
                        val dayHeaderText: @Composable () -> Unit = {
                            Text(
                                text = dayHeader,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val dayStatusText: @Composable () -> Unit = {
                            Text(
                                text = when {
                                    selectedSummary.completedCount > 0 -> "Сессий: ${selectedSummary.completedCount}"
                                    selectedSummary.isFrozen -> "❄️ Защищён"
                                    else -> "Без занятий"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (compactWorkoutLayout()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                dayHeaderText()
                                dayStatusText()
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) { dayHeaderText() }
                                Spacer(modifier = Modifier.width(8.dp))
                                dayStatusText()
                            }
                        }

                        val totalDurationSec = if (selectedSummary.totalWorkoutSeconds > 0) {
                            selectedSummary.totalWorkoutSeconds
                        } else {
                            selectedSummary.holdSecondsTotal
                        }

                        // 3 крупных блока краткого итога дня
                        val dayMetricBlocks: @Composable (Boolean) -> Unit = { fullWidth ->
                            val blockModifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier.weight(1f)
                            DaySummaryMetricBlock(
                                label = "План",
                                value = "${selectedSummary.plannedCompletedCount} из ${selectedSummary.assignedCount}",
                                subtext = when {
                                    selectedSummary.plannedCompletedCount >= selectedSummary.assignedCount && selectedSummary.assignedCount > 0 -> "Закрыт ✓"
                                    selectedSummary.closedPeriodsCount > 0 -> "Этапы: ${selectedSummary.closedPeriodsCount}/3"
                                    selectedSummary.plannedCompletedCount > 0 -> "В процессе"
                                    else -> "Не начата"
                                },
                                accentColor = if (selectedSummary.plannedCompletedCount > 0) palette.successAccent else palette.textSecondary,
                                modifier = blockModifier
                            )
                            DaySummaryMetricBlock(
                                label = "Доп.",
                                value = if (selectedSummary.freeCompletedCount > 0) "+${selectedSummary.freeCompletedCount}" else "0",
                                subtext = if (selectedSummary.freeCompletedCount > 0) "Своб." else "Нет",
                                accentColor = if (selectedSummary.freeCompletedCount > 0) palette.primaryAccent else palette.textSecondary,
                                modifier = blockModifier
                            )
                            DaySummaryMetricBlock(
                                label = "Сжатие",
                                value = formatHoldDurationCompactRu(selectedSummary.holdSecondsTotal),
                                subtext = if (totalDurationSec > 0) {
                                    "Всего ${formatHoldDurationCompactRu(totalDurationSec)}"
                                } else {
                                    "0 с"
                                },
                                accentColor = if (selectedSummary.holdSecondsTotal > 0) palette.secondaryAccent else palette.textSecondary,
                                modifier = blockModifier
                            )
                        }
                        if (compactWorkoutLayout()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("weekly_selected_day_breakdown"),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) { dayMetricBlocks(true) }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("weekly_selected_day_breakdown"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) { dayMetricBlocks(false) }
                        }

                        if (selectedSummary.completedCount == 0 && !selectedSummary.isToday) {
                            if (selectedSummary.isFrozen || overview.availableFreezeShields > 0) {
                                OutlinedButton(
                                    onClick = { onToggleFreezeDate(selectedSummary.localDate) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .testTag("btn_toggle_freeze_day")
                                ) {
                                    Text(
                                        text = if (selectedSummary.isFrozen) {
                                            "Снять защиту заморозки с этого дня"
                                        } else {
                                            "❄️ Защитить пропуск заморозкой (${overview.availableFreezeShields} дост.)"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryAccent,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Раскрываемая история занятий (подробный список сессий перенесён ниже)
            val selectedDayTitles = selectedSummary?.completedTitlesRu.orEmpty()
            val selectedDaySessions = selectedSummary?.completedSessions.orEmpty()
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surfaceElevated.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expandable_session_history_section")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val historyHeaderText: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "История занятий",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (selectedDayTitles.isNotEmpty()) {
                                    "За выбранный день: ${selectedDayTitles.size} сесс."
                                } else {
                                    "Подробный список выполненных сессий"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    val historyExpandLabel: @Composable () -> Unit = {
                        Text(
                            text = if (isHistoryExpanded) "Свернуть ▲" else "Развернуть ▼",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (compactWorkoutLayout()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { isHistoryExpanded = !isHistoryExpanded }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("expandable_session_history_header"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            historyHeaderText()
                            historyExpandLabel()
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { isHistoryExpanded = !isHistoryExpanded }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("expandable_session_history_header"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) { historyHeaderText() }
                            Spacer(modifier = Modifier.width(8.dp))
                            historyExpandLabel()
                        }
                    }

                    AnimatedVisibility(visible = isHistoryExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                                .testTag("weekly_completed_titles_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (selectedDaySessions.isNotEmpty()) {
                                selectedDaySessions.forEach { session ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = if (session.isMandatory) palette.successAccent else palette.primaryAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = session.titleRu,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.textPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Text(
                                                text = (if (session.isMandatory) "Обязательная программа" else "Дополнительное занятие") +
                                                    " · Всего с отдыхом: ${formatHoldDurationCompactRu(session.durationSeconds)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                            Text(
                                                text = "Сжатие ${formatHoldDurationCompactRu(session.holdSeconds)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.secondaryAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            } else if (selectedDayTitles.isNotEmpty()) {
                                selectedDayTitles.forEach { title ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.surface,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = palette.successAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "В выбранный день записей о сессиях нет. Выберите активную дату в календаре выше, чтобы посмотреть список упражнений.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaySummaryMetricBlock(
    label: String,
    value: String,
    subtext: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun StatKpiTile(
    valueText: String,
    labelText: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.surface.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
