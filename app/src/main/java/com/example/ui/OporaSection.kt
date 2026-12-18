package com.example.ui

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BenchSignalSettings
import com.example.domain.PsychologyTilesCatalog
import com.example.ui.theme.LocalVelarisPalette

private enum class Page { WEEK, SAVED, NOTES, SITUATIONS, READ, EVENING }

private val situations = mapOf(
    "Боюсь спросить" to "opora-1",
    "Ругаю себя за ошибку" to "opora-2",
    "Сравниваю себя с другими" to "opora-3",
    "Не могу разрешить себе отдых" to "opora-4",
    "Боюсь отказа" to "opora-5",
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
    val store = remember(context) {
        OporaStore(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE))
    }
    val palette = LocalVelarisPalette.current
    val day = week.indexOfFirst { it.id == store.currentId }.coerceAtLeast(0)
    val lesson = week[day]
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    fun open(id: String) {
        store.open(id)
        page = Page.READ
    }

    Surface(
        modifier = Modifier.fillMaxWidth().testTag("opora"),
        shape = RoundedCornerShape(24.dp),
        color = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Опора · День ${day + 1} из 7", color = palette.primaryAccent,
                style = MaterialTheme.typography.titleMedium)
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
            Text(lesson.scene, style = MaterialTheme.typography.bodyLarge)
            Button({ page = Page.READ }, Modifier.fillMaxWidth().testTag("opora_read")) {
                Text("Продолжить")
            }
            OutlinedButton({ page = Page.EVENING }, Modifier.fillMaxWidth()) {
                Text("Вечерний вопрос")
            }
            HorizontalDivider(color = palette.outline)
            for ((target, title) in listOf(
                Page.WEEK to "Как я говорю с собой · Все дни",
                Page.SITUATIONS to "По ситуации",
                Page.SAVED to "Сохранённое",
                Page.NOTES to "Мои наблюдения"
            )) {
                TextButton({ page = target }, Modifier.fillMaxWidth()) { Text(title) }
            }
            TextButton({ showArchive = !showArchive }, Modifier.fillMaxWidth()) {
                Text(if (showArchive) "Свернуть архив" else "Архив · 100 прежних тем")
            }
        }
    }
    if (showArchive) archive()
    if (legacyId != null) return
    val current = page ?: return
    Dialog(onDismissRequest = { page = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = palette.surface, contentColor = palette.textPrimary) {
            Column(Modifier.safeDrawingPadding().imePadding()) {
                TextButton({ page = null }) { Text("Закрыть") }
                key(current, lesson.id) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (current) {
                            Page.READ, Page.EVENING -> OporaReading(lesson, store, current == Page.EVENING) {
                                if (day == week.lastIndex) page = Page.WEEK else open(week[day + 1].id)
                            }
                            Page.SITUATIONS -> {
                                Text("По ситуации", style = MaterialTheme.typography.headlineSmall)
                                situations.forEach { (title, id) ->
                                    OutlinedButton({ open(id) }, Modifier.fillMaxWidth()) { Text(title) }
                                }
                            }
                            Page.WEEK, Page.SAVED, Page.NOTES -> {
                                val items = when (current) {
                                    Page.SAVED -> week.filter { it.id in store.favorites }
                                    Page.NOTES -> week.filter { it.id in store.notes }
                                    else -> week
                                }
                                Text(when (current) {
                                    Page.SAVED -> "Сохранённое"
                                    Page.NOTES -> "Мои наблюдения"
                                    else -> "Как я говорю с собой"
                                }, style = MaterialTheme.typography.headlineSmall)
                                if (current == Page.WEEK) Text("Открывай дни в любом порядке. После перерыва можно продолжить с того же места.")
                                if (items.isEmpty()) Text(if (current == Page.NOTES)
                                    "Здесь появятся записи к вечерним вопросам." else "В уроке нажми «Хочу вернуться».")
                                items.forEach { item ->
                                    OutlinedButton({ open(item.id) }, Modifier.fillMaxWidth()) {
                                        Text("День ${week.indexOf(item) + 1} · ${item.title}" +
                                            if (item.id in store.tried) " · Попробовал" else "")
                                    }
                                    if (current == Page.NOTES) Text(store.notes.getValue(item.id))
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
