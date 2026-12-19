package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import com.example.data.BackupPreviewInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioDiagnosticEntry
import com.example.data.AudioHardwareStatus
import com.example.data.BenchSignalSettings
import com.example.data.StoryReaderUiState
import com.example.domain.AppBuildInfo
import com.example.domain.BenchEventLogEntry
import com.example.domain.DemoProtocolConfig
import com.example.domain.HeadingLevelRule
import com.example.domain.MarkdownImportPreview
import com.example.domain.MetronomeTickStyle
import com.example.domain.NovelBlock
import com.example.domain.NovelBlockType
import com.example.domain.NovelInlineStyle
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.ReaderFontSize
import com.example.domain.ReaderLineSpacing
import com.example.domain.ReaderMode
import com.example.domain.SignalType
import com.example.domain.SoundPack
import com.example.ui.theme.LocalVelarisPalette
import com.example.ui.theme.VelarisPalette
import com.example.ui.theme.VelarisThemeId
import com.example.ui.theme.paletteForTheme

private val MARKDOWN_DOCUMENT_MIME_TYPES = arrayOf(
    "text/markdown",
    "text/x-markdown",
    "text/plain",
    "application/octet-stream",
    "*/*"
)

private val BACKUP_DOCUMENT_MIME_TYPES = arrayOf(
    "application/zip",
    "application/octet-stream",
    "*/*"
)

