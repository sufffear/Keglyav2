package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun OporaReading(
    lesson: Lesson,
    store: OporaStore,
    eveningOnly: Boolean,
    nextLabel: String?,
    onNext: () -> Unit,
) {
    var expanded by remember(lesson.id) { mutableStateOf(false) }
    var draft by remember(lesson.id) { mutableStateOf<String?>(null) }
    val saved = store.notes[lesson.id].orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!eveningOnly) {
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
            Text(lesson.scene, style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Свернуть разбор" else "Как это устроено")
            }
            if (expanded) {
                Text(lesson.insight, style = MaterialTheme.typography.bodyLarge)
                val day = lesson.id.substringAfterLast('-').toInt()
                val source = when (day) {
                    1, 5, in 15..21, in 50..56 -> "CCI · Improving Self-Esteem"
                    6, in 43..49 -> "ВОЗ · Первая психологическая помощь, раздел «Слушать»"
                    in 22..42 -> "CCI · Assert Yourself!"
                    else -> "CCI · From Self-Criticism to Self-Kindness"
                }
                Text("Для чтения: $source", style = MaterialTheme.typography.bodyMedium)
            }
            Section("Практика", lesson.practice)
            Section("Что сказать другу", lesson.support)
        }
        if (eveningOnly) Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
        Text("Вечернее размышление", style = MaterialTheme.typography.titleMedium)
        Text(lesson.evening, style = MaterialTheme.typography.bodyLarge)
        if (draft != null) {
            OutlinedTextField(
                value = draft.orEmpty(),
                onValueChange = { draft = it },
                label = { Text("Заметка") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    store.saveNote(lesson.id, draft.orEmpty().trim())
                    draft = null
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сохранить")
            }
            OutlinedButton(onClick = { draft = null }, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
        } else {
            if (saved.isNotBlank()) Text(saved, style = MaterialTheme.typography.bodyLarge)
            OutlinedButton(onClick = { draft = saved }, modifier = Modifier.fillMaxWidth()) {
                Text(if (saved.isBlank()) "Добавить заметку" else "Изменить заметку")
            }
            if (saved.isNotBlank()) {
                TextButton(onClick = { store.saveNote(lesson.id, "") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Удалить заметку")
                }
            }
        }
        val favorite = lesson.id in store.favorites
        OutlinedButton(onClick = { store.toggleFavorite(lesson.id) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (favorite) "Убрать из сохранённого" else "Хочу вернуться")
        }
        if (lesson.id !in store.tried) {
            OutlinedButton(onClick = { store.markTried(lesson.id) }, modifier = Modifier.fillMaxWidth()) {
                Text("Попробовал")
            }
        }
        if (nextLabel != null) Button(onClick = onNext, modifier = Modifier.fillMaxWidth().testTag("opora_next")) { Text(nextLabel) }
    }
}

@Composable
private fun Section(title: String, text: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(text, style = MaterialTheme.typography.bodyLarge)
}
