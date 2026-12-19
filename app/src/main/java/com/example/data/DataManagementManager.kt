package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.reminders.ReminderScheduler
import kotlinx.coroutines.flow.first

enum class DataCategory(val id: String) {
    WORKOUT_HISTORY("workout_history"),
    OPORA_NOTES("opora_notes"),
    OPORA_PROGRESS("opora_progress"),
    REMINDERS("reminders"),
    ALL_LOCAL_DATA("all_local_data");

    val requiresStrongConfirmation: Boolean get() = this == ALL_LOCAL_DATA
}

/**
 * Независимое удаление категорий личных данных.
 * Демонстрационные и встроенные данные не затрагиваются точечными операциями;
 * пользовательские программы и заметки сохраняются при очистке только истории или прогресса.
 */
class DataManagementManager(
    private val context: Context,
    private val dao: VelarisDao,
    private val preferencesRepository: PreferencesRepository,
    private val storyRepository: StoryRepository,
) {
    private val appContext = context.applicationContext
    private val oporaPrefs: SharedPreferences
        get() = appContext.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun deleteCategory(category: DataCategory): Result<String> = runCatching {
        when (category) {
            DataCategory.WORKOUT_HISTORY -> deleteWorkoutHistory()
            DataCategory.OPORA_NOTES -> deleteOporaNotes()
            DataCategory.OPORA_PROGRESS -> resetOporaProgress()
            DataCategory.REMINDERS -> clearReminders()
            DataCategory.ALL_LOCAL_DATA -> deleteAllLocalData()
        }
    }

    private suspend fun deleteWorkoutHistory(): String {
        dao.clearWorkoutHistoryAtomically()
        return "История тренировок удалена. Программы, настройки и личные заметки сохранены."
    }

    private fun deleteOporaNotes(): String {
        val prefs = oporaPrefs
        val noteKeys = prefs.all.keys.filter { it.startsWith(OPORA_NOTE_PREFIX) }
        commitOrThrow(prefs) { editor ->
            noteKeys.forEach { editor.remove(it) }
        }
        return "Личные заметки «Опоры» удалены. Прогресс курса сохранён."
    }

    private suspend fun resetOporaProgress(): String {
        val prefs = oporaPrefs
        commitOrThrow(prefs) { editor ->
            editor.remove(OPORA_KEY_CURRENT)
            editor.remove(OPORA_KEY_FAVORITES)
            editor.remove(OPORA_KEY_TRIED)
        }
        val current = preferencesRepository.signalSettingsFlow.first()
        preferencesRepository.updateSettings(
            current.copy(
                unlockedPsychologyTilesCount = 3,
                lastPsychologyUnlockDate = "",
                pinnedPsychologyTileNumber = 1,
                favoritePsychologyTiles = setOf(1),
                readPsychologyTiles = emptySet(),
            )
        )
        return "Прогресс «Опоры» сброшен. Личные заметки и остальные настройки сохранены."
    }

    private fun clearReminders(): String {
        ReminderScheduler.clearAll(appContext)
        return "Настройки и расписания напоминаний очищены, системные будильники отменены."
    }

    private suspend fun deleteAllLocalData(): String {
        val errors = mutableListOf<String>()
        runCatching { ReminderScheduler.clearAll(appContext) }.onFailure { errors += "напоминания" }
        runCatching { dao.clearAllDataAtomically() }.onFailure { errors += "база данных"; throw it }
        runCatching { clearImportedBookFiles() }.onFailure { errors += "файл книги" }
        runCatching { preferencesRepository.resetAllUserSettings() }.onFailure { errors += "настройки" }
        runCatching {
            val prefs = oporaPrefs
            commitOrThrow(prefs) { it.clear() }
        }.onFailure { errors += "материалы «Опоры»" }
        runCatching { storyRepository.removeImportedBook() }
        if (errors.isNotEmpty()) {
            throw IllegalStateException("Не удалось полностью удалить: ${errors.joinToString(", ")}.")
        }
        return "Все локальные пользовательские данные удалены. Защита входа и видимость данных сохранены."
    }

    private fun clearImportedBookFiles() {
        val dir = java.io.File(appContext.filesDir, "imported_books")
        if (dir.exists()) {
            dir.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        }
    }

    private fun commitOrThrow(prefs: SharedPreferences, action: (SharedPreferences.Editor) -> Unit) {
        val editor = prefs.edit()
        action(editor)
        check(editor.commit()) { "Не удалось сохранить изменения локальных данных." }
    }

    companion object {
        const val OPORA_PREFS_NAME = "opora_week"
        const val OPORA_NOTE_PREFIX = "note_"
        const val OPORA_KEY_CURRENT = "current"
        const val OPORA_KEY_FAVORITES = "favorites"
        const val OPORA_KEY_TRIED = "tried"
    }
}
