package com.example.ui

import android.content.SharedPreferences
import androidx.compose.runtime.*

internal class OporaStore(private val prefs: SharedPreferences, lessons: List<Lesson>) {
    private val valid = lessons.map { it.id }.toSet()
    var currentId by mutableStateOf(prefs.getString("current", null)?.takeIf { it in valid } ?: "opora-1")
        private set
    var favorites by mutableStateOf<Set<String>>(
        prefs.getStringSet("favorites", emptySet()).orEmpty().filterTo(mutableSetOf()) { it in valid }
    )
        private set
    var tried by mutableStateOf<Set<String>>(
        prefs.getStringSet("tried", emptySet()).orEmpty().filterTo(mutableSetOf()) { it in valid }
    )
        private set
    var notes by mutableStateOf<Map<String, String>>(
        lessons.mapNotNull { lesson ->
            prefs.getString("note_${lesson.id}", null)?.let { lesson.id to it }
        }.toMap()
    )
        private set

    fun open(id: String) {
        if (id !in valid) return
        currentId = id
        prefs.edit().putString("current", id).apply()
    }

    fun toggleFavorite(id: String) {
        if (id !in valid) return
        favorites = if (id in favorites) favorites - id else favorites + id
        prefs.edit().putStringSet("favorites", favorites).apply()
    }

    fun markTried(id: String) {
        if (id !in valid || id in tried) return
        tried = tried + id
        prefs.edit().putStringSet("tried", tried).apply()
    }

    fun saveNote(id: String, text: String) {
        if (id !in valid) return
        val note = text.takeUnless { it.isBlank() }
        notes = if (note == null) notes - id else notes + (id to note)
        prefs.edit().putString("note_$id", note).apply()
    }
}
