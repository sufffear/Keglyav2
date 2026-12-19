package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCreationOptions
import com.example.data.BackupManifest
import com.example.data.BackupRestoreManager
import com.example.data.BenchSignalSettings
import com.example.data.CustomProgramEntity
import com.example.data.PreferencesRepository
import com.example.data.StoryRepository
import com.example.data.TrainingPlanEntity
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.domain.MarkdownNovelParser
import com.example.domain.SystemTimeProvider
import com.example.domain.VibrationProfile
import com.example.reminders.ReminderConfig
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderState
import com.example.reminders.ReminderStore
import com.example.ui.theme.VelarisThemeId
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class BackupCompatibilityTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: VelarisDatabase
    private lateinit var prefsStore: DataStore<Preferences>
    private lateinit var prefs: PreferencesRepository
    private lateinit var storyRepo: StoryRepository
    private lateinit var scope: CoroutineScope
    private lateinit var prefsFile: File
    private val clock = SystemTimeProvider()

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, VelarisDatabase::class.java)
            .allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        prefsFile = File(context.cacheDir, "backup-compat-${System.nanoTime()}.preferences_pb")
        prefsStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        prefs = PreferencesRepository(prefsStore)
        storyRepo = StoryRepository(context, db.velarisDao(), clock)
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "imported_books").deleteRecursively()
        File(context.filesDir, "restore_journal").deleteRecursively()
        ReminderScheduler.clearAll(context)
    }

    @After fun close() {
        db.close()
        scope.cancel()
        prefsFile.delete()
        File(context.filesDir, "imported_books").deleteRecursively()
        File(context.filesDir, "restore_journal").deleteRecursively()
    }

    private fun manager() = BackupRestoreManager(context, db.velarisDao(), prefs, storyRepo, clock)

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

    private suspend fun seedArchiveSource(includeNotes: Boolean = true): ByteArray {
        val dao = db.velarisDao()
        dao.clearAllDataAtomically()
        dao.insertTrainingPlans(listOf(
            TrainingPlanEntity("archive_plan", 1, "Архивный план", "Личный", "2026-11-07", false)
        ))
        dao.insertWorkoutCompletions(listOf(
            WorkoutCompletionEntity("archive_run", "archive_slot", "2026-11-07", 5000L, "MEDIUM", false)
        ))
        dao.upsertCustomProgram(CustomProgramEntity("archive_program", "Программа из архива"))
        storyRepo.importNeutralTestSample()
        prefs.updateSettings(BenchSignalSettings(
            soundEnabled = false,
            themeId = VelarisThemeId.SKY,
            showBreathHints = true,
            duckOtherApps = false,
            frozenDates = setOf("2026-11-01"),
            autoAdvancePeriodWorkouts = true,
            autoAdvanceDelaySeconds = 12,
            vibrationProfile = VibrationProfile.STANDARD,
            soundPreparationEnabled = true,
            vibrationTransitionEnabled = true,
        ))
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear()
            .putString("current", "opora-5")
            .putStringSet("favorites", setOf("opora-1"))
            .putString("note_opora-5", "заметка из архива")
            .commit()
        ReminderStore.save(context, ReminderState.defaults().withConfig(
            ReminderConfig(ReminderKind.TRAINING_MORNING, enabled = true, hour = 6, minute = 30)
        ))
        val out = ByteArrayOutputStream()
        manager().createBackup(out, options = BackupCreationOptions(includeOporaNotes = includeNotes)).getOrThrow()
        return out.toByteArray()
    }

    private suspend fun seedDeviceCurrent() {
        val dao = db.velarisDao()
        dao.clearAllDataAtomically()
        dao.insertTrainingPlans(listOf(
            TrainingPlanEntity("device_plan", 1, "Текущий план", "Личный", "2026-12-07", false)
        ))
        dao.insertWorkoutCompletions(listOf(
            WorkoutCompletionEntity("device_run", "device_slot", "2026-12-07", 7000L, "EASY", false)
        ))
        dao.upsertCustomProgram(CustomProgramEntity("keep_program", "Личная программа устройства"))
        File(context.filesDir, "imported_books").deleteRecursively()
        prefs.updateSettings(BenchSignalSettings(
            soundEnabled = true,
            themeId = VelarisThemeId.DAWN,
            showBreathHints = false,
            duckOtherApps = true,
            frozenDates = setOf("2026-12-01"),
            autoAdvancePeriodWorkouts = false,
            autoAdvanceDelaySeconds = 25,
            vibrationProfile = VibrationProfile.STRONG,
            soundPreparationEnabled = false,
            vibrationTransitionEnabled = false,
        ))
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear()
            .putString("current", "opora-9")
            .putStringSet("favorites", setOf("opora-2"))
            .putString("note_opora-5", "личная заметка устройства")
            .putString("note_opora-7", "вторая заметка устройства")
            .commit()
        ReminderStore.save(context, ReminderState.defaults().withConfig(
            ReminderConfig(ReminderKind.TRAINING_EVENING, enabled = true, hour = 20, minute = 15)
        ))
    }

    /** Преобразует текущий архив к реальному старому формату 1 или 2 (без новых категорий). */
    private fun toLegacyArchive(current: ByteArray, formatVersion: Int, stripNewPrefs: Boolean): ByteArray {
        val entries = readZip(current)
        val manifest = JSONObject(String(entries.getValue(BackupManifest.MANIFEST_FILE_NAME)))
        val files = manifest.getJSONObject("files")
        val removedFiles = listOf(
            BackupManifest.OPORA_PROGRESS_FILE_NAME,
            BackupManifest.OPORA_NOTES_FILE_NAME,
            BackupManifest.REMINDERS_FILE_NAME,
        )
        removedFiles.forEach { name ->
            entries.remove(name)
            files.remove(name)
        }
        manifest.put("formatVersion", formatVersion)
        manifest.remove("categories")
        manifest.remove("hasOporaProgress")
        manifest.remove("hasOporaNotes")
        manifest.remove("hasReminderSettings")
        manifest.remove("customProgramCount")
        if (formatVersion == 1) {
            manifest.remove("appVersion")
            manifest.put("appVersion", "0.5.0-v1.2")
        }
        val dbJson = JSONObject(String(entries.getValue(BackupManifest.DATABASE_EXPORT_FILE_NAME)))
        dbJson.remove("customPrograms")
        val dbBytes = dbJson.toString().toByteArray()
        entries[BackupManifest.DATABASE_EXPORT_FILE_NAME] = dbBytes
        files.put(BackupManifest.DATABASE_EXPORT_FILE_NAME, MarkdownNovelParser.computeSha256Hex(dbBytes))

        val prefsJson = JSONObject(String(entries.getValue(BackupManifest.PREFERENCES_FILE_NAME)))
        if (stripNewPrefs) {
            listOf(
                "showBreathHints", "duckOtherApps", "frozenDates",
                "autoAdvancePeriodWorkouts", "autoAdvanceDelaySeconds",
                "vibrationProfileId", "completedExtraPresetIdsCsv",
                "soundPreparationEnabled", "vibrationTransitionEnabled",
            ).forEach(prefsJson::remove)
        }
        val prefsBytes = prefsJson.toString().toByteArray()
        entries[BackupManifest.PREFERENCES_FILE_NAME] = prefsBytes
        files.put(BackupManifest.PREFERENCES_FILE_NAME, MarkdownNovelParser.computeSha256Hex(prefsBytes))
        entries[BackupManifest.MANIFEST_FILE_NAME] = manifest.toString().toByteArray()
        return writeZip(entries)
    }

    @Test fun version1ArchiveRestoresTrainingAndBookWithoutLosingNewCategoriesOrPrograms() = runBlocking {
        val v1 = toLegacyArchive(seedArchiveSource(includeNotes = true), formatVersion = 1, stripNewPrefs = true)
        val preview = manager().inspectBackup(ByteArrayInputStream(v1), v1.size.toLong()).getOrThrow()
        assertEquals(1, preview.formatVersion)
        assertFalse(preview.hasOporaProgress)
        assertFalse(preview.hasOporaNotes)
        assertFalse(preview.hasReminderSettings)
        assertFalse(preview.categories.contains(BackupManifest.CATEGORY_OPORA_NOTES))
        assertTrue(preview.hasBook)

        seedDeviceCurrent()
        val result = manager().restoreBackup(ByteArrayInputStream(v1), false)
        assertTrue("Восстановление v1: ${result.exceptionOrNull()}", result.isSuccess)
        val dao = db.velarisDao()
        assertEquals(listOf("archive_plan"), dao.getRealTrainingPlans().map { it.id })
        assertEquals(listOf("archive_run"), dao.getRealWorkoutCompletions().map { it.runId })
        assertEquals("Пользовательские программы сохраняются при отсутствии категории в старом архиве",
            listOf("keep_program"), dao.getAllCustomPrograms().map { it.id })
        assertNotNull("Книга из архива версии 1 восстановлена", dao.getActiveNovel())
        assertNotNull(storyRepo.readStoredOriginalBytes())
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        assertEquals("Прогресс «Опоры» сохраняется", "opora-9", opora.getString("current", null))
        assertEquals("Личные заметки сохраняются", "личная заметка устройства", opora.getString("note_opora-5", null))
        assertEquals("вторая заметка устройства", opora.getString("note_opora-7", null))
        val reminders = ReminderStore.load(context)
        assertTrue("Напоминания сохраняются", reminders.config(ReminderKind.TRAINING_EVENING).enabled)
        assertEquals(20, reminders.config(ReminderKind.TRAINING_EVENING).hour)

        val settings = prefs.signalSettingsFlow.first()
        assertFalse("Старое поле настроек из архива применено", settings.soundEnabled)
        assertEquals(VelarisThemeId.SKY, settings.themeId)
        assertFalse("Отсутствующее в v1 поле сохраняет значение устройства", settings.showBreathHints)
        assertTrue(settings.duckOtherApps)
        assertEquals(setOf("2026-12-01"), settings.frozenDates)
        assertFalse(settings.autoAdvancePeriodWorkouts)
        assertEquals(25, settings.autoAdvanceDelaySeconds)
        assertEquals(VibrationProfile.STRONG, settings.vibrationProfile)
        assertFalse(settings.soundPreparationEnabled)
        assertFalse(settings.vibrationTransitionEnabled)
    }

    @Test fun version2ArchiveRestoresWhilePreservingMissingCategoriesAndNotes() = runBlocking {
        val v2 = toLegacyArchive(seedArchiveSource(includeNotes = true), formatVersion = 2, stripNewPrefs = false)
        val preview = manager().inspectBackup(ByteArrayInputStream(v2), v2.size.toLong()).getOrThrow()
        assertEquals(2, preview.formatVersion)
        assertFalse(preview.hasOporaProgress)
        assertFalse(preview.hasOporaNotes)
        assertFalse(preview.hasReminderSettings)

        seedDeviceCurrent()
        val result = manager().restoreBackup(ByteArrayInputStream(v2), false)
        assertTrue("Восстановление v2: ${result.exceptionOrNull()}", result.isSuccess)
        val dao = db.velarisDao()
        assertEquals(listOf("archive_plan"), dao.getRealTrainingPlans().map { it.id })
        assertEquals(listOf("archive_run"), dao.getRealWorkoutCompletions().map { it.runId })
        assertEquals(listOf("keep_program"), dao.getAllCustomPrograms().map { it.id })
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        assertEquals("opora-9", opora.getString("current", null))
        assertEquals("личная заметка устройства", opora.getString("note_opora-5", null))
        assertEquals("вторая заметка устройства", opora.getString("note_opora-7", null))
        assertTrue(ReminderStore.load(context).config(ReminderKind.TRAINING_EVENING).enabled)
        assertFalse(prefs.signalSettingsFlow.first().soundEnabled)
    }

    @Test fun version3ArchiveRestoresAllCategories() = runBlocking {
        val v3 = seedArchiveSource(includeNotes = true)
        val preview = manager().inspectBackup(ByteArrayInputStream(v3), v3.size.toLong()).getOrThrow()
        assertEquals(3, preview.formatVersion)
        assertTrue(preview.categories.contains(BackupManifest.CATEGORY_OPORA_NOTES))
        assertTrue(preview.categories.contains(BackupManifest.CATEGORY_REMINDERS))

        seedDeviceCurrent()
        val result = manager().restoreBackup(ByteArrayInputStream(v3), false)
        assertTrue("Восстановление v3: ${result.exceptionOrNull()}", result.isSuccess)
        val dao = db.velarisDao()
        assertEquals(listOf("archive_plan"), dao.getRealTrainingPlans().map { it.id })
        assertEquals(listOf("archive_program"), dao.getAllCustomPrograms().map { it.id })
        val opora = context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
        assertEquals("opora-5", opora.getString("current", null))
        assertEquals("заметка из архива", opora.getString("note_opora-5", null))
        assertNull("Категория заметок v3 заменяет текущие заметки", opora.getString("note_opora-7", null))
        val reminders = ReminderStore.load(context)
        assertTrue(reminders.config(ReminderKind.TRAINING_MORNING).enabled)
        assertEquals(6, reminders.config(ReminderKind.TRAINING_MORNING).hour)
        assertFalse(reminders.config(ReminderKind.TRAINING_EVENING).enabled)
    }
}
