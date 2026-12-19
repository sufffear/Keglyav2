package com.example

import android.app.AlarmManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCreationOptions
import com.example.data.BackupManifest
import com.example.data.BackupPasswordRequiredException
import com.example.data.BackupRestoreManager
import com.example.data.BackupWrongPasswordException
import com.example.data.BenchSignalSettings
import com.example.data.CustomProgramEntity
import com.example.data.DailyPlanEntity
import com.example.data.DailySlotEntity
import com.example.data.FreeIntervalTemplateEntity
import com.example.data.PlanAssignmentEntity
import com.example.data.PreferencesRepository
import com.example.data.StoryRepository
import com.example.data.TrainingPlanEntity
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.data.WorkoutRunEntity
import com.example.domain.SystemTimeProvider
import com.example.domain.VibrationProfile
import com.example.reminders.QuietHours
import com.example.reminders.ReminderConfig
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderState
import com.example.reminders.ReminderStore
import com.example.security.AppLockSession
import com.example.security.AppLockTimeout
import com.example.security.AppSecuritySettings
import com.example.security.AppSecurityStore
import com.example.ui.theme.VelarisThemeId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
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
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class BackupStage43Test {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: VelarisDatabase
    private lateinit var prefsStore: DataStore<Preferences>
    private lateinit var prefs: PreferencesRepository
    private lateinit var scope: CoroutineScope
    private lateinit var prefsFile: File
    private lateinit var storyRepo: StoryRepository
    private val clock = SystemTimeProvider()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, VelarisDatabase::class.java)
            .allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        prefsFile = File(context.cacheDir, "stage43-${System.nanoTime()}.preferences_pb")
        prefsStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        prefs = PreferencesRepository(prefsStore)
        storyRepo = StoryRepository(context, db.velarisDao(), clock)
        File(context.filesDir, "imported_books").deleteRecursively()
        File(context.filesDir, "restore_journal").deleteRecursively()
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(AppSecurityStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        AppSecurityStore.resetInMemoryForTests()
        AppLockSession.resetProcessForTests()
    }

    @After fun close() {
        db.close()
        scope.cancel()
        prefsFile.delete()
        File(context.filesDir, "restore_journal").deleteRecursively()
    }

    private fun manager() = BackupRestoreManager(context, db.velarisDao(), prefs, storyRepo, clock)

    private suspend fun seedRichData(note: String = "секретная личная заметка") {
        val dao = db.velarisDao()
        dao.insertTrainingPlans(listOf(TrainingPlanEntity("old_plan", 1, "План", "Личный", "2026-11-07", false)))
        dao.upsertPlanAssignments(listOf(
            PlanAssignmentEntity("old_assign", "old_plan", 1, "MORNING", 1, "Утро", 1000, 1000, 10, false)
        ))
        dao.insertDailyPlans(listOf(DailyPlanEntity("old_daily", "2026-11-07", "old_plan", 1, false)))
        dao.insertDailySlots(listOf(
            DailySlotEntity("old_slot", "old_daily", "2026-11-07", "old_assign", "MORNING", 1,
                "Утро", 1000, 1000, 10, true, false)
        ))
        dao.insertWorkoutRuns(listOf(
            WorkoutRunEntity(
                id = "old_run", slotId = "old_slot", status = "COMPLETED", startedAtEpochMs = 1000L,
                startDate = "2026-11-07", zoneId = "Europe/Moscow", planVersion = 1, titleRu = "Утро",
                groupCode = "MORNING", contractionMs = 1000, relaxationMs = 1000, repetitions = 10,
                isLastInGroup = true, soundPackIdSnapshot = "SOFT", metronomeStyleIdSnapshot = "SOFT",
                confirmedActiveMs = 5000, currentRepetition = 10, currentPhase = "DONE",
                phaseRemainingMs = 0, checkpointWallEpochMs = 1000, bootSessionId = "boot",
                interruptionReason = null, isDemo = false
            )
        ))
        dao.insertWorkoutCompletions(listOf(
            WorkoutCompletionEntity("old_run", "old_slot", "2026-11-07", 1000L, "MEDIUM", isDemo = false)
        ))
        dao.upsertCustomProgram(CustomProgramEntity("cp1", "Своя программа"))
        dao.upsertFreeTemplate(FreeIntervalTemplateEntity(slotIndex = 1, name = "Свой", isConfigured = true, contractionSec = 5, relaxationSec = 5))
        storyRepo.importNeutralTestSample()
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        opora.edit()
            .putString("current", "opora-5")
            .putStringSet("favorites", setOf("opora-1", "opora-3"))
            .putStringSet("tried", setOf("opora-2"))
            .putString("note_opora-5", note)
            .commit()
        ReminderStore.save(
            context,
            ReminderState.defaults()
                .withConfig(ReminderConfig(ReminderKind.TRAINING_MORNING, enabled = true, hour = 7, minute = 30,
                    daysMask = 0b0011111, repeatMinutes = 30))
                .copy(quiet = QuietHours(enabled = true, startHour = 22, startMinute = 0, endHour = 7, endMinute = 0))
        )
        prefs.updateSettings(
            BenchSignalSettings(
                soundEnabled = false,
                vibrationEnabled = false,
                showBreathHints = false,
                autoAdvancePeriodWorkouts = false,
                autoAdvanceDelaySeconds = 20,
                themeId = VelarisThemeId.SKY,
                vibrationProfile = VibrationProfile.STRONG,
                customExtraPresetCycles = mapOf(101 to 5),
                completedExtraPresetIdsCycle = setOf(101),
                soundPreparationEnabled = false,
                vibrationTransitionEnabled = false,
            )
        )
    }

    private fun readZip(bytes: ByteArray): LinkedHashMap<String, ByteArray> {
        val result = LinkedHashMap<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                result[entry.name] = zip.readBytes()
            }
        }
        return result
    }

    private fun writeZip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, data) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun toLegacyFormat2(entries: LinkedHashMap<String, ByteArray>): ByteArray {
        val removed = listOf(
            BackupManifest.OPORA_PROGRESS_FILE_NAME,
            BackupManifest.OPORA_NOTES_FILE_NAME,
            BackupManifest.REMINDERS_FILE_NAME,
        )
        removed.forEach(entries::remove)
        val manifest = JSONObject(String(entries.getValue(BackupManifest.MANIFEST_FILE_NAME)))
        manifest.put("formatVersion", 2)
        manifest.remove("categories")
        manifest.remove("hasOporaProgress")
        manifest.remove("hasOporaNotes")
        manifest.remove("hasReminderSettings")
        manifest.remove("customProgramCount")
        val files = manifest.getJSONObject("files")
        removed.forEach(files::remove)
        entries[BackupManifest.MANIFEST_FILE_NAME] = manifest.toString().toByteArray()
        // Убираем новые поля настроек, будто архив создан прошлой версией приложения.
        val prefsJson = JSONObject(String(entries.getValue(BackupManifest.PREFERENCES_FILE_NAME)))
        prefsJson.remove("showBreathHints")
        prefsJson.remove("autoAdvancePeriodWorkouts")
        prefsJson.remove("autoAdvanceDelaySeconds")
        prefsJson.remove("vibrationProfileId")
        prefsJson.remove("completedExtraPresetIdsCsv")
        prefsJson.remove("soundPreparationEnabled")
        prefsJson.remove("vibrationTransitionEnabled")
        val prefsBytes = prefsJson.toString().toByteArray()
        entries[BackupManifest.PREFERENCES_FILE_NAME] = prefsBytes
        manifest.getJSONObject("files").put(
            BackupManifest.PREFERENCES_FILE_NAME,
            com.example.domain.MarkdownNovelParser.computeSha256Hex(prefsBytes),
        )
        entries[BackupManifest.MANIFEST_FILE_NAME] = manifest.toString().toByteArray()
        return writeZip(entries)
    }

    private fun encodeZip(bytes: ByteArray): String = String(bytes, Charsets.ISO_8859_1)

    @Test fun encryptedBackupRoundTripRequiresPasswordAndRestoresAllCategories() = runBlocking {
        seedRichData("секретная личная заметка")
        val password = "Correct-Horse-42".toCharArray()
        val archive = ByteArrayOutputStream().also { out ->
            manager().createBackup(out, options = BackupCreationOptions(password = password, includeOporaNotes = false))
                .getOrThrow()
        }.toByteArray()
        val passwordString = String(password)
        val archiveText = encodeZip(archive)
        assertFalse("Пароль не сохраняется в файле", archiveText.contains(passwordString))
        assertFalse("Содержимое заметок не видно в зашифрованном контейнере", archiveText.contains("секретная личная заметка"))
        assertFalse("Архив не должен начинаться с обычного ZIP", archive[0] == 0x50.toByte())

        val noPassword = manager().inspectBackup(ByteArrayInputStream(archive), archive.size.toLong())
        assertTrue(noPassword.exceptionOrNull() is BackupPasswordRequiredException)
        val wrongInspect = manager().inspectBackup(
            ByteArrayInputStream(archive), archive.size.toLong(), "wrong".toCharArray()
        )
        assertTrue(wrongInspect.exceptionOrNull() is BackupWrongPasswordException)
        val preview = manager().inspectBackup(ByteArrayInputStream(archive), archive.size.toLong(), password).getOrThrow()
        assertTrue(preview.isEncrypted)
        assertTrue(preview.hasOporaProgress)
        assertTrue("В защищённой копии заметки включаются автоматически", preview.hasOporaNotes)
        assertTrue(preview.hasReminderSettings)
        assertEquals(1, preview.customProgramCount)
        assertEquals(1, preview.workoutCount)
        assertTrue(preview.categories.contains(BackupManifest.CATEGORY_OPORA_NOTES))
        assertTrue(preview.categories.contains(BackupManifest.CATEGORY_REMINDERS))

        // Меняем данные устройства и убеждаемся, что неудачное восстановление ничего не портит.
        db.velarisDao().clearAllDataAtomically()
        prefs.updateSettings(BenchSignalSettings(soundEnabled = true, showBreathHints = true))
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        ReminderScheduler.clearAll(context)
        val wrongRestore = manager().restoreBackup(
            ByteArrayInputStream(archive), isWorkoutActiveOrPaused = false, password = "wrong".toCharArray()
        )
        assertTrue(wrongRestore.isFailure)
        assertTrue("Данные не изменяются при неверном пароле", db.velarisDao().getRealWorkoutCompletions().isEmpty())
        val oporaAfterFailedRestore = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        assertNull("Заметки не изменяются при неверном пароле",
            oporaAfterFailedRestore.getString("note_opora-5", null))
        assertNull(oporaAfterFailedRestore.getString("current", null))
        assertEquals(true, prefs.signalSettingsFlow.first().soundEnabled)

        val restore = manager().restoreBackup(ByteArrayInputStream(archive), false, password)
        assertTrue(restore.isSuccess)
        val restoredPrefs = prefs.signalSettingsFlow.first()
        assertFalse(restoredPrefs.soundEnabled)
        assertFalse(restoredPrefs.showBreathHints)
        assertFalse(restoredPrefs.autoAdvancePeriodWorkouts)
        assertEquals(20, restoredPrefs.autoAdvanceDelaySeconds)
        assertEquals(VelarisThemeId.SKY, restoredPrefs.themeId)
        assertEquals(VibrationProfile.STRONG, restoredPrefs.vibrationProfile)
        assertEquals(setOf(101), restoredPrefs.completedExtraPresetIdsCycle)
        assertEquals(1, db.velarisDao().getRealWorkoutCompletions().size)
        assertEquals("old_run", db.velarisDao().getRealWorkoutCompletions().first().runId)
        assertEquals(listOf("cp1"), db.velarisDao().getAllCustomPrograms().map { it.id })
        assertNotNull(db.velarisDao().getActiveNovel())
        assertNotNull(storyRepo.readStoredOriginalBytes())
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        assertEquals("opora-5", opora.getString("current", null))
        assertEquals(setOf("opora-1", "opora-3"), opora.getStringSet("favorites", null))
        assertEquals(setOf("opora-2"), opora.getStringSet("tried", null))
        assertEquals("секретная личная заметка", opora.getString("note_opora-5", null))
        val reminders = ReminderStore.load(context)
        assertTrue(reminders.config(ReminderKind.TRAINING_MORNING).enabled)
        assertEquals(7, reminders.config(ReminderKind.TRAINING_MORNING).hour)
        assertEquals(30, reminders.config(ReminderKind.TRAINING_MORNING).minute)
        assertEquals(30, reminders.config(ReminderKind.TRAINING_MORNING).repeatMinutes)
        assertTrue(reminders.quiet.enabled)
        assertEquals(22, reminders.quiet.startHour)
        assertTrue("После восстановления нет просроченных событий доставки",
            reminders.pendingEvents().all { it.scheduledAtMillis > System.currentTimeMillis() - 2_000L })
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals("Системный будильник пересоздан для включённого напоминания", 1, alarms.size)
        val scheduledId = shadowOf(alarms.first().operation).savedIntent
            .getStringExtra(com.example.reminders.EXTRA_REMINDER_EVENT_ID)
        assertEquals(reminders.pendingEvents(ReminderKind.TRAINING_MORNING)
            .single { it.type == com.example.reminders.ReminderEventType.PRIMARY }.id, scheduledId)
    }

    @Test fun plainBackupWithoutConsentPreservesCurrentNotesAndWithConsentRestoresNotes() = runBlocking {
        seedRichData("заметка из копии")
        val archive = ByteArrayOutputStream().also { out ->
            manager().createBackup(out).getOrThrow()
        }.toByteArray()
        val entries = readZip(archive)
        assertFalse("В обычную копию без согласия заметки не входят", entries.containsKey(BackupManifest.OPORA_NOTES_FILE_NAME))
        val preview = manager().inspectBackup(ByteArrayInputStream(archive), archive.size.toLong()).getOrThrow()
        assertFalse(preview.isEncrypted)
        assertFalse(preview.hasOporaNotes)
        assertTrue(preview.hasOporaProgress)

        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        opora.edit().putString("current", "opora-9").putString("note_opora-5", "текущая заметка устройства").commit()
        prefs.updateSettings(BenchSignalSettings())
        db.velarisDao().deleteRealTrainingPlans()
        assertTrue(manager().restoreBackup(ByteArrayInputStream(archive), false).isSuccess)
        assertEquals("Заметки текущего устройства сохранены при восстановлении старой/обычной копии",
            "текущая заметка устройства", opora.getString("note_opora-5", null))
        assertEquals("opora-5", opora.getString("current", null))
        assertFalse(prefs.signalSettingsFlow.first().soundEnabled)
        assertEquals(1, db.velarisDao().getRealWorkoutCompletions().size)

        // Копия с явным согласием и пустым набором заметок должна явно очистить текущие заметки.
        opora.edit().remove("note_opora-5").commit()
        val withNotes = ByteArrayOutputStream().also { out ->
            manager().createBackup(out, options = BackupCreationOptions(includeOporaNotes = true)).getOrThrow()
        }.toByteArray()
        val previewWithNotes = manager().inspectBackup(ByteArrayInputStream(withNotes), withNotes.size.toLong()).getOrThrow()
        assertTrue(previewWithNotes.hasOporaNotes)
        opora.edit().putString("note_opora-5", "временная заметка").commit()
        assertTrue(manager().restoreBackup(ByteArrayInputStream(withNotes), false).isSuccess)
        assertNull("Явно пустая категория заметок очищает текущие заметки",
            opora.getString("note_opora-5", null))
    }

    @Test fun legacyFormat2ArchivePreservesNewCategoriesAndNewSettingsFields() = runBlocking {
        seedRichData("старая заметка")
        val currentArchive = ByteArrayOutputStream().also { out -> manager().createBackup(out).getOrThrow() }.toByteArray()
        val legacy = toLegacyFormat2(readZip(currentArchive))

        val preview = manager().inspectBackup(ByteArrayInputStream(legacy), legacy.size.toLong()).getOrThrow()
        assertEquals(2, preview.formatVersion)
        assertFalse(preview.hasOporaProgress)
        assertFalse(preview.hasOporaNotes)
        assertFalse(preview.hasReminderSettings)
        assertFalse(preview.categories.contains(BackupManifest.CATEGORY_REMINDERS))

        // На устройстве новые категории и новые поля настроек отличаются от старых.
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        opora.edit().putString("current", "opora-9").putString("note_opora-5", "новая заметка").commit()
        ReminderStore.save(context, ReminderState.defaults().withConfig(
            ReminderConfig(ReminderKind.TRAINING_NOON, enabled = true, hour = 12, minute = 15)
        ))
        prefs.updateSettings(prefs.signalSettingsFlow.first().copy(
            soundEnabled = true,
            showBreathHints = true,
            autoAdvancePeriodWorkouts = true,
            autoAdvanceDelaySeconds = 17,
        ))
        val dao = db.velarisDao()
        dao.deleteRealTrainingPlans()
        dao.deleteRealWorkoutCompletions()
        dao.insertTrainingPlans(listOf(TrainingPlanEntity("device_plan", 1, "Другой", "Личный", "2026-12-01", false)))

        assertTrue(manager().restoreBackup(ByteArrayInputStream(legacy), false).isSuccess)
        assertEquals("opora-9", opora.getString("current", null))
        assertEquals("новая заметка", opora.getString("note_opora-5", null))
        val reminders = ReminderStore.load(context)
        assertTrue(reminders.config(ReminderKind.TRAINING_NOON).enabled)
        assertEquals(12, reminders.config(ReminderKind.TRAINING_NOON).hour)
        assertFalse("Старые поля настроек восстановлены из архива", prefs.signalSettingsFlow.first().soundEnabled)
        assertTrue("Отсутствующее в старом архиве поле сохраняет текущее значение", prefs.signalSettingsFlow.first().showBreathHints)
        assertTrue(prefs.signalSettingsFlow.first().autoAdvancePeriodWorkouts)
        assertEquals(17, prefs.signalSettingsFlow.first().autoAdvanceDelaySeconds)
        assertEquals(listOf("old_plan"), dao.getRealTrainingPlans().map { it.id })
        assertEquals(1, dao.getRealWorkoutCompletions().size)
        assertNotNull(dao.getActiveNovel())
    }

    @Test fun corruptedProtectedArchiveAndCorruptedStructureLeaveDataIntact() = runBlocking {
        seedRichData()
        val password = "StrongPass!".toCharArray()
        val archive = ByteArrayOutputStream().also { out ->
            manager().createBackup(out, options = BackupCreationOptions(password = password)).getOrThrow()
        }.toByteArray()
        val corrupted = archive.copyOf().also { bytes -> bytes[bytes.size - 10] = (bytes[bytes.size - 10].toInt() xor 0x5A).toByte()
        }
        assertTrue(manager().inspectBackup(ByteArrayInputStream(corrupted), corrupted.size.toLong(), password).isFailure)
        val damage = manager().restoreBackup(ByteArrayInputStream(corrupted), false, password)
        assertTrue(damage.isFailure)
        assertEquals("Данные не изменены при повреждённой копии", 1, db.velarisDao().getRealWorkoutCompletions().size)

        // Повреждение защищённого заголовка (AAD) также отклоняется без изменения данных.
        val badHeader = archive.copyOf().also { bytes -> bytes[14] = (bytes[14].toInt() xor 0x7F).toByte() }
        assertTrue(manager().restoreBackup(ByteArrayInputStream(badHeader), false, password).isFailure)
        assertEquals(1, db.velarisDao().getRealWorkoutCompletions().size)

        // Повреждённая структура JSON в обычном архиве.
        val plain = ByteArrayOutputStream().also { out -> manager().createBackup(out).getOrThrow() }.toByteArray()
        val entries = readZip(plain)
        entries[BackupManifest.REMINDERS_FILE_NAME] = "{not json".toByteArray()
        val manifest = JSONObject(String(entries.getValue(BackupManifest.MANIFEST_FILE_NAME)))
        val bad = writeZip(entries)
        val manifestFiles = manifest.getJSONObject("files")
        // Пересчитываем хэш, чтобы проверка дошла именно до структуры.
        manifestFiles.put(BackupManifest.REMINDERS_FILE_NAME, com.example.domain.MarkdownNovelParser.computeSha256Hex(entries.getValue(BackupManifest.REMINDERS_FILE_NAME)))
        entries[BackupManifest.MANIFEST_FILE_NAME] = manifest.toString().toByteArray()
        val badHashFixed = writeZip(entries)
        val structureResult = manager().restoreBackup(ByteArrayInputStream(badHashFixed), false)
        assertTrue(structureResult.isFailure)
        assertEquals(1, db.velarisDao().getRealWorkoutCompletions().size)
        assertNotNull(bad)
    }

    @Test fun restoreFailureRollsBackAllStoresAndInterruptedProcessRecoversJournal() = runBlocking {
        seedRichData("заметка до восстановления")
        val archive = ByteArrayOutputStream().also { out -> manager().createBackup(out, options = BackupCreationOptions(includeOporaNotes = true)).getOrThrow() }.toByteArray()

        // Меняем данные устройства на «другие» — именно они должны сохраниться при откате.
        val dao = db.velarisDao()
        dao.clearAllDataAtomically()
        dao.insertTrainingPlans(listOf(TrainingPlanEntity("device_plan", 1, "Текущий", "Личный", "2026-12-01", false)))
        prefs.updateSettings(BenchSignalSettings(soundEnabled = true, showBreathHints = true))
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        opora.edit().clear().putString("current", "opora-9").putString("note_opora-9", "текущая заметка").commit()
        ReminderScheduler.clearAll(context)
        ReminderStore.save(context, ReminderState.defaults().withConfig(
            ReminderConfig(ReminderKind.TRAINING_EVENING, enabled = true, hour = 19, minute = 45)
        ))

        val failing = manager()
        failing.afterExternalWritesHookForTests = { throw Error("simulated process death") }
        var endedWithError = false
        try {
            failing.restoreBackup(ByteArrayInputStream(archive), false)
        } catch (_: Error) {
            endedWithError = true
        } finally {
            failing.afterExternalWritesHookForTests = null
        }
        assertTrue("Симуляция завершения процесса должна прервать восстановление", endedWithError)
        assertTrue("Журнал отката сохранён на диске для следующего запуска",
            File(context.filesDir, "restore_journal/journal.json").isFile)

        // До восстановления на следующем запуске часть внешних хранилищ могла уже измениться.
        // Восстанавливаем согласованное состояние и проверяем данные устройства.
        val recovered = manager().recoverInterruptedRestore()
        assertEquals(BackupRestoreManager.JournalRecoveryStatus.RECOVERED, recovered.status)
        assertFalse(File(context.filesDir, "restore_journal/journal.json").exists())
        assertEquals(listOf("device_plan"), dao.getRealTrainingPlans().map { it.id })
        assertTrue(prefs.signalSettingsFlow.first().soundEnabled)
        assertEquals("opora-9", opora.getString("current", null))
        assertEquals("текущая заметка", opora.getString("note_opora-9", null))
        assertTrue(ReminderStore.load(context).config(ReminderKind.TRAINING_EVENING).enabled)
        assertEquals(19, ReminderStore.load(context).config(ReminderKind.TRAINING_EVENING).hour)
    }

    @Test fun restoreKeepsLocalAppLockSettingsAndDoesNotTransferOtherDeviceProtection() = runBlocking {
        seedRichData()
        val archive = ByteArrayOutputStream().also { out -> manager().createBackup(out).getOrThrow() }.toByteArray()
        AppSecurityStore.init(context)
        AppSecurityStore.setLockEnabled(true)
        AppSecurityStore.setAutoLockTimeoutSeconds(AppLockTimeout.MINUTES_5.seconds)
        AppSecurityStore.setHideRecentApps(true)
        AppSecurityStore.setBlockScreenshots(true)
        AppLockSession.resetForTests(AppSecuritySettings(
            lockEnabled = true,
            autoLockTimeoutSeconds = 300,
            hideRecentApps = true,
            blockScreenshots = true,
        ))
        assertTrue(manager().restoreBackup(ByteArrayInputStream(archive), false).isSuccess)
        val security = AppSecurityStore.current()
        assertTrue(security.lockEnabled)
        assertEquals(300, security.autoLockTimeoutSeconds)
        assertTrue(security.hideRecentApps)
        assertTrue(security.blockScreenshots)
        // Настройки защиты не попадают в содержимое архива.
        val manifest = JSONObject(String(readZip(archive).getValue(BackupManifest.MANIFEST_FILE_NAME)))
        assertFalse(manifest.getJSONArray("categories").toString().contains("security"))
    }
}
