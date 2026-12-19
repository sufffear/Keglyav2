package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCreationOptions
import com.example.data.BackupRestoreManager
import com.example.data.BenchSignalSettings
import com.example.data.PreferencesRepository
import com.example.data.StoryRepository
import com.example.data.TrainingPlanEntity
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.domain.SystemTimeProvider
import com.example.reminders.ReminderConfig
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderState
import com.example.reminders.ReminderStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class BackupJournalSafetyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: VelarisDatabase
    private lateinit var prefsStore: DataStore<Preferences>
    private lateinit var prefs: PreferencesRepository
    private lateinit var storyRepo: StoryRepository
    private lateinit var scope: CoroutineScope
    private lateinit var prefsFile: File
    private val clock = SystemTimeProvider()
    private val journalDir: File get() = File(context.filesDir, "restore_journal")
    private val targetBookFile: File
        get() = File(context.filesDir, "imported_books/active_novel_source.md")

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, VelarisDatabase::class.java)
            .allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        prefsFile = File(context.cacheDir, "journal-safety-${System.nanoTime()}.preferences_pb")
        prefsStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        prefs = PreferencesRepository(prefsStore)
        storyRepo = StoryRepository(context, db.velarisDao(), clock)
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "imported_books").deleteRecursively()
        journalDir.deleteRecursively()
    }

    @After fun close() {
        db.close()
        scope.cancel()
        prefsFile.delete()
        journalDir.deleteRecursively()
        File(context.filesDir, "imported_books").deleteRecursively()
    }

    private fun manager() = BackupRestoreManager(context, db.velarisDao(), prefs, storyRepo, clock)

    private suspend fun seedDevice(
        planId: String,
        soundEnabled: Boolean = false,
        note: String = "заметка устройства",
        bookBytes: ByteArray? = null,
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
        ReminderStore.save(context, ReminderState.defaults().withConfig(
            ReminderConfig(ReminderKind.TRAINING_EVENING, enabled = true, hour = 19, minute = 45)
        ))
        ReminderScheduler.rescheduleAll(context)
        File(context.filesDir, "imported_books").deleteRecursively()
        if (bookBytes != null) {
            targetBookFile.parentFile?.mkdirs()
            targetBookFile.writeBytes(bookBytes)
        }
    }

    private suspend fun createArchive(
        includeBook: Boolean = false,
        soundEnabled: Boolean = true,
    ): ByteArray {
        db.velarisDao().clearAllDataAtomically()
        db.velarisDao().insertTrainingPlans(listOf(
            TrainingPlanEntity("archive_plan", 1, "Архив", "Личный", "2026-11-07", false)
        ))
        if (includeBook) {
            storyRepo.importNeutralTestSample()
        }
        prefs.updateSettings(BenchSignalSettings(soundEnabled = soundEnabled, showBreathHints = false))
        val out = ByteArrayOutputStream()
        manager().createBackup(out, options = BackupCreationOptions()).getOrThrow()
        return out.toByteArray()
    }

    private suspend fun crashRestoreBeforeApply(archive: ByteArray) {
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
        assertTrue(File(journalDir, "journal.json").isFile)
    }

    private suspend fun crashRestoreAfterExternalWrites(archive: ByteArray) {
        val mgr = manager()
        mgr.afterExternalWritesHookForTests = { throw Error("simulated process death after external writes") }
        var died = false
        try {
            mgr.restoreBackup(ByteArrayInputStream(archive), false)
        } catch (_: Error) {
            died = true
        } finally {
            mgr.afterExternalWritesHookForTests = null
        }
        assertTrue(died)
        assertTrue(File(journalDir, "journal.json").isFile)
    }

    @Test fun missingJournalBookPreservesExistingBookDataAndJournal() = runBlocking {
        seedDevice("device_plan", bookBytes = "исходная книга".toByteArray())
        val archive = createArchive(soundEnabled = true)
        // Возвращаем данные устройства после создания архива.
        seedDevice("device_plan", bookBytes = "исходная книга".toByteArray())
        crashRestoreBeforeApply(archive)
        val journalBook = File(journalDir, "book_source.bin")
        assertTrue("Журнал должен содержать копию существующей книги", journalBook.isFile)
        assertTrue(journalBook.delete())

        val outcome = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.REQUIRES_ATTENTION, outcome.status)
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertTrue("Существующий файл книги нельзя удалять из-за отсутствия файла отката", targetBookFile.isFile)
        assertEquals("исходная книга", targetBookFile.readText())
        assertEquals("заметка устройства",
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-5", null))
        assertTrue("Журнал и материалы сохраняются для повторного восстановления",
            File(journalDir, "journal.json").isFile)
    }

    @Test fun corruptedBookOrJournalKeepsExistingDataAndJournal() = runBlocking {
        seedDevice("device_plan", bookBytes = "исходная книга".toByteArray())
        val archive = createArchive(soundEnabled = true)
        seedDevice("device_plan", bookBytes = "исходная книга".toByteArray())
        crashRestoreBeforeApply(archive)

        // Повреждение сохранённой книги в журнале.
        val journalBook = File(journalDir, "book_source.bin")
        journalBook.writeBytes("повреждено".toByteArray())
        val bookOutcome = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.REQUIRES_ATTENTION, bookOutcome.status)
        assertEquals("исходная книга", targetBookFile.readText())
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertTrue(File(journalDir, "journal.json").isFile)

        // Повреждение контрольной суммы снимка в journal.json.
        val journalFile = File(journalDir, "journal.json")
        val root = JSONObject(journalFile.readText())
        root.put("dbSnapshotSha256", "0000000000000000")
        journalFile.writeText(root.toString())
        val journalOutcome = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.REQUIRES_ATTENTION, journalOutcome.status)
        assertEquals("исходная книга", targetBookFile.readText())
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertTrue("Повреждённый журнал не удаляется автоматически", journalFile.isFile)
    }

    @Test fun newRestoreDoesNotOverwriteUnfinishedJournal() = runBlocking {
        seedDevice("device_plan", bookBytes = "исходная книга".toByteArray())
        val archive = createArchive(soundEnabled = true)
        seedDevice("device_plan", bookBytes = "исходная книга".toByteArray())
        crashRestoreBeforeApply(archive)
        val journalFile = File(journalDir, "journal.json")
        val journalBefore = journalFile.readBytes()

        val secondAttempt = manager().restoreBackup(ByteArrayInputStream(archive), false)
        assertTrue(secondAttempt.isFailure)
        assertTrue(secondAttempt.exceptionOrNull()?.message.orEmpty().contains("предыдущая"))
        assertTrue("Предыдущий журнал не затёрт", journalBefore.contentEquals(journalFile.readBytes()))
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertEquals("исходная книга", targetBookFile.readText())
    }

    @Test fun repeatedProcessDeathDuringRollbackRecoversOnNextAttempt() = runBlocking {
        seedDevice("device_plan", soundEnabled = false, note = "заметка устройства",
            bookBytes = "книга устройства".toByteArray())
        val archive = createArchive(includeBook = true, soundEnabled = true)
        seedDevice("device_plan", soundEnabled = false, note = "заметка устройства",
            bookBytes = "книга устройства".toByteArray())
        crashRestoreAfterExternalWrites(archive)
        // Внешние хранилища уже изменены прерванным восстановлением.
        assertTrue(targetBookFile.readBytes() != "книга устройства".toByteArray())

        val mgr = manager()
        mgr.beforeRollbackHookForTests = { throw Error("simulated process death during rollback") }
        var diedDuringRollback = false
        try {
            mgr.recoverInterruptedRestore()
        } catch (_: Error) {
            diedDuringRollback = true
        } finally {
            mgr.beforeRollbackHookForTests = null
        }
        assertTrue(diedDuringRollback)
        assertTrue("Журнал сохраняется при повторном завершении процесса во время отката",
            File(journalDir, "journal.json").isFile)

        val recovered = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.RECOVERED, recovered.status)
        assertFalse(journalDir.exists())
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertEquals(false, prefs.signalSettingsFlow.first().soundEnabled)
        assertEquals("заметка устройства",
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-5", null))
        assertEquals("книга устройства", targetBookFile.readText())
        assertEquals(19, ReminderStore.load(context).config(ReminderKind.TRAINING_EVENING).hour)
    }

    @Test fun successfulRestoreWithCleanupFailureIsNotRolledBackLater() = runBlocking {
        seedDevice("device_plan")
        val archive = createArchive(soundEnabled = true)
        seedDevice("device_plan", soundEnabled = false)

        val mgr = manager()
        mgr.deleteFileHookForTests = { file ->
            !(file.parentFile?.name == "restore_journal" && file.name == "journal.json")
        }
        val result = mgr.restoreBackup(ByteArrayInputStream(archive), false)
        mgr.deleteFileHookForTests = null
        assertTrue(result.isSuccess)
        assertEquals(listOf("archive_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertTrue("Маркер завершения остаётся до успешной очистки",
            File(journalDir, "restore_completed.marker").isFile)

        val outcome = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.COMPLETED, outcome.status)
        assertFalse(journalDir.exists())
        assertEquals("Успешно восстановленные данные не откатываются из-за сбоя очистки журнала",
            listOf("archive_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertTrue(prefs.signalSettingsFlow.first().soundEnabled)
    }

    @Test fun bookAbsentBeforeRestoreIsRemovedOnRollback() = runBlocking {
        seedDevice("device_plan", bookBytes = null)
        val archive = createArchive(includeBook = true, soundEnabled = true)
        val archiveBook = File(context.filesDir, "imported_books/active_novel_source.md").readBytes()
        seedDevice("device_plan", soundEnabled = false, note = "заметка устройства")
        assertFalse(targetBookFile.exists())

        crashRestoreAfterExternalWrites(archive)
        assertTrue("Прерванное восстановление записало книгу из архива", targetBookFile.isFile)
        assertTrue(targetBookFile.readBytes().contentEquals(archiveBook))

        val recovered = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.RECOVERED, recovered.status)
        assertFalse("Книга, которой не было до восстановления, удаляется при откате", targetBookFile.exists())
        assertEquals(listOf("device_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertFalse(prefs.signalSettingsFlow.first().soundEnabled)
        assertFalse(journalDir.exists())
    }
}
