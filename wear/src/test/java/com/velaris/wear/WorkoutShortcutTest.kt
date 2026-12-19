package com.velaris.wear

import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WorkoutShortcutTest {
    private val app = ApplicationProvider.getApplicationContext<VelarisApplication>()

    @Test
    fun upgradeCanUseLastCompletedProgramUntilANewOneIsStarted() {
        app.history.save(CompletedWorkout("old", 20, watchPrograms[0].titleRu, 200_000))
        app.history.save(CompletedWorkout("new", 40, watchPrograms[2].titleRu, 600_000))
        assertEquals("long", app.lastProgram.value)
    }

    @Test
    fun validTileLaunchEnqueuesOneWorkoutAndConsumesItsExtras() {
        setLastProgram()
        val launcher = tileIntent(app.tileToken)
        val activity = Robolectric.buildActivity(MainActivity::class.java, launcher).setup().get()
        // Запуск после восстановления сессии в фоне: дожидаемся результата, не ослабляя проверки.
        val start = awaitNextStartedService(activity)
        assertEquals(WorkoutService::class.java.name, start?.component?.className)
        assertEquals("sustained", start?.getStringExtra(WorkoutService.EXTRA_PROGRAM))
        assertNull(activity.intent.getStringExtra(WorkoutTileService.EXTRA_TILE_TOKEN))
        assertNull(shadowOf(activity).nextStartedService)
    }

    @Test
    fun untrustedTileExtrasDoNotStartAWorkout() {
        setLastProgram()
        val launcher = tileIntent("untrusted")
        val activity = Robolectric.buildActivity(MainActivity::class.java, launcher).setup().get()
        assertNull(shadowOf(activity).nextStartedService)
    }

    private fun awaitNextStartedService(activity: MainActivity): Intent? {
        val shadow = shadowOf(activity)
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            val started = shadow.nextStartedService
            if (started != null) return started
            Thread.sleep(10)
        }
        shadowOf(Looper.getMainLooper()).idle()
        return shadow.nextStartedService
    }

    private fun setLastProgram() {
        app.getSharedPreferences("workout-shortcuts", Context.MODE_PRIVATE)
            .edit().putString("last_program", "sustained").commit()
    }

    private fun tileIntent(token: String) = Intent(app, MainActivity::class.java)
        .putExtra(WorkoutTileService.EXTRA_TILE_PROGRAM, "sustained")
        .putExtra(WorkoutTileService.EXTRA_TILE_TOKEN, token)
}