/**
 * Экран 4: Универсальный офлайн-читатель линейного романа из Markdown (Update v1.1 п. 5–7).
 * Поддерживает:
 * - локальный импорт `.md` и `.markdown` через системный выбор документа Android без широких разрешений хранилища;
 * - предпросмотр перед импортом (имя файла, найденное название, число актов и глав, выбор уровней заголовков, подтверждение замены);
 * - режимы «Книга» (последовательная прокрутка главы, переход между главами) и «Пошаговый» (несколько абзацев, «Назад» / «Далее»);
 * - навигацию «Акт → Глава» и индикатор прогресса по текущей главе;
 * - сохранение точного места по стабильным ID главы и блока при переключении режимов и перезапуске;
 * - состояние «История прочитана» в конце книги с возможностью перечитать без автоматического сброса места.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VelarisReaderScreen(
    storyState: StoryReaderUiState,
    settings: BenchSignalSettings,
    snapshot: PhaseEngineSnapshot,
    onImportMarkdownUri: (Uri) -> Unit,
    onUpdatePreviewHeadingLevels: (Int, Int) -> Unit,
    onConfirmPendingImport: () -> Unit,
    onCancelPendingImport: () -> Unit,
    onReaderModeChange: (ReaderMode) -> Unit,
    onReaderFontSizeChange: (ReaderFontSize) -> Unit,
    onReaderLineSpacingChange: (ReaderLineSpacing) -> Unit,
    onNextStep: () -> Unit,
    onPreviousStep: () -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
    onSelectChapter: (String) -> Unit,
    onSaveBlockPosition: (String) -> Unit,
    onRestartFromBeginning: () -> Unit,
    onReturnToWorkout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current
    val fontSizeSp = settings.readerFontSize.bodySp.sp
    val lineHeightSp = (settings.readerFontSize.bodySp * settings.readerLineSpacing.multiplier).sp

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportMarkdownUri(uri)
        }
    }

    var selectedActIdForNav by remember(storyState.currentAct?.actId, storyState.acts.size) {
        mutableStateOf(storyState.currentAct?.actId ?: storyState.acts.firstOrNull()?.actId.orEmpty())
    }
    var showTocExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("story_reader_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        // Баннер статуса или ошибки импорта (прежняя книга при ошибке сохраняется)
        if (storyState.errorMessageRu != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.errorAccent, RoundedCornerShape(16.dp))
                    .testTag("reader_error_banner"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surfaceVariant)
            ) {
                Text(
                    text = storyState.errorMessageRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.errorAccent,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (storyState.statusBannerMessageRu != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.secondaryAccent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .testTag("reader_status_banner"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surfaceVariant)
            ) {
                Text(
                    text = storyState.statusBannerMessageRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // Предпросмотр перед окончательным импортом (Update v1.1 п. 6)
        val preview = storyState.pendingImportPreview
        if (preview != null) {
            MarkdownImportPreviewCard(
                preview = preview,
                onUpdateHeadingLevels = onUpdatePreviewHeadingLevels,
                onConfirmImport = onConfirmPendingImport,
                onCancelImport = onCancelPendingImport
            )
        }

        if (!storyState.hasImportedBook) {
            // Состояние, когда книга ещё не добавлена
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reader_empty_import_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoStories,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Чтение книги",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Text(
                        text = "Выберите файл книги на телефоне (.md или .markdown). Текст книги сохранится для спокойного чтения без интернета в режимах «Книга» и «Пошаговый».",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )

                    Button(
                        onClick = { openDocumentLauncher.launch(MARKDOWN_DOCUMENT_MIME_TYPES) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("btn_open_book_from_file")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Добавить книгу", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Верхняя карточка книги, прогресса, навигации Акт → Глава и настроек отображения
            Card(
                modifier = Modifier.fillMaxWidth(),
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
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = storyState.displayTitleRu,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("reader_book_title")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = storyState.chapterProgressLabelRu,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryAccent,
                                modifier = Modifier.testTag("reader_chapter_progress_label")
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = { openDocumentLauncher.launch(MARKDOWN_DOCUMENT_MIME_TYPES) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_book_from_file")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileOpen,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Добавить книгу",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { storyState.chapterProgressFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .testTag("reader_chapter_progress_bar"),
                        color = palette.primaryAccent,
                        trackColor = palette.surfaceVariant
                    )

                    // Навигация «Акт → Глава»
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val structureInfo = if (storyState.actCount > 0) {
                            "Оглавление: ${storyState.actCount} акта · ${storyState.chapterCount} глав"
                        } else {
                            "Оглавление: ${storyState.chapterCount} глав"
                        }
                        Text(
                            text = structureInfo,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        FilledTonalButton(
                            onClick = { showTocExpanded = !showTocExpanded },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.surfaceVariant,
                                contentColor = palette.primaryAccent
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_toggle_toc")
                        ) {
                            Text(
                                text = if (showTocExpanded) "Скрыть главы" else "Акт → Глава",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (showTocExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.backgroundTop.copy(alpha = 0.55f))
                                .padding(12.dp)
                                .testTag("reader_toc_panel"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (storyState.acts.isNotEmpty()) {
                                Text(
                                    text = "Выберите акт:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    storyState.acts.forEach { act ->
                                        val isActSelected = selectedActIdForNav == act.actId
                                        FilledTonalButton(
                                            onClick = { selectedActIdForNav = act.actId },
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = if (isActSelected) palette.primaryAccent else palette.surfaceVariant,
                                                contentColor = if (isActSelected) palette.onPrimaryAccent else palette.textPrimary
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("reader_act_${act.actId}")
                                        ) {
                                            Text(
                                                text = act.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isActSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            val chaptersToShow = if (storyState.acts.isNotEmpty()) {
                                storyState.acts.firstOrNull { it.actId == selectedActIdForNav }?.chapters
                                    ?: storyState.chapters
                            } else {
                                storyState.chapters
                            }

                            Text(
                                text = "Главы:",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                chaptersToShow.forEach { ch ->
                                    val isCurrentChapter = storyState.currentChapter?.chapterId == ch.chapterId
                                    OutlinedButton(
                                        onClick = { onSelectChapter(ch.chapterId) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("reader_chapter_${ch.chapterId}")
                                    ) {
                                        Text(
                                            text = ch.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isCurrentChapter) palette.primaryAccent else palette.textPrimary,
                                            fontWeight = if (isCurrentChapter) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Переключатель режима чтения: «Книга» / «Пошаговый»
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReaderMode.entries.forEach { mode ->
                            val selected = settings.readerMode == mode
                            OutlinedButton(
                                onClick = { onReaderModeChange(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_mode_${mode.id}")
                            ) {
                                Text(
                                    text = "Режим: ${mode.titleRu}",
                                    color = if (selected) palette.primaryAccent else palette.textSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    // Настройки размера шрифта и межстрочного интервала
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReaderFontSize.entries.forEach { sizeOption ->
                            val selected = settings.readerFontSize == sizeOption
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) palette.primaryAccent.copy(alpha = 0.22f) else palette.surfaceVariant,
                                modifier = Modifier
                                    .clickable { onReaderFontSizeChange(sizeOption) }
                                    .testTag("reader_font_${sizeOption.id}")
                            ) {
                                Text(
                                    text = "Шрифт: ${sizeOption.titleRu}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.primaryAccent else palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                        ReaderLineSpacing.entries.forEach { spacingOption ->
                            val selected = settings.readerLineSpacing == spacingOption
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) palette.secondaryAccent.copy(alpha = 0.22f) else palette.surfaceVariant,
                                modifier = Modifier
                                    .clickable { onReaderLineSpacingChange(spacingOption) }
                                    .testTag("reader_spacing_${spacingOption.id}")
                            ) {
                                Text(
                                    text = "Интервал: ${spacingOption.titleRu}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) palette.secondaryAccent else palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Поверхность чтения (ровный тёмный лист без пестроты под текстом)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.outline.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
                    .testTag("reader_text_surface"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = palette.readerSurface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val currentChapter = storyState.currentChapter
                    if (currentChapter != null) {
                        if (currentChapter.actTitle.isNotBlank()) {
                            Text(
                                text = currentChapter.actTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.secondaryAccent,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("reader_current_act_title")
                            )
                        }

                        Text(
                            text = currentChapter.title,
                            fontSize = settings.readerFontSize.titleSp.sp,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("reader_current_chapter_title")
                        )

                        if (settings.readerMode == ReaderMode.BOOK) {
                            // Режим «Книга»: последовательная прокрутка всех блоков текущей главы
                            storyState.currentChapterBlocks.forEach { block ->
                                val isCurrentSavedBlock = block.blockId == storyState.currentBlockId
                                NovelBlockItem(
                                    block = block,
                                    fontSizeSp = fontSizeSp,
                                    lineHeightSp = lineHeightSp,
                                    palette = palette,
                                    isHighlightedBookmark = isCurrentSavedBlock,
                                    onTapBlock = { onSaveBlockPosition(block.blockId) }
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Кнопки перехода к предыдущей и следующей главе
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onPreviousChapter,
                                    enabled = storyState.hasPreviousChapter,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("btn_reader_prev_chapter")
                                ) {
                                    Text(
                                        text = "Предыдущая глава",
                                        color = if (storyState.hasPreviousChapter) palette.textPrimary else palette.textSecondary
                                    )
                                }

                                Button(
                                    onClick = onNextChapter,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = palette.onPrimaryAccent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("btn_reader_next_chapter")
                                ) {
                                    Text(
                                        text = if (storyState.hasNextChapter) "Следующая глава" else "Завершить чтение",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            // Режим «Пошаговый»: несколько исходных абзацев на фрагмент, кнопки «Назад» и «Далее»
                            storyState.currentStepBlocks.forEach { block ->
                                NovelBlockItem(
                                    block = block,
                                    fontSizeSp = fontSizeSp,
                                    lineHeightSp = lineHeightSp,
                                    palette = palette,
                                    isHighlightedBookmark = false,
                                    onTapBlock = null
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onPreviousStep,
                                    enabled = storyState.hasPreviousStep,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("btn_reader_prev_step")
                                ) {
                                    Text(
                                        text = "Назад",
                                        color = if (storyState.hasPreviousStep) palette.textPrimary else palette.textSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Button(
                                    onClick = onNextStep,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = palette.onPrimaryAccent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("btn_reader_next")
                                ) {
                                    Text(
                                        text = if (storyState.hasNextStep) "Далее" else "Завершить чтение",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Конец книги: «История прочитана», возможность перечитать без автоматического сброса позиции
                        if (storyState.isCompleted) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reader_end_of_content_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.successAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Книга прочитана",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.successAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Вы дошли до конца книги. Текущая позиция сохранена; вы можете выбрать любую главу в оглавлении или перечитать книгу с начала.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                    OutlinedButton(
                                        onClick = onRestartFromBeginning,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_reader_restart")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            tint = palette.primaryAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Перечитать с начала",
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.SemiBold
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

/**
 * Карточка предварительной проверки файла перед окончательным импортом (Update v1.1 п. 6):
 * показывает имя файла, найденное название (если явно задано), количество актов и глав,
 * выбор уровней заголовков при неоднозначности и подтверждение замены текущей книги.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkdownImportPreviewCard(
    preview: MarkdownImportPreview,
    onUpdateHeadingLevels: (Int, Int) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit
) {
    val palette = LocalVelarisPalette.current
    var showHeadingSelector by remember(preview.isStructureAmbiguous) {
        mutableStateOf(preview.isStructureAmbiguous)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, palette.primaryAccent, RoundedCornerShape(20.dp))
            .testTag("markdown_import_preview_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Проверка книги перед импортом",
                style = MaterialTheme.typography.titleMedium,
                color = palette.primaryAccent,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Имя файла: ${preview.fileName}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("import_preview_file_name")
            )

            Text(
                text = if (preview.explicitTitle != null) {
                    "Найденное название: ${preview.explicitTitle}"
                } else {
                    "Найденное название: явно не задано (будет использовано имя файла)"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                modifier = Modifier.testTag("import_preview_title")
            )

            Text(
                text = "Распознанная структура: актов — ${preview.actCount}, глав — ${preview.chapterCount} (текстовых блоков: ${preview.totalBlockCount})",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondaryAccent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("import_preview_counts")
            )

            Text(
                text = "Уровни заголовков в файле: ${preview.headingLevelsSummaryRu}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )

            if (preview.isStructureAmbiguous && preview.ambiguityReasonRu != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.warningAccent.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = preview.ambiguityReasonRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (preview.isIdenticalToCurrentBook) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.successAccent.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Эта книга уже открыта в приложении. Повторное добавление не создаст дубликат и сохранит текущее место чтения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.successAccent,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else if (preview.isReplacingExistingBook) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.warningAccent.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_replace_warning_banner")
                ) {
                    Text(
                        text = "Внимание: в приложении уже установлена другая книга. Подтверждение заменит текущую книгу новым файлом.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedButton(
                onClick = { showHeadingSelector = !showHeadingSelector },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_toggle_heading_levels")
            ) {
                Text(
                    text = if (showHeadingSelector) {
                        "Скрыть выбор уровней заголовков"
                    } else {
                        "Указать уровни заголовков для актов и глав"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary
                )
            }

            if (showHeadingSelector) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Уровень заголовков для Актов:",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                    val actOptions = listOf(
                        HeadingLevelRule.AUTO to "Авто",
                        HeadingLevelRule.NO_ACTS to "Без актов",
                        1 to "H1 (#)",
                        2 to "H2 (##)",
                        3 to "H3 (###)"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        actOptions.forEach { (lvl, label) ->
                            val selected = preview.selectedActHeadingLevel == lvl
                            FilledTonalButton(
                                onClick = {
                                    onUpdateHeadingLevels(lvl, preview.selectedChapterHeadingLevel)
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (selected) palette.primaryAccent else palette.surface,
                                    contentColor = if (selected) palette.onPrimaryAccent else palette.textPrimary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Text(
                        text = "Уровень заголовков для Глав:",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                    val chapterOptions = listOf(
                        HeadingLevelRule.AUTO to "Авто",
                        1 to "H1 (#)",
                        2 to "H2 (##)",
                        3 to "H3 (###)",
                        4 to "H4 (####)"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chapterOptions.forEach { (lvl, label) ->
                            val selected = preview.selectedChapterHeadingLevel == lvl
                            FilledTonalButton(
                                onClick = {
                                    onUpdateHeadingLevels(preview.selectedActHeadingLevel, lvl)
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (selected) palette.primaryAccent else palette.surface,
                                    contentColor = if (selected) palette.onPrimaryAccent else palette.textPrimary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancelImport,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_cancel_markdown_import")
                ) {
                    Text("Отмена", color = palette.textPrimary)
                }

                Button(
                    onClick = onConfirmImport,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_confirm_markdown_import")
                ) {
                    Text(
                        text = if (preview.isReplacingExistingBook) {
                            "Заменить книгу"
                        } else {
                            "Импортировать"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun NovelBlockItem(
    block: NovelBlock,
    fontSizeSp: androidx.compose.ui.unit.TextUnit,
    lineHeightSp: androidx.compose.ui.unit.TextUnit,
    palette: VelarisPalette,
    isHighlightedBookmark: Boolean,
    onTapBlock: (() -> Unit)?
) {
    val annotated = remember(block.plainText, block.inlineSpans) {
        buildAnnotatedText(block)
    }

    val clickModifier = if (onTapBlock != null) {
        Modifier.clickable { onTapBlock() }
    } else {
        Modifier
    }

    when (block.type) {
        NovelBlockType.DIVIDER -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .testTag("reader_block_${block.blockId}"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalDivider(
                    modifier = Modifier.width(120.dp),
                    color = palette.outline.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "* * *",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        NovelBlockType.SUBHEADING -> {
            Text(
                text = annotated,
                fontSize = (fontSizeSp.value + 2f).sp,
                lineHeight = lineHeightSp,
                color = palette.secondaryAccent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(clickModifier)
                    .testTag("reader_block_${block.blockId}")
            )
        }

        NovelBlockType.BLOCKQUOTE -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceVariant.copy(alpha = 0.45f))
                    .then(clickModifier)
                    .padding(12.dp)
                    .testTag("reader_block_${block.blockId}")
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(24.dp)
                        .background(palette.secondaryAccent)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = annotated,
                    fontSize = fontSizeSp,
                    lineHeight = lineHeightSp,
                    fontStyle = FontStyle.Italic,
                    color = palette.textPrimary
                )
            }
        }

        NovelBlockType.SAFE_RAW -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(clickModifier)
                    .testTag("reader_block_${block.blockId}")
            ) {
                Text(
                    text = block.plainText,
                    fontSize = (fontSizeSp.value - 1f).sp,
                    lineHeight = lineHeightSp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        NovelBlockType.PARAGRAPH -> {
            val borderMod = if (isHighlightedBookmark) {
                Modifier
                    .border(
                        width = 1.dp,
                        color = palette.primaryAccent.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            } else {
                Modifier
            }
            Text(
                text = annotated,
                fontSize = fontSizeSp,
                lineHeight = lineHeightSp,
                color = palette.textPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(borderMod)
                    .then(clickModifier)
                    .testTag("reader_block_${block.blockId}")
            )
        }
    }
}

private fun buildAnnotatedText(block: NovelBlock): AnnotatedString {
    if (block.inlineSpans.isEmpty()) {
        return AnnotatedString(block.plainText)
    }
    return buildAnnotatedString {
        append(block.plainText)
        val len = block.plainText.length
        for (span in block.inlineSpans) {
            val s = span.start.coerceIn(0, len)
            val e = span.end.coerceIn(0, len)
            if (e <= s) continue
            val spanStyle = when (span.style) {
                NovelInlineStyle.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                NovelInlineStyle.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                NovelInlineStyle.BOLD_ITALIC -> SpanStyle(
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic
                )
                NovelInlineStyle.INLINE_CODE -> SpanStyle(fontFamily = FontFamily.Monospace)
            }
            addStyle(spanStyle, s, e)
        }
    }
}
