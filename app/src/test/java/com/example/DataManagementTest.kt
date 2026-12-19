package com.example

import android.app.AlarmManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCreationOptions
import com.example.data.BackupRestoreManager
import com.example.data.BenchSignalSettings
import com.example.data.CustomProgramEntity
import com.example.data.DataCategory
import com.example.data.DataManagementManager
import com.example.data.DailyPlanEntity
import com.example.data.DailySlotEntity
import com.example.data.FreeIntervalTemplateEntity
import com.example.data.PlanAssignmentEntity
import com.example.data.PreferencesRepository
import com.example.data.StoryRepository
import com.example.data.TrainingPlanEntity
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.domain.SystemTimeProvider
import com.example.domain.VibrationProfile
import com.example.reminders.ReminderConfig
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderState
import com.example.reminders.ReminderStore
import com.example.security.AppLockSession
import com.example.security.AppLockTimeout
import com.example.security.AppSecuritySettings
import com.example.security.AppSecurityStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DataManagementTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: VelarisDatabase
    private lateinit var prefsStore: DataStore<Preferences>
    private lateinit var prefs: PreferencesRepository
    private lateinit var scope: CoroutineScope
    private lateinit var prefsFile: File
    private lateinit var storyRepo: StoryRepository
    private lateinit var manager: DataManagementManager

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, VelarisDatabase::class.java)
            .allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        prefsFile = File(context.cacheDir, "data-mgmt-${System.nanoTime()}.preferences_pb")
        prefsStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        prefs = PreferencesRepository(prefsStore)
        storyRepo = StoryRepository(context, db.velarisDao(), SystemTimeProvider())
        manager = DataManagementManager(context, db.velarisDao(), prefs, storyRepo)
        File(context.filesDir, "imported_books").deleteRecursively()
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(AppSecurityStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("velaris_data_cleanup", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "restore_journal").deleteRecursively()
        AppSecurityStore.resetInMemoryForTests()
        AppLockSession.resetProcessForTests()
    }

    @After fun close() {
        db.close()
        scope.cancel()
        prefsFile.delete()
    }

    private suspend fun seedAll() {
        val dao = db.velarisDao()
        dao.insertTrainingPlans(listOf(TrainingPlanEntity("plan_1", 1, "План", "Личный", "2026-11-07", false)))
        dao.upsertPlanAssignments(listOf(
            PlanAssignmentEntity("assign_1", "plan_1", 1, "MORNING", 1, "Утро", 1000, 1000, 10, false)
        ))
        dao.insertDailyPlans(listOf(DailyPlanEntity("daily_1", "2026-11-07", "plan_1", 1, false)))
        dao.insertDailySlots(listOf(
            DailySlotEntity("slot_1", "daily_1", "2026-11-07", "assign_1", "MORNING", 1,
                "Утро", 1000, 1000, 10, true, false)
        ))
        dao.insertWorkoutCompletions(listOf(
            WorkoutCompletionEntity("run_1", "slot_1", "2026-11-07", 1000L, null, false)
        ))
        dao.upsertCustomProgram(CustomProgramEntity("custom_1", "Моя программа"))
        dao.upsertFreeTemplate(FreeIntervalTemplateEntity(slotIndex = 1, name = "Интервал", isConfigured = true,
            contractionSec = 5, relaxationSec = 5))
        storyRepo.importNeutralTestSample()
        prefs.updateSettings(BenchSignalSettings(
            soundEnabled = false,
            themeId = com.example.ui.theme.VelarisThemeId.SKY,
            vibrationProfile = VibrationProfile.STRONG,
            unlockedPsychologyTilesCount = 12,
            favoritePsychologyTiles = setOf(1, 7),
            lastPsychologyUnlockDate = "2026-11-07",
        ))
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit()
            .putString("current", "opora-5")
            .putStringSet("favorites", setOf("opora-1", "opora-3"))
            .putStringSet("tried", setOf("opora-2"))
            .putString("note_opora-5", "личная заметка")
            .putString("note_opora-2", "вторая заметка")
            .commit()
        ReminderStore.save(context, ReminderState.defaults()
            .withConfig(ReminderConfig(ReminderKind.TRAINING_MORNING, enabled = true, hour = 8, minute = 0))
            .copy(quiet = com.example.reminders.QuietHours(enabled = true, startHour = 22, endHour = 7)))
        ReminderScheduler.rescheduleAll(context)
    }

    @Test fun workoutHistoryDeletionKeepsProgramsAndOtherCategories() = runBlocking {
        seedAll()
        assertNotNull(db.velarisDao().getActiveNovel())
        assertTrue(db.velarisDao().getRealWorkoutCompletions().isNotEmpty())
        val result = manager.deleteCategory(DataCategory.WORKOUT_HISTORY)
        assertTrue(result.isSuccess)
        val dao = db.velarisDao()
        assertTrue(dao.getRealWorkoutCompletions().isEmpty())
        assertTrue(dao.getRealWorkoutRuns().isEmpty())
        assertTrue(dao.getRealDailyPlans().isEmpty())
        assertTrue(dao.getRealDailySlots().isEmpty())
        assertEquals("Программы не удаляются при очистке истории",
            listOf("custom_1"), dao.getAllCustomPrograms().map { it.id })
        assertEquals(listOf("plan_1"), dao.getRealTrainingPlans().map { it.id })
        assertEquals(1, dao.getRealPlanAssignments().size)
        assertTrue(dao.getAllFreeTemplates().isNotEmpty())
        assertNotNull(dao.getActiveNovel())
        assertNotNull(storyRepo.readStoredOriginalBytes())
        assertEquals("личная заметка",
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-5", null))
        assertFalse(prefs.signalSettingsFlow.first().soundEnabled)
        assertTrue(ReminderStore.load(context).config(ReminderKind.TRAINING_MORNING).enabled)
    }

    @Test fun oporaNotesDeletionKeepsProgressAndAllOtherData() = runBlocking {
        seedAll()
        assertTrue(manager.deleteCategory(DataCategory.OPORA_NOTES).isSuccess)
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        assertNull(opora.getString("note_opora-5", null))
        assertNull(opora.getString("note_opora-2", null))
        assertEquals("opora-5", opora.getString("current", null))
        assertEquals(setOf("opora-1", "opora-3"), opora.getStringSet("favorites", null))
        assertEquals(setOf("opora-2"), opora.getStringSet("tried", null))
        assertEquals(12, prefs.signalSettingsFlow.first().unlockedPsychologyTilesCount)
        assertEquals(1, db.velarisDao().getRealWorkoutCompletions().size)
        assertNotNull(storyRepo.readStoredOriginalBytes())
        assertTrue(ReminderStore.load(context).config(ReminderKind.TRAINING_MORNING).enabled)
    }

    @Test fun oporaProgressResetKeepsNotesAndOtherData() = runBlocking {
        seedAll()
        assertTrue(manager.deleteCategory(DataCategory.OPORA_PROGRESS).isSuccess)
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        assertNull(opora.getString("current", null))
        assertNull(opora.getStringSet("favorites", null))
        assertNull(opora.getStringSet("tried", null))
        assertEquals("Заметки не удаляются при сбросе прогресса",
            "личная заметка", opora.getString("note_opora-5", null))
        assertEquals("вторая заметка", opora.getString("note_opora-2", null))
        val settings = prefs.signalSettingsFlow.first()
        assertEquals(3, settings.unlockedPsychologyTilesCount)
        assertEquals(1, settings.pinnedPsychologyTileNumber)
        assertEquals(setOf(1), settings.favoritePsychologyTiles)
        assertTrue(settings.readPsychologyTiles.isEmpty())
        assertFalse("Остальные настройки не сбрасываются", settings.soundEnabled)
        assertEquals(com.example.ui.theme.VelarisThemeId.SKY, settings.themeId)
        assertEquals(1, db.velarisDao().getRealWorkoutCompletions().size)
        assertNotNull(storyRepo.readStoredOriginalBytes())
    }

    @Test fun reminderCleanupCancelsAlarmsAndKeepsOtherCategories() = runBlocking {
        seedAll()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isNotEmpty())
        assertTrue(manager.deleteCategory(DataCategory.REMINDERS).isSuccess)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
        val defaults = ReminderStore.load(context)
        assertTrue(ReminderKind.entries.none { defaults.config(it).enabled })
        assertFalse(defaults.quiet.enabled)
        assertEquals(1, db.velarisDao().getRealWorkoutCompletions().size)
        assertEquals("личная заметка",
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-5", null))
        assertFalse(prefs.signalSettingsFlow.first().soundEnabled)
        assertNotNull(storyRepo.readStoredOriginalBytes())
    }

    @Test fun allLocalDataDeletionClearsEverythingExceptSecurityProtection() = runBlocking {
        seedAll()
        AppSecurityStore.init(context)
        AppSecurityStore.setLockEnabled(true)
        AppSecurityStore.setAutoLockTimeoutSeconds(AppLockTimeout.MINUTES_5.seconds)
        AppSecurityStore.setHideRecentApps(true)
        AppSecurityStore.setBlockScreenshots(true)
        assertTrue(File(context.filesDir, "imported_books/active_novel_source.md").exists())

        val allDeleted = manager.deleteCategory(DataCategory.ALL_LOCAL_DATA)
        assertTrue("Полное удаление должно завершиться: ${allDeleted.exceptionOrNull()}", allDeleted.isSuccess)
        val dao = db.velarisDao()
        assertTrue(dao.getRealTrainingPlans().isEmpty())
        assertTrue(dao.getRealPlanAssignments().isEmpty())
        assertTrue(dao.getRealDailyPlans().isEmpty())
        assertTrue(dao.getRealDailySlots().isEmpty())
        assertTrue(dao.getRealWorkoutRuns().isEmpty())
        assertTrue(dao.getRealWorkoutCompletions().isEmpty())
        assertTrue(dao.getAllCustomPrograms().isEmpty())
        assertTrue(dao.getAllFreeTemplates().isEmpty())
        assertNull(dao.getActiveNovel())
        assertFalse(File(context.filesDir, "imported_books/active_novel_source.md").exists())
        val defaults = prefs.signalSettingsFlow.first()
        assertTrue(defaults.soundEnabled)
        assertEquals("DAWN", defaults.themeId.name)
        assertTrue(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue(ReminderKind.entries.none { ReminderStore.load(context).config(it).enabled })
        assertTrue(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())

        val security = AppSecurityStore.current()
        assertTrue("Защита входа сохраняется при полной очистке", security.lockEnabled)
        assertEquals(300, security.autoLockTimeoutSeconds)
        assertTrue(security.hideRecentApps)
        assertTrue(security.blockScreenshots)
        assertEquals(AppLockTimeout.MINUTES_5, AppLockTimeout.fromSeconds(security.autoLockTimeoutSeconds))
    }

    @Test fun securitySettingsStorePersistsAndDefaultsOff() {
        AppSecurityStore.init(context)
        val initial = AppSecurityStore.current()
        assertFalse(initial.lockEnabled)
        assertEquals(60, initial.autoLockTimeoutSeconds)
        assertFalse(initial.hideRecentApps)
        assertFalse(initial.blockScreenshots)
        AppSecurityStore.setLockEnabled(true)
        AppSecurityStore.setAutoLockTimeoutSeconds(123)
        AppSecurityStore.setHideRecentApps(true)
        AppSecurityStore.setBlockScreenshots(true)
        val normalized = AppSecurityStore.current()
        assertTrue(normalized.lockEnabled)
        assertEquals("Недопустимый интервал приводится к 1 минуте", 60, normalized.autoLockTimeoutSeconds)
        assertTrue(normalized.hideRecentApps)
        assertTrue(normalized.blockScreenshots)
        // Значения переживают переинициализацию (как после перезапуска процесса).
        AppSecurityStore.resetInMemoryForTests()
        AppSecurityStore.init(context)
        assertTrue(AppSecurityStore.current().lockEnabled)
        assertEquals(60, AppSecurityStore.current().autoLockTimeoutSeconds)
        AppLockSession.resetForTests(AppSecuritySettings(lockEnabled = true))
        assertTrue("Новый процесс с включённой защитой стартует заблокированным", AppLockSession.locked.value)
    }

    @Test fun fullDeletionRemovesStaleJournalAndCacheSoOldDataCannotReturn() = runBlocking {
        seedAll()
        val clock = SystemTimeProvider()
        val backupManager = BackupRestoreManager(context, db.velarisDao(), prefs, storyRepo, clock)
        val archive = ByteArrayOutputStream().also { out ->
            backupManager.createBackup(out, options = BackupCreationOptions()).getOrThrow()
        }.toByteArray()
        val crashing = BackupRestoreManager(context, db.velarisDao(), prefs, storyRepo, clock)
        crashing.afterExternalWritesHookForTests = { throw Error("simulated process death") }
        try {
            crashing.restoreBackup(ByteArrayInputStream(archive), false)
        } catch (_: Error) {
            // Журнал с прежними личными данными остался на диске.
        } finally {
            crashing.afterExternalWritesHookForTests = null
        }
        val journalFile = File(context.filesDir, "restore_journal/journal.json")
        assertTrue("Журнал восстановления создан до удаления данных", journalFile.isFile)
        val tempDir = File(context.cacheDir, "velaris_restore_work_stale")
        tempDir.mkdirs()
        File(tempDir, "book_source.md").writeText("временная копия книги")
        val cacheTemp = File(context.cacheDir, "velaris_decrypted_stale.zip")
        cacheTemp.writeText("временный расшифрованный архив")

        AppSecurityStore.init(context)
        AppSecurityStore.setLockEnabled(true)
        AppSecurityStore.setHideRecentApps(true)
        val deleted = manager.deleteCategory(DataCategory.ALL_LOCAL_DATA)
        assertTrue("Удаление: ${deleted.exceptionOrNull()}", deleted.isSuccess)

        assertFalse("Устаревший журнал не должен пережить полное удаление", journalFile.exists())
        assertFalse(File(context.filesDir, "restore_journal").exists())
        assertFalse(tempDir.exists())
        assertFalse(cacheTemp.exists())
        assertFalse(DataManagementManager.isFullDeletionPending(context))
        val recovery = backupManager.recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.NONE, recovery.status)
        assertTrue("Старые данные не восстанавливаются из устаревшего журнала",
            db.velarisDao().getRealTrainingPlans().isEmpty())
        assertTrue(db.velarisDao().getRealWorkoutCompletions().isEmpty())
        assertNull(db.velarisDao().getActiveNovel())
        assertNull(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-5", null))
        assertTrue(AppSecurityStore.current().lockEnabled)
    }

    @Test fun fullDeletionPartialFailureKeepsMarkerAndResumesAfterRestart() = runBlocking {
        seedAll()
        AppSecurityStore.init(context)
        AppSecurityStore.setBlockScreenshots(true)
        val booksDir = File(context.filesDir, "imported_books")
        val extra = File(booksDir, "extra.tmp").apply { writeText("остаток") }
        val blocked = manager
        blocked.fileDeleteHookForTests = { file -> file.name != "extra.tmp" }
        val first = blocked.deleteCategory(DataCategory.ALL_LOCAL_DATA)
        blocked.fileDeleteHookForTests = null
        assertTrue("Частичный сбой должен быть возвращён как ошибка", first.isFailure)
        assertTrue("Признак незавершённой очистки сохранён", DataManagementManager.isFullDeletionPending(context))
        assertTrue("Неудалённый остаток ещё существует", extra.exists())
        assertTrue("Данные, которые удалось удалить, не остаются",
            db.velarisDao().getRealTrainingPlans().isEmpty())
        assertTrue(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).all.isEmpty())
        assertTrue("Защита входа сохраняется при частичном удалении", AppSecurityStore.current().blockScreenshots)

        // Имитация нового процесса: новый экземпляр менеджера продолжает безопасную очистку.
        val resumed = DataManagementManager(context, db.velarisDao(), prefs, storyRepo)
            .resumePendingFullDeletionIfNeeded()
        assertNotNull(resumed)
        assertTrue("Повтор после перезапуска: ${resumed?.exceptionOrNull()}", resumed?.isSuccess == true)
        assertFalse(extra.exists())
        assertFalse(booksDir.exists())
        assertFalse(DataManagementManager.isFullDeletionPending(context))
        assertTrue(AppSecurityStore.current().blockScreenshots)
    }

    @Test fun fullDeletionReportsImportedBookFailureAndCanBeRetried() = runBlocking {
        seedAll()
        val novel = db.velarisDao().getActiveNovel()!!
        val blockedDir = File(context.filesDir, "blocked_book_dir").apply { mkdirs() }
        val inside = File(blockedDir, "non_empty.txt").apply { writeText("незавершённая книга") }
        db.velarisDao().upsertImportedNovel(novel.copy(internalFilePath = blockedDir.absolutePath))

        val failed = manager.deleteCategory(DataCategory.ALL_LOCAL_DATA)
        assertTrue(failed.isFailure)
        assertTrue("Ошибка книги не потеряна: ${failed.exceptionOrNull()?.message}",
            failed.exceptionOrNull()?.message.orEmpty().contains("импортированная книга"))
        assertTrue(DataManagementManager.isFullDeletionPending(context))

        // Убираем причину сбоя и повторяем очистку через новый запуск.
        inside.delete()
        blockedDir.delete()
        val resumed = DataManagementManager(context, db.velarisDao(), prefs, storyRepo)
            .resumePendingFullDeletionIfNeeded()
        assertTrue("Повторное удаление: ${resumed?.exceptionOrNull()}", resumed?.isSuccess == true)
        assertFalse(DataManagementManager.isFullDeletionPending(context))
        assertNull(db.velarisDao().getActiveNovel())
    }
}
