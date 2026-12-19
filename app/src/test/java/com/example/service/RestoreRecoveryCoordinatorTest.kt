package com.example.service

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCreationOptions
import com.example.data.BackupRestoreManager
import com.example.data.BenchSignalSettings
import com.example.data.DataCategory
import com.example.data.PreferencesRepository
import com.example.data.StoryRepository
import com.example.data.TrainingPlanEntity
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.domain.SystemTimeProvider
import com.example.reminders.ReminderConfig
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderReceiver
import com.example.reminders.ReminderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class RestoreRecoveryCoordinatorTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val journalDir: File get() = File(context.filesDir, "restore_journal")
    private val targetBook: File get() = File(context.filesDir, "imported_books/active_novel_source.md")

    @Before fun setUp() {
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("velaris_data_cleanup", Context.MODE_PRIVATE).edit().clear().commit()
        journalDir.deleteRecursively()
        File(context.filesDir, "imported_books").deleteRecursively()
    }

    @After fun tearDown() {
        journalDir.deleteRecursively()
        File(context.filesDir, "imported_books").deleteRecursively()
    }

    private suspend fun waitForRecovery(): RestoreRecoveryState {
        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline) {
            val state = BenchSessionCoordinator.restoreRecoveryState.value
            if (state == RestoreRecoveryState.COMPLETED || state == RestoreRecoveryState.REQUIRES_ATTENTION) {
                return state
            }
            withContext(Dispatchers.IO) { delay(20) }
        }
        error("Восстановление не завершилось: ${BenchSessionCoordinator.restoreRecoveryState.value}")
    }

    @Test fun interruptedRestoreBlocksWritesAndSafeRetryCompletesAfterRepair() = runBlocking {
        val db = VelarisDatabase.getInstance(context)
        val prefs = PreferencesRepository(context)
        val dao = db.velarisDao()
        withContext(Dispatchers.IO) {
            // Данные устройства до восстановления.
            dao.insertTrainingPlans(listOf(
                TrainingPlanEntity("device_plan", 1, "Устройство", "Личный", "2026-11-07", false)
            ))
            dao.insertWorkoutCompletions(listOf(
                WorkoutCompletionEntity("run_device", "slot_device", "2026-11-07", 1000L, null, false)
            ))
        }
        prefs.updateSettings(BenchSignalSettings(soundEnabled = false, showBreathHints = true))
        targetBook.parentFile?.mkdirs()
        targetBook.writeText("книга устройства")
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit()
            .putString("note_opora-5", "заметка устройства")
            .putString("current", "opora-5")
            .commit()

        // Создаём валидный журнал прерванного восстановления (падение до изменения данных).
        val manager = BackupRestoreManager(
            context, dao, prefs, StoryRepository(context, dao, SystemTimeProvider()), SystemTimeProvider()
        )
        val archive = ByteArrayOutputStream().also { out ->
            manager.createBackup(out, options = BackupCreationOptions()).getOrThrow()
        }.toByteArray()
        withContext(Dispatchers.IO) {
            dao.clearAllDataAtomically()
            dao.insertTrainingPlans(listOf(
                TrainingPlanEntity("device_plan", 1, "Устройство", "Личный", "2026-11-07", false)
            ))
        }
        val crashing = BackupRestoreManager(
            context, dao, prefs, StoryRepository(context, dao, SystemTimeProvider()), SystemTimeProvider()
        )
        crashing.beforeApplyHookForTests = { throw Error("simulated process death") }
        try {
            crashing.restoreBackup(ByteArrayInputStream(archive), false)
        } catch (_: Error) {
            // Ожидаемое завершение процесса до изменения данных.
        } finally {
            crashing.beforeApplyHookForTests = null
        }
        assertTrue(File(journalDir, "journal.json").isFile)
        val journalBook = File(journalDir, "book_source.bin")
        assertTrue(journalBook.isFile)
        val savedBook = journalBook.readBytes()
        assertTrue("Сохранённая книга удалена для имитации неполного журнала", journalBook.delete())

        BenchSessionCoordinator.ensureInitialized(context)
        assertEquals(RestoreRecoveryState.REQUIRES_ATTENTION, waitForRecovery())
        assertNotNull(BenchSessionCoordinator.restoreRecoveryMessage.value)
        assertTrue(BenchSessionCoordinator.isRestoreRecoveryPending())
        assertTrue("Неполный журнал сохраняется для повторного восстановления",
            File(journalDir, "journal.json").isFile)
        assertTrue("Файл книги не удаляется при неполном журнале", targetBook.isFile)
        assertEquals("книга устройства", targetBook.readText())

        // Пока восстановление не разрешено, операции записи заблокированы.
        val settingsBefore = BenchSessionCoordinator.settings.value.soundEnabled
        BenchSessionCoordinator.updateSettings { it.copy(soundEnabled = !settingsBefore) }
        assertEquals(settingsBefore, BenchSessionCoordinator.settings.value.soundEnabled)
        assertFalse(BenchSessionCoordinator.startDemoSession())
        assertFalse(BenchSessionCoordinator.engineSnapshot.value.isActiveOrPaused)
        val backupResult = BenchSessionCoordinator.createBackupDirect(ByteArrayOutputStream())
        assertTrue(backupResult.isFailure)
        assertTrue(backupResult.exceptionOrNull()?.message.orEmpty().contains("восстановлен"))
        BenchSessionCoordinator.deleteUserData(DataCategory.OPORA_NOTES, authorized = true)
        assertNotNull(BenchSessionCoordinator.dataOperationError.value)
        assertEquals("заметка устройства",
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-5", null))

        // Бесконечных автоматических повторов нет: состояние остаётся REQUIRES_ATTENTION.
        withContext(Dispatchers.IO) { delay(150) }
        assertEquals(RestoreRecoveryState.REQUIRES_ATTENTION, BenchSessionCoordinator.restoreRecoveryState.value)

        // После устранения причины неполноты пользователь нажимает «Повторить восстановление».
        journalBook.writeBytes(savedBook)
        BenchSessionCoordinator.retryRestoreRecovery()
        assertEquals(RestoreRecoveryState.COMPLETED, waitForRecovery())
        val initDeadline = System.currentTimeMillis() + 8_000L
        while (!BenchSessionCoordinator.isInitialDataLoadedForTests() && System.currentTimeMillis() < initDeadline) {
            withContext(Dispatchers.IO) { delay(20) }
        }
        assertTrue("Начальные данные должны загрузиться после восстановления",
            BenchSessionCoordinator.isInitialDataLoadedForTests())
        assertFalse(BenchSessionCoordinator.isRestoreRecoveryPending())
        assertFalse(journalDir.exists())
        val restoredPlans = withContext(Dispatchers.IO) { dao.getRealTrainingPlans().map { it.id } }
        assertTrue("Данные устройства восстановлены: $restoredPlans", restoredPlans.contains("device_plan"))
        assertFalse("Данные из архива не должны были примениться", restoredPlans.contains("archive_plan"))
        assertTrue(targetBook.isFile)

        // После завершения восстановления обычные операции снова доступны.
        val now = BenchSessionCoordinator.settings.value.soundEnabled
        BenchSessionCoordinator.updateSettings { it.copy(soundEnabled = !now) }
        assertEquals(!now, BenchSessionCoordinator.settings.value.soundEnabled)
        assertEquals(RestoreRecoveryState.COMPLETED, BenchSessionCoordinator.restoreRecoveryState.value)

        // Признак полной очистки, оставшийся после сбоя, также возобновляется при запуске.
        targetBook.writeText("удаляемая книга")
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit()
            .putString("note_opora-5", "удаляемая заметка").commit()
        context.getSharedPreferences("velaris_data_cleanup", Context.MODE_PRIVATE).edit()
            .putBoolean("full_delete_pending", true).commit()
        val resumed = withContext(Dispatchers.IO) { BenchSessionCoordinator.runStartupRecoveryForTests() }
        assertTrue("message=${BenchSessionCoordinator.restoreRecoveryMessage.value}", resumed)
        assertFalse(File(context.filesDir, "imported_books").exists())
        assertTrue(withContext(Dispatchers.IO) { dao.getRealTrainingPlans().isEmpty() })
        assertTrue(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).all.isEmpty())
        assertFalse(com.example.data.DataManagementManager.isFullDeletionPending(context))

        // --- Этап 5.1: выбор другой копии, аварийное сохранение и полный сброс из состояния внимания ---
        val prefsRepository = PreferencesRepository(context)
        val storyRepository = StoryRepository(context, dao, SystemTimeProvider())
        val localManager = BackupRestoreManager(
            context, dao, prefsRepository, storyRepository, SystemTimeProvider()
        )
        suspend fun writeDamagedJournal() {
            journalDir.deleteRecursively()
            journalDir.mkdirs()
            File(journalDir, "journal.json").writeText("{повреждённый журнал")
        }
        suspend fun enterAttention() {
            writeDamagedJournal()
            val ready = withContext(Dispatchers.IO) { BenchSessionCoordinator.runStartupRecoveryForTests() }
            assertFalse("Повреждённый журнал должен требовать внимания", ready)
            assertEquals(RestoreRecoveryState.REQUIRES_ATTENTION, BenchSessionCoordinator.restoreRecoveryState.value)
            assertEquals(RestoreRecoveryIssue.RESTORE_JOURNAL, BenchSessionCoordinator.restoreRecoveryIssue.value)
        }
        enterAttention()
        val emergencyOut = ByteArrayOutputStream()
        val emergencyResult = BenchSessionCoordinator.createRecoveryBackupDirect(emergencyOut)
        assertTrue("${emergencyResult.exceptionOrNull()}", emergencyResult.isSuccess)
        assertTrue("Аварийная копия должна быть явно помечена неполной", emergencyResult.getOrThrow().isEmergency)
        assertTrue(emergencyResult.getOrThrow().emergencyIncomplete)
        assertTrue(emergencyResult.getOrThrow().emergencyWarnings.isNotEmpty())

        // Проверяем выбранную копию до изменения данных, затем заменяем повреждённый журнал.
        withContext(Dispatchers.IO) {
            dao.clearAllDataAtomically()
            dao.insertTrainingPlans(listOf(
                TrainingPlanEntity("alternative_plan", 1, "Выбранная", "Личный", "2026-11-07", false)
            ))
        }
        val alternativeOut = ByteArrayOutputStream()
        localManager.createBackup(alternativeOut, options = BackupCreationOptions()).getOrThrow()
        val alternativeArchive = alternativeOut.toByteArray()
        withContext(Dispatchers.IO) {
            dao.clearAllDataAtomically()
            dao.insertTrainingPlans(listOf(
                TrainingPlanEntity("device_plan_before_alt", 1, "Устройство", "Личный", "2026-11-07", false)
            ))
        }
        // Повреждённый журнал всё ещё на месте (createBackup его не меняет).
        assertTrue(File(journalDir, "journal.json").isFile)
        val preview = BenchSessionCoordinator.inspectRecoveryBackupDirect(ByteArrayInputStream(alternativeArchive))
        assertTrue("${preview.exceptionOrNull()}", preview.isSuccess)
        val restoredAlternative = BenchSessionCoordinator.restoreRecoveryBackupDirect(
            ByteArrayInputStream(alternativeArchive)
        )
        assertTrue("${restoredAlternative.exceptionOrNull()}", restoredAlternative.isSuccess)
        assertEquals(RestoreRecoveryState.COMPLETED, BenchSessionCoordinator.restoreRecoveryState.value)
        assertEquals(RestoreRecoveryIssue.NONE, BenchSessionCoordinator.restoreRecoveryIssue.value)
        assertFalse(journalDir.exists())
        assertFalse(File(context.filesDir, "restore_journal_previous").exists())
        val altPlans = withContext(Dispatchers.IO) { dao.getRealTrainingPlans().map { it.id } }
        assertTrue("Восстановлен выбранный план: $altPlans", altPlans.contains("alternative_plan"))
        assertFalse("Данные устройства до выбора копии заменены", altPlans.contains("device_plan_before_alt"))
        // После успешного выбора другой копии старый журнал не может откатить новые данные.
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.NONE, localManager.recoverInterruptedRestore().status)
        val altPlansAfter = withContext(Dispatchers.IO) { dao.getRealTrainingPlans().map { it.id } }
        assertTrue(altPlansAfter.contains("alternative_plan"))
        assertFalse(altPlansAfter.contains("device_plan_before_alt"))

        // Незавершённое полное удаление важнее повреждённого журнала и не возрождает данные.
        withContext(Dispatchers.IO) {
            dao.clearAllDataAtomically()
            dao.insertTrainingPlans(listOf(
                TrainingPlanEntity("delete_me", 1, "Удалить", "Личный", "2026-11-07", false)
            ))
        }
        writeDamagedJournal()
        context.getSharedPreferences("velaris_data_cleanup", Context.MODE_PRIVATE).edit()
            .putBoolean("full_delete_pending", true).commit()
        val deletionReady = withContext(Dispatchers.IO) { BenchSessionCoordinator.runStartupRecoveryForTests() }
        assertTrue("message=${BenchSessionCoordinator.restoreRecoveryMessage.value}", deletionReady)
        assertEquals(RestoreRecoveryState.COMPLETED, BenchSessionCoordinator.restoreRecoveryState.value)
        assertTrue(withContext(Dispatchers.IO) { dao.getRealTrainingPlans().isEmpty() })
        assertFalse(journalDir.exists())
        assertFalse(com.example.data.DataManagementManager.isFullDeletionPending(context))

        // Полный сброс через экран восстановления: запрет без подтверждения и успешный сброс с сохранением защиты.
        withContext(Dispatchers.IO) {
            dao.clearAllDataAtomically()
            dao.insertTrainingPlans(listOf(
                TrainingPlanEntity("reset_me", 1, "Сброс", "Личный", "2026-11-07", false)
            ))
        }
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit()
            .putString("note_opora-5", "удаляемая заметка").commit()
        enterAttention()
        val deniedReset = BenchSessionCoordinator.deleteAllDataAfterRecovery(authorized = false)
        assertTrue(deniedReset.isFailure)
        assertEquals(RestoreRecoveryState.REQUIRES_ATTENTION, BenchSessionCoordinator.restoreRecoveryState.value)
        assertTrue(withContext(Dispatchers.IO) { dao.getRealTrainingPlans().isNotEmpty() })
        val allowedReset = BenchSessionCoordinator.deleteAllDataAfterRecovery(authorized = true)
        assertTrue("${allowedReset.exceptionOrNull()}", allowedReset.isSuccess)
        assertEquals(RestoreRecoveryState.COMPLETED, BenchSessionCoordinator.restoreRecoveryState.value)
        assertEquals(RestoreRecoveryIssue.NONE, BenchSessionCoordinator.restoreRecoveryIssue.value)
        val plansAfterReset = withContext(Dispatchers.IO) { dao.getRealTrainingPlans().map { it.id } }
        assertFalse("Пользовательский план удалён: $plansAfterReset", plansAfterReset.contains("reset_me"))
        assertTrue(withContext(Dispatchers.IO) { dao.getActiveNovel() == null })
        assertFalse(journalDir.exists())
        assertFalse(File(context.filesDir, "restore_journal_previous").exists())
        assertTrue(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).all.isEmpty())
        assertFalse(com.example.data.DataManagementManager.isFullDeletionPending(context))
    }

    @Test fun reminderReceiverDoesNotWriteWhileRecoveryJournalPending() {
        val state = ReminderStore.load(context)
            .withConfig(ReminderConfig(ReminderKind.TRAINING_MORNING, enabled = true, hour = 8, minute = 0))
        ReminderStore.save(context, state)
        val before = ReminderStore.snapshotState(context)
        journalDir.mkdirs()
        File(journalDir, "journal.json").writeText("{pending")
        ReminderReceiver().onReceive(context, Intent(Intent.ACTION_DATE_CHANGED))
        ReminderReceiver().onReceive(context, Intent("com.velaris.app.action.REMINDER_FIRE"))
        assertEquals("BroadcastReceiver не меняет напоминания при незавершённом восстановлении",
            before, ReminderStore.snapshotState(context))
        assertTrue(File(journalDir, "journal.json").isFile)
    }
}
