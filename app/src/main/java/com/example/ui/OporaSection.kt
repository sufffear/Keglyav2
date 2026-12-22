package com.example.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BenchSignalSettings
import com.example.domain.PsychologyTilesCatalog
import com.example.ui.theme.LocalVelarisPalette

private enum class Page { WEEKS, WEEK, REVIEW, SAVED, NOTES, SITUATIONS, READ, EVENING }

private val situations = mapOf(
    "Боюсь спросить" to "opora-1",
    "Ругаю себя за ошибку" to "opora-2",
    "Сравниваю себя с другими" to "opora-3",
    "Не могу разрешить себе отдых" to "opora-4",
    "Боюсь отказа" to "opora-5",
    "Мне трудно отказать" to "opora-30",
    "Мне трудно принять критику" to "opora-36",
    "Другу плохо" to "opora-6"
)

@Composable
internal fun OporaSection(
    settings: BenchSignalSettings,
    onPin: (Int) -> Unit,
    onFavorite: (Int) -> Unit,
    onRead: (Int) -> Unit,
    archive: @Composable () -> Unit
) {
    var legacyId by rememberSaveable { mutableStateOf<Int?>(null) }
    legacyId?.let { number ->
        PsychologyBookReaderDialog(
            tile = PsychologyTilesCatalog.getTileByNumber(number),
            isPinned = settings.pinnedPsychologyTileNumber == number,
            isFavorite = number in settings.favoritePsychologyTiles,
            isRead = number in settings.readPsychologyTiles,
            onPinTile = { onPin(number) },
            onToggleFavorite = { onFavorite(number) },
            onMarkRead = { onRead(number) },
            onDismiss = { legacyId = null }
        )
    }
    val context = LocalContext.current
    val course = remember(context) {
        context.assets.open("opora-course.tsv").bufferedReader().useLines(::readOporaCourse)
    }
    val store = remember(context, course) {
        OporaStore(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE), course)
    }
    val palette = LocalVelarisPalette.current
    val day = course.indexOfFirst { it.id == store.currentId }.coerceAtLeast(0)
    val lesson = course[day]
    var browseWeek by rememberSaveable { mutableIntStateOf(0) }
    var previewId by rememberSaveable { mutableStateOf<String?>(null) }
    val readingDay = course.indexOfFirst { it.id == previewId }.takeIf { it >= 0 } ?: day
    val readingLesson = course[readingDay]
    val reviewDay = (readingDay / OPORA_WEEK_LENGTH + 1) * OPORA_WEEK_LENGTH - 1
    // Keep unsaved input in the screen registry, outside the dialog's separate window.
    val draft = rememberSaveable(readingLesson.id) { mutableStateOf<String?>(null) }
    fun dismiss() {
        draft.value = null
        previewId = null
    }
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    fun open(id: String, preview: Boolean = false) {
        draft.value = null
        previewId = id.takeIf { preview }
        if (!preview) store.open(id)
        page = Page.READ
    }

    Surface(
        modifier = Modifier.fillMaxWidth().testTag("opora"),
        shape = RoundedCornerShape(24.dp),
        color = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Неделя ${day / OPORA_WEEK_LENGTH + 1} · День ${day % OPORA_WEEK_LENGTH + 1} из 7", color = palette.primaryAccent,
                style = MaterialTheme.typography.titleMedium)
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
            Text(lesson.scene, style = MaterialTheme.typography.bodyLarge)
            Button({ page = Page.READ }, Modifier.fillMaxWidth().testTag("opora_read")) {
                Text("Продолжить")
            }
            OutlinedButton({ page = Page.EVENING }, Modifier.fillMaxWidth()) {
                Text("Вечерний вопрос")
            }
            HorizontalDivider(color = palette.outline.copy(alpha = 0.2f))
            val oporaLinks = listOf(
                Page.WEEKS to "Все недели",
                Page.REVIEW to "Повторение",
                Page.SITUATIONS to "По ситуации",
                Page.SAVED to "Сохранённое",
                Page.NOTES to "Мои наблюдения"
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                oporaLinks.forEachIndexed { idx, (target, title) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { page = target }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "›",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textSecondary
                        )
                    }
                    if (idx < oporaLinks.lastIndex) {
                        HorizontalDivider(color = palette.outline.copy(alpha = 0.14f))
                    }
                }
            }
            HorizontalDivider(color = palette.outline.copy(alpha = 0.14f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showArchive = !showArchive }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showArchive) "Свернуть архив" else "Архив · 100 прежних тем",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = if (showArchive) "⌃" else "⌄",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }
    }
    if (showArchive) archive()
    if (legacyId != null) return
    val current = page ?: return
    Dialog(onDismissRequest = { page = null; dismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = palette.surface, contentColor = palette.textPrimary) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                TextButton({ page = null; dismiss() }) { Text("Закрыть") }
                key(current, readingLesson.id) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (current) {
                            Page.READ, Page.EVENING -> OporaReading(
                                readingLesson, store, current == Page.EVENING, draft,
                                nextLabel = when {
                                    previewId != null -> null
                                    readingDay == course.lastIndex -> "Все недели"
                                    readingDay == reviewDay -> "Следующая неделя"
                                    else -> "Следующий день"
                                }
                            ) {
                                draft.value = null
                                if (readingDay == course.lastIndex) page = Page.WEEKS
                                else open(course[readingDay + 1].id)
                            }
                            Page.WEEKS, Page.REVIEW -> {
                                Text(if (current == Page.REVIEW) "Повторение" else "Все недели",
                                    style = MaterialTheme.typography.headlineSmall)
                                oporaWeekTitles.forEachIndexed { index, title ->
                                    OutlinedButton({
                                        if (current == Page.REVIEW) {
                                            open(course[(index + 1) * OPORA_WEEK_LENGTH - 1].id, preview = true)
                                        } else {
                                            browseWeek = index
                                            page = Page.WEEK
                                        }
                                    }, Modifier.fillMaxWidth()) { Text("${index + 1}. $title") }
                                }
                            }
                            Page.SITUATIONS -> {
                                Text("По ситуации", style = MaterialTheme.typography.headlineSmall)
                                situations.forEach { (title, id) ->
                                    OutlinedButton({ open(id, preview = true) }, Modifier.fillMaxWidth()) { Text(title) }
                                }
                            }
                            Page.WEEK, Page.SAVED, Page.NOTES -> {
                                val items = when (current) {
                                    Page.SAVED -> course.filter { it.id in store.favorites }
                                    Page.NOTES -> course.filter { it.id in store.notes }
                                    else -> course.drop(browseWeek * OPORA_WEEK_LENGTH).take(OPORA_WEEK_LENGTH)
                                }
                                Text(when (current) {
                                    Page.SAVED -> "Сохранённое"
                                    Page.NOTES -> "Мои наблюдения"
                                    else -> oporaWeekTitles[browseWeek]
                                }, style = MaterialTheme.typography.headlineSmall)
                                if (current == Page.WEEK) Text("Открывай дни в любом порядке. После перерыва можно продолжить с того же места.")
                                if (items.isEmpty()) Text(if (current == Page.NOTES)
                                    "Здесь появятся записи к вечерним вопросам." else "В уроке нажми «Хочу вернуться».")
                                if (current == Page.NOTES) {
                                    items.forEachIndexed { idx, item ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { open(item.id, preview = true) }
                                                .padding(vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "День ${course.indexOf(item) + 1} · ${item.title}" +
                                                        if (item.id in store.tried) " · Попробовал" else "",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = palette.primaryAccent,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("›", color = palette.textSecondary)
                                            }
                                            Text(
                                                text = store.notes.getValue(item.id),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textPrimary
                                            )
                                        }
                                        if (idx < items.lastIndex) {
                                            HorizontalDivider(color = palette.outline.copy(alpha = 0.18f))
                                        }
                                    }
                                } else {
                                    items.forEach { item ->
                                        OutlinedButton({ open(item.id, preview = current != Page.WEEK) }, Modifier.fillMaxWidth()) {
                                            Text("День ${course.indexOf(item) + 1} · ${item.title}" +
                                                if (item.id in store.tried) " · Попробовал" else "")
                                        }
                                    }
                                }
                                if (current == Page.SAVED) {
                                    Text("Сохранённое из прежней версии", style = MaterialTheme.typography.titleMedium)
                                    if (settings.favoritePsychologyTiles.isEmpty()) Text("В архиве пока нет избранного.")
                                    PsychologyTilesCatalog.allTiles.filter { it.number in settings.favoritePsychologyTiles }.forEach { tile ->
                                        TextButton({ legacyId = tile.number }) { Text(tile.titleRu) }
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
