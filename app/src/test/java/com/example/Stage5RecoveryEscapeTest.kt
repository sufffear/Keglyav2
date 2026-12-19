package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCreationOptions
import com.example.data.BackupPasswordRequiredException
import com.example.data.BackupRestoreManager
import com.example.data.BackupWrongPasswordException
import com.example.data.BenchSignalSettings
import com.example.data.DataCategory
import com.example.data.DataManagementManager
import com.example.data.PreferencesRepository
import com.example.data.StoryRepository
import com.example.data.TrainingPlanEntity
import com.example.data.VelarisDatabase
import com.example.domain.SystemTimeProvider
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
class Stage5RecoveryEscapeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: VelarisDatabase
    private lateinit var prefsStore: DataStore<Preferences>
    private lateinit var prefs: PreferencesRepository
    private lateinit var storyRepo: StoryRepository
    private lateinit var scope: CoroutineScope
    private lateinit var prefsFile: File
    private val clock = SystemTimeProvider()
    private val journalDir: File get() = File(context.filesDir, "restore_journal")
    private val previousDir: File get() = File(context.filesDir, "restore_journal_previous")
    private val targetBookFile: File
        get() = File(context.filesDir, "imported_books/active_novel_source.md")

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, VelarisDatabase::class.java)
            .allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        prefsFile = File(context.cacheDir, "stage5-recovery-${System.nanoTime()}.preferences_pb")
        prefsStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        prefs = PreferencesRepository(prefsStore)
        storyRepo = StoryRepository(context, db.velarisDao(), clock)
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("velaris_data_cleanup", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(AppSecurityStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        AppSecurityStore.resetInMemoryForTests()
        File(context.filesDir, "imported_books").deleteRecursively()
        journalDir.deleteRecursively()
        previousDir.deleteRecursively()
    }

    @After fun close() {
        db.close()
        scope.cancel()
        prefsFile.delete()
        journalDir.deleteRecursively()
        previousDir.deleteRecursively()
        File(context.filesDir, "imported_books").deleteRecursively()
    }

    private fun manager() = BackupRestoreManager(context, db.velarisDao(), prefs, storyRepo, clock)

    private suspend fun seedDevice(
        planId: String,
        soundEnabled: Boolean = false,
        note: String = "заметка устройства",
        bookText: String? = "книга устройства",
    ) {
        db.velarisDao().clearAllDataAtomically()
        db.velarisDao().insertTrainingPlans(listOf(
            TrainingPlanEntity(planId, 1, "План $planId", "Личный", "2026-11-07", false)
        ))
        prefs.updateSettings(BenchSignalSettings(soundEnabled = soundEnabled, showBreathHints = true))
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear()
            .putString("current", "opora-5")
            .putStringSet("favorites", setOf("opora-1"))
            .putString("note_opora-5", note)
            .commit()
        File(context.filesDir, "imported_books").deleteRecursively()
        if (bookText != null) {
            targetBookFile.parentFile?.mkdirs()
            targetBookFile.writeText(bookText)
        }
    }

    private suspend fun createArchive(
        planId: String,
        includeBook: Boolean = false,
        soundEnabled: Boolean = true,
        password: String? = null,
    ): ByteArray {
        db.velarisDao().clearAllDataAtomically()
        db.velarisDao().insertTrainingPlans(listOf(
            TrainingPlanEntity(planId, 1, "Архив $planId", "Личный", "2026-11-07", false)
        ))
        if (includeBook) storyRepo.importNeutralTestSample()
        prefs.updateSettings(BenchSignalSettings(soundEnabled = soundEnabled, showBreathHints = false))
        val out = ByteArrayOutputStream()
        val options = if (password != null) {
            BackupCreationOptions(password = password.toCharArray(), includeOporaNotes = true)
        } else {
            BackupCreationOptions()
        }
        manager().createBackup(out, options = options).getOrThrow()
        return out.toByteArray()
    }

    private suspend fun createDamagedJournal(archive: ByteArray): String {
        val mgr = manager()
        mgr.beforeApplyHookForTests = { throw Error("simulated process death before apply") }
        var died = false
        try {
            mgr.restoreBackup(ByteArrayInputStream(archive), false)
        } catch (_: Error) {
            died = true
        } finally {
            mgr.beforeApplyHookForTests = null
        }
        assertTrue(died)
        val journalFile = File(journalDir, "journal.json")
        assertTrue(journalFile.isFile)
        journalFile.writeText("{повреждённый журнал")
        return journalFile.readText()
    }

    @Test fun invalidCompletionMarkerPreservesBothJournals() = runBlocking {
        journalDir.mkdirs()
        val current = File(journalDir, "journal.json").apply { writeText("current") }
        val previous = File(journalDir.parentFile, "restore_journal_previous/saved/journal.json")
        previous.parentFile!!.mkdirs()
        previous.writeText("previous")
        val marker = File(journalDir, "restore_completed.marker")
        for (value in listOf("", "unknown", null)) {
            if (value == null) {
                check(marker.delete())
                check(marker.mkdir())
            } else {
                marker.writeText(value)
            }
            val result = manager().recoverInterruptedRestore()
            assertEquals(BackupRestoreManager.JournalRecoveryStatus.REQUIRES_ATTENTION, result.status)
            assertEquals("current", current.readText())
            assertEquals("previous", previous.readText())
        }
    }

    @Test fun chooseAnotherBackupReplacesDamagedJournalAndDoesNotResurrectOld() = runBlocking {
        seedDevice("device_plan", bookText = "книга устройства")
        val archiveOld = createArchive("old_archive", includeBook = true, soundEnabled = true)
        seedDevice("device_plan", bookText = "книга устройства")
        val corrupted = createDamagedJournal(archiveOld)
        val archiveNew = createArchive("new_archive", includeBook = false, soundEnabled = true)
        seedDevice("device_plan", bookText = "книга устройства")
        // Восстанавливаем повреждённый журнал на прежнее место после подготовки архива.
        File(journalDir, "journal.json").writeText(corrupted)

        val result = manager().restoreBackup(
            ByteArrayInputStream(archiveNew),
            isWorkoutActiveOrPaused = false,
            replacePendingJournal = true,
        )
        assertTrue("Выбор другой копии должен замениться успешно: ${result.exceptionOrNull()}", result.isSuccess)
        assertEquals(listOf("new_archive"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertFalse("Журнал после успеха очищен", journalDir.exists())
        assertFalse("Сохранённый предыдущий журнал после успеха удалён", previousDir.exists())

        val repeated = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.NONE, repeated.status)
        assertEquals("Старый журнал не применён поверх новых данных",
            listOf("new_archive"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertTrue(prefs.signalSettingsFlow.first().soundEnabled)
    }

    @Test fun interruptedReplacementPreservesPreviousJournalAndHandlesRepeatedInterruption() = runBlocking {
        seedDevice("device_plan", bookText = "книга устройства")
        val archiveOld = createArchive("old_archive", includeBook = true, soundEnabled = true)
        seedDevice("device_plan", bookText = "книга устройства")
        val corrupted = createDamagedJournal(archiveOld)
        val archiveNew = createArchive("new_archive", includeBook = false, soundEnabled = true)
        seedDevice("device_plan", bookText = "книга устройства")
        File(journalDir, "journal.json").writeText(corrupted)

        val crashingManager = manager()
        crashingManager.afterExternalWritesHookForTests = { throw Error("process death during replacement") }
        var died = false
        try {
            crashingManager.restoreBackup(
                ByteArrayInputStream(archiveNew),
                isWorkoutActiveOrPaused = false,
                replacePendingJournal = true,
            )
        } catch (_: Error) {
            died = true
        } finally {
            crashingManager.afterExternalWritesHookForTests = null
        }
        assertTrue(died)
        assertTrue("Новый журнал записан", File(journalDir, "journal.json").isFile)
        assertTrue("Предыдущий журнал сохранён до фиксации нового результата",
            previousDir.listFiles().orEmpty().isNotEmpty())

        // Повторное прерывание уже во время отката.
        val rollbackCrash = manager()
        rollbackCrash.beforeRollbackHookForTests = { throw Error("death during rollback") }
        var diedRollback = false
        try {
            rollbackCrash.recoverInterruptedRestore()
        } catch (_: Error) {
            diedRollback = true
        } finally {
            rollbackCrash.beforeRollbackHookForTests = null
        }
        assertTrue(diedRollback)
        assertTrue(File(journalDir, "journal.json").isFile)
        assertTrue(previousDir.listFiles().orEmpty().isNotEmpty())

        val outcome = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.REQUIRES_ATTENTION, outcome.status)
        assertTrue(outcome.messageRu.orEmpty().contains("предыдущий"))
        assertFalse("Новое восстановление откатано", db.velarisDao().getRealTrainingPlans().any { it.id == "new_archive" })
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertEquals("книга устройства", targetBookFile.readText())
        assertEquals("Повреждённый предыдущий журнал возвращён в работу",
            corrupted, File(journalDir, "journal.json").readText())
        assertFalse(previousDir.exists())

        // Повторная попытка восстановления из повреждённого журнала не бесконечна и не меняет данные.
        val retryOutcome = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.REQUIRES_ATTENTION, retryOutcome.status)
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })

        // Затем пользователь выбирает другую копию; старый журнал не применяется после успеха.
        val success = manager().restoreBackup(
            ByteArrayInputStream(archiveNew),
            isWorkoutActiveOrPaused = false,
            replacePendingJournal = true,
        )
        assertTrue("${success.exceptionOrNull()}", success.isSuccess)
        assertEquals(listOf("new_archive"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertFalse(journalDir.exists())
        assertFalse(previousDir.exists())
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.NONE, manager().recoverInterruptedRestore().status)
        assertEquals(listOf("new_archive"), db.velarisDao().getRealTrainingPlans().map { it.id })
    }

    @Test fun invalidOrWrongPasswordAlternativeLeavesDamagedJournalUntouched() = runBlocking {
        seedDevice("device_plan", bookText = "книга устройства")
        val archiveOld = createArchive("old_archive", includeBook = true, soundEnabled = true)
        seedDevice("device_plan", bookText = "книга устройства")
        val corrupted = createDamagedJournal(archiveOld)
        val journalBefore = File(journalDir, "journal.json").readBytes()
        val encryptedArchive = createArchive("protected_archive", soundEnabled = true, password = "secret123")
        seedDevice("device_plan", bookText = "книга устройства")
        // Восстанавливаем прежний повреждённый журнал (createArchive его не трогает, но на всякий случай).
        assertTrue(File(journalDir, "journal.json").isFile)
        assertEquals(corrupted, File(journalDir, "journal.json").readText())

        val broken = manager().restoreBackup(
            ByteArrayInputStream("not a zip".toByteArray()),
            isWorkoutActiveOrPaused = false,
            replacePendingJournal = true,
        )
        assertTrue(broken.isFailure)
        assertTrue("Повреждённый журнал не изменён", journalBefore.contentEquals(File(journalDir, "journal.json").readBytes()))
        assertFalse(previousDir.exists())
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })

        val wrongPassword = manager().restoreBackup(
            ByteArrayInputStream(encryptedArchive),
            isWorkoutActiveOrPaused = false,
            password = "wrong".toCharArray(),
            replacePendingJournal = true,
        )
        assertTrue(wrongPassword.isFailure)
        assertTrue(wrongPassword.exceptionOrNull() is BackupWrongPasswordException)
        assertTrue(journalBefore.contentEquals(File(journalDir, "journal.json").readBytes()))
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })

        val inspection = manager().inspectBackup(
            ByteArrayInputStream(encryptedArchive),
            password = "secret123".toCharArray(),
        )
        assertTrue(inspection.isSuccess)
        assertTrue(inspection.getOrThrow().isEncrypted)

        val success = manager().restoreBackup(
            ByteArrayInputStream(encryptedArchive),
            isWorkoutActiveOrPaused = false,
            password = "secret123".toCharArray(),
            replacePendingJournal = true,
        )
        assertTrue("Защищённая копия должна заменяться успешно: ${success.exceptionOrNull()}", success.isSuccess)
        assertEquals(listOf("protected_archive"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertFalse(journalDir.exists())
        assertFalse(previousDir.exists())
    }

    @Test fun emergencyBackupMarksIncompleteAndProtectsNotesAndMissingBook() = runBlocking {
        seedDevice("device_plan", soundEnabled = false, note = "секретная заметка", bookText = "книга устройства")
        val plainOut = ByteArrayOutputStream()
        val plainManifest = manager().createEmergencyBackup(plainOut).getOrThrow()
        assertTrue(plainManifest.isEmergency)
        assertTrue(plainManifest.emergencyIncomplete)
        assertTrue(plainManifest.emergencyWarnings.isNotEmpty())
        assertFalse("Обычная аварийная копия не содержит заметки", plainManifest.hasOporaNotes)
        assertTrue("Личные заметки не включены", plainManifest.categories.none { it == "opora_notes" })

        val plainPreview = manager().inspectBackup(ByteArrayInputStream(plainOut.toByteArray())).getOrThrow()
        assertTrue(plainPreview.isEmergency)
        assertTrue(plainPreview.emergencyIncomplete)
        assertTrue(plainPreview.emergencyWarnings.isNotEmpty())
        assertFalse(plainPreview.hasOporaNotes)

        val protectedOut = ByteArrayOutputStream()
        val protectedManifest = manager().createEmergencyBackup(
            protectedOut,
            options = BackupCreationOptions(password = "pass1234".toCharArray(), includeOporaNotes = true),
        ).getOrThrow()
        assertTrue(protectedManifest.isEmergency)
        assertTrue("Защищённая аварийная копия содержит заметки", protectedManifest.hasOporaNotes)
        val noPassword = manager().inspectBackup(ByteArrayInputStream(protectedOut.toByteArray()))
        assertTrue(noPassword.exceptionOrNull() is BackupPasswordRequiredException)
        val protectedPreview = manager().inspectBackup(
            ByteArrayInputStream(protectedOut.toByteArray()),
            password = "pass1234".toCharArray(),
        ).getOrThrow()
        assertTrue(protectedPreview.isEncrypted)
        assertTrue(protectedPreview.hasOporaNotes)
        assertTrue(protectedPreview.isEmergency)

        // Повреждённая/отсутствующая книга не маскируется под полноценную копию.
        storyRepo.importNeutralTestSample()
        assertTrue("Файл импортированной книги создан", targetBookFile.isFile)
        assertTrue(targetBookFile.delete())
        val missingBookOut = ByteArrayOutputStream()
        val missingBookManifest = manager().createEmergencyBackup(missingBookOut).getOrThrow()
        assertFalse("Недоступная книга не заявляется в аварийной копии", missingBookManifest.hasBook)
        assertTrue(missingBookManifest.emergencyWarnings.any { it.contains("Книга") })
        val missingBookPreview = manager().inspectBackup(ByteArrayInputStream(missingBookOut.toByteArray())).getOrThrow()
        assertFalse(missingBookPreview.hasBook)
        assertTrue(missingBookPreview.isEmergency)
    }

    @Test fun fullResetRemovesBothJournalsAndResumesAfterFailure() = runBlocking {
        seedDevice("device_plan", bookText = "книга устройства")
        val archive = createArchive("archive_plan", includeBook = true, soundEnabled = true)
        seedDevice("device_plan", bookText = "книга устройства")
        createDamagedJournal(archive)
        previousDir.mkdirs()
        File(previousDir, "journal_stale").apply { mkdirs(); File(this, "journal.json").writeText("{stale") }

        AppSecurityStore.init(context)
        AppSecurityStore.setLockEnabled(true)
        AppSecurityStore.setBlockScreenshots(true)

        val dataManager = DataManagementManager(context, db.velarisDao(), prefs, storyRepo)
        dataManager.fileDeleteHookForTests = { file ->
            file.parentFile?.name == "restore_journal" || file.parentFile?.parentFile?.name == "restore_journal_previous"
        }
        val failed = dataManager.deleteCategory(DataCategory.ALL_LOCAL_DATA)
        assertTrue(failed.isFailure)
        assertTrue("Признак незавершённой очистки сохранён", DataManagementManager.isFullDeletionPending(context))
        dataManager.fileDeleteHookForTests = null

        val resumed = dataManager.resumePendingFullDeletionIfNeeded()
        assertNotNull(resumed)
        assertTrue("${resumed!!.exceptionOrNull()}", resumed.isSuccess)
        assertFalse(DataManagementManager.isFullDeletionPending(context))
        assertFalse(journalDir.exists())
        assertFalse(previousDir.exists())
        assertTrue(db.velarisDao().getRealTrainingPlans().isEmpty())
        assertTrue(db.velarisDao().getActiveNovel() == null)
        assertTrue(context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).all.isEmpty())
        val security = AppSecurityStore.current()
        assertTrue("Защита входа сохраняется после полного сброса", security.lockEnabled)
        assertTrue("Настройки видимости сохраняются после полного сброса", security.blockScreenshots)
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.NONE, manager().recoverInterruptedRestore().status)
        assertTrue("Удалённые данные не появляются снова", db.velarisDao().getRealTrainingPlans().isEmpty())
    }
}
