package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderStore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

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

    /** Тестовый хук: возврат false имитирует ошибку удаления файла или каталога. */
    @Volatile
    internal var fileDeleteHookForTests: ((File) -> Boolean)? = null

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
        check(dao.getRealWorkoutCompletions().isEmpty() && dao.getRealWorkoutRuns().isEmpty()) {
            "История тренировок не удалена полностью."
        }
        return "История тренировок удалена. Программы, настройки и личные заметки сохранены."
    }

    private fun deleteOporaNotes(): String {
        val prefs = oporaPrefs
        val noteKeys = prefs.all.keys.filter { it.startsWith(OPORA_NOTE_PREFIX) }
        commitOrThrow(prefs) { editor ->
            noteKeys.forEach { editor.remove(it) }
        }
        check(prefs.all.keys.none { it.startsWith(OPORA_NOTE_PREFIX) }) {
            "Личные заметки «Опоры» не удалены полностью."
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
        val state = ReminderStore.load(appContext)
        check(ReminderKind.entries.none { state.config(it).enabled }) {
            "Напоминания не очищены полностью."
        }
        return "Настройки и расписания напоминаний очищены, системные будильники отменены."
    }

    /**
     * Повторяемое безопасное полное удаление. Сначала сохраняется признак незавершённой очистки,
     * затем очищаются все хранилища; при сбое признак остаётся и очистка продолжается при следующем запуске.
     */
    private suspend fun deleteAllLocalData(): String = withContext(NonCancellable) {
        markFullDeletionPending(true)
        val failures = mutableListOf<String>()
        runDeletionStep(failures, "напоминания") {
            ReminderScheduler.clearAll(appContext)
            val state = ReminderStore.load(appContext)
            check(ReminderKind.entries.none { state.config(it).enabled }) {
                "Напоминания не очищены."
            }
        }
        runDeletionStep(failures, "импортированная книга") {
            // Строгий метод не скрывает исключения и проверяет фактическое удаление записи и файла.
            storyRepository.removeImportedBookOrThrow()
        }
        runDeletionStep(failures, "база данных") {
            dao.clearAllDataAtomically()
            check(dao.getRealTrainingPlans().isEmpty()) { "Планы тренировок не удалены." }
            check(dao.getRealPlanAssignments().isEmpty()) { "Назначения планов не удалены." }
            check(dao.getRealDailyPlans().isEmpty()) { "Дневные планы не удалены." }
            check(dao.getRealDailySlots().isEmpty()) { "Слоты дня не удалены." }
            check(dao.getRealWorkoutRuns().isEmpty()) { "Попытки тренировок не удалены." }
            check(dao.getRealWorkoutCompletions().isEmpty()) { "Завершения тренировок не удалены." }
            check(dao.getAllCustomPrograms().isEmpty()) { "Пользовательские программы не удалены." }
            check(dao.getAllFreeTemplates().isEmpty()) { "Шаблоны интервалов не удалены." }
            check(dao.getActiveNovel() == null) { "Активная книга не удалена из базы." }
            check(dao.countImportedNovels() == 0 &&
                dao.countNovelChapters() == 0 &&
                dao.countNovelBlocks() == 0 &&
                dao.countNovelReadingProgress() == 0
            ) { "Связанные с книгой записи не удалены из базы." }
        }
        runDeletionStep(failures, "файлы книги") {
            clearImportedBookFiles()
        }
        runDeletionStep(failures, "настройки") {
            preferencesRepository.resetAllUserSettings()
            check(!preferencesRepository.hasStoredUserSettings()) {
                "Пользовательские настройки не сброшены полностью."
            }
        }
        runDeletionStep(failures, "материалы «Опоры»") {
            val prefs = oporaPrefs
            commitOrThrow(prefs) { editor -> editor.clear() }
            check(prefs.all.isEmpty()) { "Материалы «Опоры» не удалены." }
        }
        runDeletionStep(failures, "временные файлы и журнал восстановления") {
            cleanupTemporaryFilesAndJournal()
        }
        if (failures.isNotEmpty()) {
            throw IllegalStateException(
                "Полное удаление данных выполнено не полностью: ${failures.joinToString(", ")}. " +
                    "Признак незавершённой очистки сохранён; повторите удаление или перезапустите приложение."
            )
        }
        verifyAllLocalDataDeleted()
        markFullDeletionPending(false)
        "Все локальные пользовательские данные удалены. Защита входа и видимость данных сохранены."
    }

    /** Возобновляет прерванное полное удаление при запуске нового процесса. */
    suspend fun resumePendingFullDeletionIfNeeded(): Result<String>? {
        if (!isFullDeletionPending(appContext)) return null
        return deleteCategory(DataCategory.ALL_LOCAL_DATA)
    }

    private suspend fun runDeletionStep(
        failures: MutableList<String>,
        label: String,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: Exception) {
            failures += label
        }
    }

    private suspend fun verifyAllLocalDataDeleted() {
        check(dao.getRealTrainingPlans().isEmpty() &&
            dao.getRealPlanAssignments().isEmpty() &&
            dao.getRealDailyPlans().isEmpty() &&
            dao.getRealDailySlots().isEmpty() &&
            dao.getRealWorkoutRuns().isEmpty() &&
            dao.getRealWorkoutCompletions().isEmpty() &&
            dao.getAllCustomPrograms().isEmpty() &&
            dao.getAllFreeTemplates().isEmpty() &&
            dao.getActiveNovel() == null &&
            dao.countImportedNovels() == 0 &&
            dao.countNovelChapters() == 0 &&
            dao.countNovelBlocks() == 0 &&
            dao.countNovelReadingProgress() == 0
        ) { "В базе остались пользовательские данные." }
        check(!preferencesRepository.hasStoredUserSettings()) {
            "В настройках остались пользовательские данные."
        }
        val opora = oporaPrefs
        check(opora.all.isEmpty()) { "В материалах «Опоры» остались личные данные." }
        val reminders = ReminderStore.load(appContext)
        check(ReminderKind.entries.none { reminders.config(it).enabled } && reminders.events.isEmpty()) {
            "В напоминаниях остались пользовательские данные."
        }
        val booksDir = File(appContext.filesDir, "imported_books")
        check(!booksDir.exists() || booksDir.listFiles().isNullOrEmpty()) {
            "Файлы импортированной книги остались на диске."
        }
        val journalDir = File(appContext.filesDir, "restore_journal")
        check(!journalDir.exists()) { "Журнал восстановления остался на диске." }
        val previousJournalDir = File(appContext.filesDir, "restore_journal_previous")
        check(!previousJournalDir.exists()) { "Сохранённый предыдущий журнал восстановления остался на диске." }
        val leftoverCache = appContext.cacheDir.listFiles()?.filter { isTemporaryBackupFile(it) }.orEmpty()
        check(leftoverCache.isEmpty()) { "Временные файлы резервного копирования остались на диске." }
    }

    private fun clearImportedBookFiles() {
        val dir = File(appContext.filesDir, "imported_books")
        if (dir.exists()) {
            check(deleteDirChecked(dir)) { "Не удалось удалить файлы импортированной книги." }
        }
        check(!dir.exists() || dir.listFiles().isNullOrEmpty()) {
            "Файлы импортированной книги остались на диске."
        }
    }

    private fun cleanupTemporaryFilesAndJournal() {
        val journalDir = File(appContext.filesDir, "restore_journal")
        if (journalDir.exists()) {
            check(deleteDirChecked(journalDir)) { "Не удалось удалить устаревший журнал восстановления." }
        }
        check(!journalDir.exists()) { "Журнал восстановления остался на диске." }
        val previousJournalDir = File(appContext.filesDir, "restore_journal_previous")
        if (previousJournalDir.exists()) {
            check(deleteDirChecked(previousJournalDir)) { "Не удалось удалить сохранённый предыдущий журнал восстановления." }
        }
        check(!previousJournalDir.exists()) { "Сохранённый предыдущий журнал восстановления остался на диске." }
        val cacheChildren = appContext.cacheDir.listFiles().orEmpty()
        var deletedAll = true
        for (file in cacheChildren) {
            if (isTemporaryBackupFile(file)) {
                if (!deleteDirChecked(file)) deletedAll = false
            }
        }
        check(deletedAll) { "Не удалось удалить временные файлы резервного копирования." }
    }

    private fun isTemporaryBackupFile(file: File): Boolean =
        file.name.startsWith("velaris_backup_plain_") ||
            file.name.startsWith("velaris_decrypted_") ||
            file.name.startsWith("velaris_restore_work_")

    private fun deleteDirChecked(file: File): Boolean {
        if (!file.exists()) return true
        if (file.isDirectory) {
            val children = file.listFiles()
            if (children == null) return false
            for (child in children) {
                if (!deleteDirChecked(child)) return false
            }
        }
        val hook = fileDeleteHookForTests
        if (hook != null && !hook(file)) return false
        val deleted = file.delete()
        return deleted && !file.exists()
    }

    private fun markFullDeletionPending(pending: Boolean) {
        val prefs = appContext.getSharedPreferences(CLEANUP_PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.edit().putBoolean(KEY_FULL_DELETE_PENDING, pending).commit()
        check(saved) { "Не удалось сохранить признак незавершённой очистки данных." }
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

        private const val CLEANUP_PREFS_NAME = "velaris_data_cleanup"
        private const val KEY_FULL_DELETE_PENDING = "full_delete_pending"

        fun isFullDeletionPending(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(CLEANUP_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_FULL_DELETE_PENDING, false)
    }
}
