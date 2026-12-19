package com.example

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupCreationOptions
import com.example.data.BackupCrypto
import com.example.data.BackupManifest
import com.example.data.BackupRestoreManager
import com.example.data.BackupWrongPasswordException
import com.example.data.BenchSignalSettings
import com.example.data.PreferencesRepository
import com.example.data.StoryRepository
import com.example.data.TrainingPlanEntity
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.domain.SystemTimeProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
@Config(sdk = [28, 33, 36])
class BackupCryptoCompatibilityTest {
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
        prefsFile = File(context.cacheDir, "crypto-compat-${System.nanoTime()}.preferences_pb")
        prefsStore = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        prefs = PreferencesRepository(prefsStore)
        storyRepo = StoryRepository(context, db.velarisDao(), clock)
        File(context.filesDir, "imported_books").deleteRecursively()
        File(context.filesDir, "restore_journal").deleteRecursively()
    }

    @After fun close() {
        db.close()
        scope.cancel()
        prefsFile.delete()
        File(context.filesDir, "restore_journal").deleteRecursively()
    }

    private fun manager() = BackupRestoreManager(context, db.velarisDao(), prefs, storyRepo, clock)

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    @Test fun pbkdf2HmacSha256MatchesStandardRfc8018VectorsForBothImplementations() {
        val vector1 = "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b"
        val vector2 = "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43"
        val salt = "salt".toByteArray(Charsets.UTF_8)
        assertEquals(vector1, hex(BackupCrypto.deriveKey("password".toCharArray(), salt, 1)))
        assertEquals(vector1, hex(BackupCrypto.deriveKeyFallbackForTests("password".toCharArray(), salt, 1)))
        assertEquals(vector2, hex(BackupCrypto.deriveKey("password".toCharArray(), salt, 2)))
        assertEquals(vector2, hex(BackupCrypto.deriveKeyFallbackForTests("password".toCharArray(), salt, 2)))
    }

    @Test fun encryptedBackupRoundTripUsesStableContainerFormatOnSupportedAndroid() = runBlocking {
        db.velarisDao().insertTrainingPlans(listOf(
            TrainingPlanEntity("compat_plan", 1, "Переносимый план", "Личный", "2026-11-07", false)
        ))
        db.velarisDao().insertWorkoutCompletions(listOf(
            WorkoutCompletionEntity("compat_run", "compat_slot", "2026-11-07", 1000L, null, false)
        ))
        prefs.updateSettings(BenchSignalSettings(soundEnabled = false))
        val password = "Compat-Pass-42!".toCharArray()
        val archive = ByteArrayOutputStream().also { out ->
            manager().createBackup(out, options = BackupCreationOptions(password = password))
                .getOrThrow()
        }.toByteArray()
        assertEquals("VELARISENC1\n", String(archive.copyOfRange(0, 12), Charsets.US_ASCII))
        val wrong = manager().inspectBackup(ByteArrayInputStream(archive), archive.size.toLong(), "wrong".toCharArray())
        assertTrue(wrong.exceptionOrNull() is BackupWrongPasswordException)
        val preview = manager().inspectBackup(ByteArrayInputStream(archive), archive.size.toLong(), password).getOrThrow()
        assertTrue(preview.isEncrypted)
        assertEquals(BackupManifest.CURRENT_FORMAT_VERSION, preview.formatVersion)
        assertEquals(1, preview.workoutCount)
        assertFalse(String(archive, Charsets.ISO_8859_1).contains("Compat-Pass-42!"))

        db.velarisDao().deleteRealTrainingPlans()
        db.velarisDao().deleteRealWorkoutCompletions()
        prefs.updateSettings(BenchSignalSettings(soundEnabled = true))
        val restore = manager().restoreBackup(ByteArrayInputStream(archive), false, password)
        assertTrue("Восстановление защищённой копии: ${restore.exceptionOrNull()}", restore.isSuccess)
        assertEquals(listOf("compat_plan"), db.velarisDao().getRealTrainingPlans().map { it.id })
        assertFalse(prefs.signalSettingsFlow.first().soundEnabled)
    }
}
