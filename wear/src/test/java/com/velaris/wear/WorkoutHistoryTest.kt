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

    @Test
    fun interruptedRunRestoresOnlyConfirmedTimeAndCompletesOnce() {
        var now = 0L
        val program = watchPrograms.first().copy(repetitions = 1)
        WorkoutHistory(context).use { db ->
            val session = WorkoutSession({ now }, { 0L }, { true }, {}, {}, checkpoint = db::checkpoint)
            session.start(program)
            now += 3000
            session.tick()
            now += 450
            session.pause()
        }
        now += 100000
        WorkoutHistory(context).use { db ->
            val point = requireNotNull(db.pending())
            assertEquals(550L, point.remaining)
            val resumed = WorkoutSession({ now }, { now }, { db.save(it); true }, {}, {})
            resumed.restore(point)
            assertEquals(com.example.domain.RunStatus.INTERRUPTED, resumed.state.value.status)
            assertEquals(550L, resumed.state.value.phaseRemainingMs)
            resumed.continueInterrupted()
            for (ms in listOf(3000L, 550L, 1000L)) {
                now += ms
                resumed.tick()
            }
            assertEquals(point.id, db.list().single().id)
            assertEquals(null, db.pending())
        }
    }

    @Test
    fun upgradesVersionOneWithoutLosingHistory() {
        val existing = CompletedWorkout("one", 10, "Before", 2000)
        WorkoutHistory(context).use {
            it.save(existing)
            it.writableDatabase.execSQL("DROP TABLE pending_run")
            it.writableDatabase.version = 1
        }
        WorkoutHistory(context).use {
            assertEquals(null, it.pending())
            assertEquals(existing, it.list().single())
        }
    }
}
