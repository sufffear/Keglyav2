package com.example.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.DataCategory
import com.example.reminders.ReminderStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DataOperationGuardTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        BenchSessionCoordinator.ensureInitialized(context)
        BenchSessionCoordinator.resetToIdle()
    }

    @After fun tearDown() {
        BenchSessionCoordinator.resetToIdle()
    }

    @Test fun deletionWithoutSystemConfirmationIsRejected() {
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit()
            .putString("note_opora-1", "сохранить").commit()
        BenchSessionCoordinator.deleteUserData(DataCategory.OPORA_NOTES, authorized = false)
        assertNotNull(BenchSessionCoordinator.dataOperationError.value)
        assertTrue(BenchSessionCoordinator.dataOperationError.value!!.contains("подтверждение"))
        assertEquals("сохранить",
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-1", null))
    }

    @Test fun deletionIsRejectedDuringActiveOrPausedWorkout() {
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit()
            .putString("note_opora-1", "сохранить").commit()
        assertTrue(BenchSessionCoordinator.startDemoSession())
        assertTrue(BenchSessionCoordinator.engineSnapshot.value.isActiveOrPaused)
        BenchSessionCoordinator.deleteUserData(DataCategory.OPORA_NOTES, authorized = true)
        assertNotNull(BenchSessionCoordinator.dataOperationError.value)
        assertTrue(BenchSessionCoordinator.dataOperationError.value!!.contains("тренировк"))
        assertEquals("сохранить",
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).getString("note_opora-1", null))
    }
}
