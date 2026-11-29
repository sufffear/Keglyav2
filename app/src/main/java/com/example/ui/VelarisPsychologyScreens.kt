package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.data.BenchSignalSettings
import com.example.domain.InnerPillarTier
import com.example.domain.PsychologyTileItem
import com.example.domain.PsychologyTilesCatalog
import com.example.domain.PsychologyVolume
import com.example.ui.theme.LocalVelarisPalette
import kotlinx.coroutines.delay

/**
 * Компактная карточка закреплённой мысли дня из «100 Плиток Внутренней Опоры»
 * + кнопка «⚡ 30 секунд перед разговором» для Главного экрана.
 */
@Composable
fun PinnedPsychologyInsightHomeCard(
    settings: BenchSignalSettings,
    onOpenTileReader: (Int) -> Unit,
    onOpenQuickReset: () -> Unit,
    onOpenPsychologyMatrix: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val pinnedNum = settings.pinnedPsychologyTileNumber.coerceIn(1, settings.unlockedPsychologyTilesCount.coerceAtLeast(1))
    val tile = remember(pinnedNum) { PsychologyTilesCatalog.getTileByNumber(pinnedNum) }
    val tier = remember(settings.unlockedPsychologyTilesCount) {
        InnerPillarTier.fromUnlockedCount(settings.unlockedPsychologyTilesCount)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.secondaryAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .testTag("home_pinned_psychology_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    Text(
                        text = "📌 Плитка ${tile.numberFormatted} · ${tile.volume.shortTitleRu}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.primaryAccent.copy(alpha = 0.15f),
                    modifier = Modifier.clickable { onOpenPsychologyMatrix() }
                ) {
                    Text(
                        text = "${tier.badgeEmoji} ${settings.unlockedPsychologyTilesCount}/100",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = tile.titleRu,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onOpenTileReader(tile.number) }
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenTileReader(tile.number) }
            ) {
                Text(
                    text = "«${tile.anchorQuoteRu}»",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { onOpenTileReader(tile.number) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.selectedContainer,
                        contentColor = palette.primaryAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .testTag("btn_home_read_pinned_tile")
                ) {
                    Text(
                        text = "📖 Читать 4 стр.",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onOpenQuickReset,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 42.dp)
                        .testTag("btn_home_quick_confidence_reset")
                ) {
                    Text(
                        text = "⚡ 30 сек: Позиция Равного",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Полноценный раздел «100 Плиток Внутренней Опоры» (Психология уверенности, самоценности и позиции Равного).
 * Не требует гринда тренировок: автоматически открывает +1 плитку каждый день,
 * а также позволяет открыть следующую главу сразу кнопкой «Открыть следующую главу сейчас».
 */
@Composable
fun PsychologyInnerPillarSection(
    settings: BenchSignalSettings,
    onUnlockNextTileNow: () -> Unit,
    onPinTile: (Int) -> Unit,
    onToggleFavoriteTile: (Int) -> Unit,
    onMarkTileRead: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val unlockedCount = settings.unlockedPsychologyTilesCount.coerceIn(1, 100)
    val currentTier = remember(unlockedCount) { InnerPillarTier.fromUnlockedCount(unlockedCount) }
    var selectedVolumeFilter by rememberSaveable { mutableStateOf("ALL") }
    var openedTileNumber by rememberSaveable { mutableStateOf<Int?>(null) }
    var showQuickResetDialog by rememberSaveable { mutableStateOf(false) }

    val allTiles = remember { PsychologyTilesCatalog.allTiles }
    val filteredTiles = remember(selectedVolumeFilter, unlockedCount, settings.favoritePsychologyTiles) {
        when (selectedVolumeFilter) {
            "FAV" -> allTiles.filter { settings.favoritePsychologyTiles.contains(it.number) }
            "ALL" -> allTiles
            else -> allTiles.filter { it.volume.name == selectedVolumeFilter }
        }
    }

    if (openedTileNumber != null) {
        val tile = PsychologyTilesCatalog.getTileByNumber(openedTileNumber!!)
        PsychologyBookReaderDialog(
            tile = tile,
            isPinned = settings.pinnedPsychologyTileNumber == tile.number,
            isFavorite = settings.favoritePsychologyTiles.contains(tile.number),
            isRead = settings.readPsychologyTiles.contains(tile.number),
            onPinTile = { onPinTile(tile.number) },
            onToggleFavorite = { onToggleFavoriteTile(tile.number) },
            onMarkRead = { onMarkTileRead(tile.number) },
            onDismiss = { openedTileNumber = null }
        )
    }

    if (showQuickResetDialog) {
        QuickConfidenceResetDialog(
            onDismiss = { showQuickResetDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("psychology_100_tiles_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Шапка эволюции Внутреннего Стержня (Бронза 🥉 → Серебро 🥈 → Золото 🥇 → Легенда 💎)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, palette.secondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .testTag("inner_pillar_evolution_card"),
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
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.secondaryAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = currentTier.badgeEmoji,
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "100 ПЛИТОК ВНУТРЕННЕЙ ОПОРЫ · ${currentTier.rankNameRu.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = currentTier.archetypeTitleRu,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.primaryAccent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "$unlockedCount / 100",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Text(
                    text = currentTier.descriptionRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                // Шкала 4 уровней эволюции (Бронза 🥉 → Серебро 🥈 → Золото 🥇 → Легенда 💎)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InnerPillarTier.entries.forEach { tier ->
                        val isReached = unlockedCount >= tier.minTiles
                        val isCurrent = currentTier == tier
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isCurrent -> palette.secondaryAccent.copy(alpha = 0.22f)
                                isReached -> palette.successAccent.copy(alpha = 0.14f)
                                else -> palette.surfaceElevated
                            },
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (isCurrent) 1.5.dp else 1.dp,
                                    color = when {
                                        isCurrent -> palette.secondaryAccent
                                        isReached -> palette.successAccent.copy(alpha = 0.45f)
                                        else -> palette.outline.copy(alpha = 0.25f)
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${tier.badgeEmoji} ${tier.rankNameRu}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isReached) palette.textPrimary else palette.textSecondary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "#${tier.minTiles}..#${tier.maxTiles}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                // Кнопки: Быстрая настройка перед разговором + Открыть следующую главу без ожидания
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showQuickResetDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 44.dp)
                            .testTag("btn_open_quick_confidence_reset")
                    ) {
                        Text(
                            text = "⚡ 30 сек перед разговором",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (unlockedCount < 100) {
                        FilledTonalButton(
                            onClick = onUnlockNextTileNow,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.selectedContainer,
                                contentColor = palette.secondaryAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("btn_unlock_next_psychology_tile")
                        ) {
                            Text(
                                text = "🔓 Открыть #${String.format("%03d", unlockedCount + 1)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 2. Фильтр по 5 Томам психологии + Избранное
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.outline.copy(alpha = 0.30f), RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = palette.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "5 Томов практической психологии (100 глав по 4 страницы)",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )

                // Первая строка фильтров: Все (100) | Избранные ★ | Том I
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VolumeFilterChip(
                        label = "Все (100)",
                        selected = selectedVolumeFilter == "ALL",
                        onClick = { selectedVolumeFilter = "ALL" },
                        testTag = "psych_filter_all",
                        modifier = Modifier.weight(1f)
                    )
                    VolumeFilterChip(
                        label = "★ Избр. (${settings.favoritePsychologyTiles.size})",
                        selected = selectedVolumeFilter == "FAV",
                        onClick = { selectedVolumeFilter = "FAV" },
                        testTag = "psych_filter_fav",
                        modifier = Modifier.weight(1f)
                    )
                    VolumeFilterChip(
                        label = "I. Тепло",
                        selected = selectedVolumeFilter == PsychologyVolume.VOL_1_SELF_LOVE.name,
                        onClick = { selectedVolumeFilter = PsychologyVolume.VOL_1_SELF_LOVE.name },
                        testTag = "psych_filter_vol1",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Вторая строка фильтров: Том II | Том III | Том IV | Том V
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VolumeFilterChip(
                        label = "II. Равный",
                        selected = selectedVolumeFilter == PsychologyVolume.VOL_2_EQUAL_AMONG_EQUALS.name,
                        onClick = { selectedVolumeFilter = PsychologyVolume.VOL_2_EQUAL_AMONG_EQUALS.name },
                        testTag = "psych_filter_vol2",
                        modifier = Modifier.weight(1f)
                    )
                    VolumeFilterChip(
                        label = "III. Взгляд",
                        selected = selectedVolumeFilter == PsychologyVolume.VOL_3_GAZE_VOICE_BODY.name,
                        onClick = { selectedVolumeFilter = PsychologyVolume.VOL_3_GAZE_VOICE_BODY.name },
                        testTag = "psych_filter_vol3",
                        modifier = Modifier.weight(1f)
                    )
                    VolumeFilterChip(
                        label = "IV. Границы",
                        selected = selectedVolumeFilter == PsychologyVolume.VOL_4_NO_MORE_NICE_GUY.name,
                        onClick = { selectedVolumeFilter = PsychologyVolume.VOL_4_NO_MORE_NICE_GUY.name },
                        testTag = "psych_filter_vol4",
                        modifier = Modifier.weight(1f)
                    )
                    VolumeFilterChip(
                        label = "V. Стержень",
                        selected = selectedVolumeFilter == PsychologyVolume.VOL_5_XRAY_PEOPLE.name,
                        onClick = { selectedVolumeFilter = PsychologyVolume.VOL_5_XRAY_PEOPLE.name },
                        testTag = "psych_filter_vol5",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Описание выбранного тома
                val selectedVolObj = PsychologyVolume.entries.firstOrNull { it.name == selectedVolumeFilter }
                if (selectedVolObj != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${selectedVolObj.badgeEmoji} ${selectedVolObj.fullTitleRu} (${selectedVolObj.rangeLabel})",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Авторы: ${selectedVolObj.authorsRu}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                // 3. Компактная матрица нумерованных плиток (#001 .. #100) по 5 в ряд
                val rows = remember(filteredTiles) { filteredTiles.chunked(5) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("psychology_tiles_matrix_grid"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rows.forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowTiles.forEach { tile ->
                                val isUnlocked = tile.number <= unlockedCount
                                val isRead = settings.readPsychologyTiles.contains(tile.number)
                                val isPinned = settings.pinnedPsychologyTileNumber == tile.number
                                val isFav = settings.favoritePsychologyTiles.contains(tile.number)

                                val tileBg = when {
                                    isPinned -> palette.primaryAccent.copy(alpha = 0.24f)
                                    isRead && isUnlocked -> palette.successAccent.copy(alpha = 0.18f)
                                    isUnlocked -> palette.selectedContainer.copy(alpha = 0.85f)
                                    else -> palette.surfaceElevated.copy(alpha = 0.45f)
                                }
                                val tileBorder = when {
                                    isPinned -> palette.primaryAccent
                                    isRead && isUnlocked -> palette.successAccent.copy(alpha = 0.65f)
                                    isUnlocked -> palette.secondaryAccent.copy(alpha = 0.55f)
                                    else -> palette.outline.copy(alpha = 0.20f)
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(tileBg)
                                        .border(if (isPinned) 1.5.dp else 1.dp, tileBorder, RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (isUnlocked) {
                                                openedTileNumber = tile.number
                                            }
                                        }
                                        .testTag("psych_tile_${tile.number}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = tile.numberFormatted,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = if (isUnlocked) palette.textPrimary else palette.textSecondary.copy(alpha = 0.55f),
                                            fontWeight = if (isUnlocked) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                        Text(
                                            text = when {
                                                isPinned -> "📌"
                                                isFav -> "★"
                                                isRead && isUnlocked -> "✓"
                                                isUnlocked -> tile.volume.badgeEmoji
                                                else -> "🔒"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                            repeat((5 - rowTiles.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // 4. Список открытых глав с названиями для быстрого чтения
                val unlockedFiltered = remember(filteredTiles, unlockedCount) {
                    filteredTiles.filter { it.number <= unlockedCount }
                }
                HorizontalDivider(color = palette.outline.copy(alpha = 0.22f))
                Text(
                    text = "Открытые главы (${unlockedFiltered.size}) — нажмите на любую для чтения 4 страниц:",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )

                unlockedFiltered.take(12).forEach { tile ->
                    val isPinned = settings.pinnedPsychologyTileNumber == tile.number
                    val isRead = settings.readPsychologyTiles.contains(tile.number)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPinned) palette.selectedContainer.copy(alpha = 0.65f) else palette.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isPinned) palette.primaryAccent.copy(alpha = 0.55f) else palette.outline.copy(alpha = 0.22f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { openedTileNumber = tile.number }
                            .testTag("psych_chapter_row_${tile.number}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${tile.numberFormatted} · ${tile.titleRu}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${tile.authorTagRu} · 4 книжные страницы",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.secondaryAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isPinned -> "📌 На Главной"
                                    isRead -> "✓ Прочитано"
                                    else -> "Читать →"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRead) palette.successAccent else palette.primaryAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    Box(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.primaryAccent else palette.surfaceElevated)
            .border(
                1.dp,
                if (selected) palette.primaryAccent else palette.outline.copy(alpha = 0.25f),
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.onPrimaryAccent else palette.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Полноэкранная 4-страничная читалка главы из «100 Плиток Внутренней Опоры».
 * Без счётчика/записи личных побед (согласно утверждённому решению пользователя),
 * с переключением 4 страниц, настройкой шрифта, избранным ★ и закреплением на Главной 📌.
 */
@Composable
fun PsychologyBookReaderDialog(
    tile: PsychologyTileItem,
    isPinned: Boolean,
    isFavorite: Boolean,
    isRead: Boolean,
    onPinTile: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMarkRead: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    var currentPageIdx by rememberSaveable(tile.number) { mutableIntStateOf(0) }
    var fontSizeSp by rememberSaveable { mutableIntStateOf(16) }
    val totalPages = tile.pages.size.coerceAtLeast(1)
    val currentPage = tile.pages[currentPageIdx.coerceIn(0, totalPages - 1)]

    LaunchedEffect(currentPageIdx, tile.number) {
        if (currentPageIdx == totalPages - 1 && !isRead) {
            onMarkRead()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.95f)
            .testTag("psychology_book_reader_dialog"),
        containerColor = palette.readerSurface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Плитка ${tile.numberFormatted} · ${tile.volume.shortTitleRu}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.secondaryAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surfaceElevated,
                            modifier = Modifier
                                .clickable {
                                    fontSizeSp = when (fontSizeSp) {
                                        15 -> 17
                                        17 -> 19
                                        else -> 15
                                    }
                                }
                                .testTag("btn_psych_reader_font_size")
                        ) {
                            Text(
                                text = "Аа ${fontSizeSp}sp",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isFavorite) palette.warningAccent.copy(alpha = 0.20f) else palette.surfaceElevated,
                            modifier = Modifier
                                .clickable { onToggleFavorite() }
                                .testTag("btn_psych_reader_favorite")
                        ) {
                            Text(
                                text = if (isFavorite) "★ Избр." else "☆ В избр.",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFavorite) palette.warningAccent else palette.textSecondary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Text(
                    text = tile.titleRu,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = tile.authorTagRu,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Индикатор 4 книжных страниц
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (idx in 0 until totalPages) {
                        val selected = idx == currentPageIdx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) palette.primaryAccent else palette.surfaceElevated,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { currentPageIdx = idx }
                                .testTag("psych_reader_page_tab_${idx + 1}")
                        ) {
                            Text(
                                text = "Стр. ${idx + 1}/$totalPages",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.onPrimaryAccent else palette.textSecondary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.outline.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = currentPage.pageHeadingRu,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                        currentPage.paragraphsRu.forEach { paragraph ->
                            Text(
                                text = paragraph,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.48f).sp
                                ),
                                color = palette.textPrimary
                            )
                        }
                        if (!currentPage.highlightBoxRu.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = currentPage.highlightBoxRu,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.secondaryAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // Якорь дня и кнопка закрепления на Главной
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.selectedContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.secondaryAccent.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Якорь внутренней опоры:",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "«${tile.anchorQuoteRu}»",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        FilledTonalButton(
                            onClick = onPinTile,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isPinned) palette.successAccent.copy(alpha = 0.20f) else palette.surface,
                                contentColor = if (isPinned) palette.successAccent else palette.primaryAccent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .testTag("btn_pin_psychology_tile_home")
                        ) {
                            Text(
                                text = if (isPinned) "📌 Закреплено на Главном экране" else "📌 Закрепить эту мысль на Главной",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (currentPageIdx > 0) currentPageIdx -= 1
                    },
                    enabled = currentPageIdx > 0,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("← Назад")
                }

                if (currentPageIdx < totalPages - 1) {
                    Button(
                        onClick = { currentPageIdx += 1 },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_psych_reader_next_page")
                    ) {
                        Text("Стр. ${currentPageIdx + 2} →")
                    }
                } else {
                    Button(
                        onClick = {
                            onMarkRead()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.successAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_psych_reader_finish")
                    ) {
                        Text("✓ Завершить главу")
                    }
                }
            }
        }
    )
}

/**
 * Интерактивное модальное окно «⚡ 30 секунд перед разговором (Настройка позиции Равного)».
 * Снимает телесный зажим тазового дна и плеч перед важной встречей или сложным диалогом.
 */
@Composable
fun QuickConfidenceResetDialog(
    onDismiss: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    val scenarios = remember { PsychologyTilesCatalog.quickResetScenarios }
    var selectedScenarioIdx by rememberSaveable { mutableIntStateOf(0) }
    val scenario = scenarios[selectedScenarioIdx.coerceIn(0, scenarios.lastIndex)]
    var timerSecondsLeft by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(timerSecondsLeft) {
        if (timerSecondsLeft > 0) {
            delay(1000L)
            timerSecondsLeft -= 1
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .testTag("quick_confidence_reset_dialog"),
        containerColor = palette.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "⚡ 30 секунд перед разговором",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Быстрый сброс зажима и вход в позицию «Я — Окей, Ты — Окей»",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryAccent
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (index in scenarios.indices) {
                    val item = scenarios[index]
                    val isSelected = index == selectedScenarioIdx
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) palette.selectedContainer else palette.surfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isSelected) palette.primaryAccent else palette.outline.copy(alpha = 0.22f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedScenarioIdx = index }
                            .testTag("quick_reset_scenario_${item.id}")
                    ) {
                        Text(
                            text = "${item.emoji} ${item.titleRu}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) palette.primaryAccent else palette.textPrimary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.secondaryAccent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "1. Сброс телесной брони:",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = scenario.bodyReleaseInstructionRu,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )

                        Text(
                            text = "2. Настройка взгляда и голоса:",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondaryAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = scenario.gazeAndVoiceRuleRu,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )

                        Text(
                            text = "3. Внутренняя фраза Равного:",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.successAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = scenario.equalMindsetFormulaRu,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Button(
                    onClick = { timerSecondsLeft = if (timerSecondsLeft > 0) 0 else 20 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (timerSecondsLeft > 0) palette.successAccent else palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("btn_start_20s_confidence_breath")
                ) {
                    Text(
                        text = if (timerSecondsLeft > 0) {
                            "Дыхание заземления: осталось $timerSecondsLeft сек (Выдох и сброс зажима)"
                        } else {
                            "▶ Запустить 20 сек дыхания заземления"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Готов к разговору", color = palette.primaryAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}
