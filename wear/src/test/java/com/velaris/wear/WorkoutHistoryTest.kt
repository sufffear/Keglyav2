package com.velaris.wear

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WorkoutHistoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    @After
    fun clearHistory() {
        context.deleteDatabase("workout-history.db")
    }

    @Test
    fun identicalRunIdIsPersistedOnceAndHistorySurvivesReopening() {
        val first = CompletedWorkout("first", 30, "Быстрые сокращения", 200_000)
        val second = CompletedWorkout("second", 60, "Длительные удержания", 350_000)
        WorkoutHistory(context).use { history ->
            history.save(first)
            history.save(first)
            history.save(second)
        }
        WorkoutHistory(context).use { history ->
            assertEquals(listOf(second, first), history.list())
        }
    }
}
