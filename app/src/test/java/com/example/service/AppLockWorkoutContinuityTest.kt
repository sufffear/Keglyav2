package com.example.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.domain.RunStatus
import com.example.security.AppLockSession
import com.example.security.AppSecuritySettings
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppLockWorkoutContinuityTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        BenchSessionCoordinator.ensureInitialized(context)
        BenchSessionCoordinator.resetToIdle()
        AppLockSession.resetProcessForTests()
        AppLockSession.resetForTests(AppSecuritySettings())
    }

    @After fun tearDown() {
        BenchSessionCoordinator.resetToIdle()
        AppLockSession.resetProcessForTests()
    }

    private fun sendAction(service: BenchTimerService, action: String, runId: String? = null) {
        val intent = Intent(service, BenchTimerService::class.java).apply {
            this.action = action
            if (runId != null) putExtra(BenchTimerService.EXTRA_RUN_ID, runId)
        }
        service.onStartCommand(intent, 0, 1)
    }

    @Test fun appLockDoesNotPauseOrDuplicateActiveWorkoutAndEmergencyStopStaysAvailable() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            sendAction(service, BenchTimerService.ACTION_START_DEMO)
            val runId = requireNotNull(BenchSessionCoordinator.engineSnapshot.value.runId)
            var guard = 0
            while (BenchSessionCoordinator.engineSnapshot.value.status == RunStatus.PREPARING && guard < 400) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(50))
                BenchSessionCoordinator.onServiceTick()
                guard++
            }
            assertEquals(RunStatus.RUNNING, BenchSessionCoordinator.engineSnapshot.value.status)
            val before = BenchSessionCoordinator.engineSnapshot.value
            val completionsBefore = BenchSessionCoordinator.realCompletionsCount.value

            // Блокировка приложения (как при возврате из фона): содержимое скрыто, сессия продолжает работать.
            AppLockSession.resetForTests(AppSecuritySettings(lockEnabled = true, autoLockTimeoutSeconds = 0))
            assertTrue(AppLockSession.locked.value)
            assertEquals(runId, BenchSessionCoordinator.engineSnapshot.value.runId)
            assertEquals(RunStatus.RUNNING, BenchSessionCoordinator.engineSnapshot.value.status)
            assertFalse(BenchSessionCoordinator.engineSnapshot.value.isStopDialogVisible)

            repeat(5) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(1000))
                BenchSessionCoordinator.onServiceTick()
            }
            val afterTicks = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.RUNNING, afterTicks.status)
            assertEquals(runId, afterTicks.runId)
            assertTrue("Таймер тренировки продолжает идти под блокировкой",
                afterTicks.confirmedActiveMs >= before.confirmedActiveMs)
            assertTrue(BenchSessionCoordinator.isServiceForeground.value)

            // Уведомление и экстренная остановка остаются доступны с экрана блокировки.
            val manager = context.getSystemService(NotificationManager::class.java)
            val notification = shadowOf(manager).getNotification(BenchTimerService.NOTIFICATION_ID)
            assertNotNull("Уведомление активной тренировки остаётся в системе", notification)
            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, runId)
            assertEquals(RunStatus.PAUSED, BenchSessionCoordinator.engineSnapshot.value.status)
            assertTrue(BenchSessionCoordinator.engineSnapshot.value.isStopDialogVisible)
            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, runId)
            assertEquals(RunStatus.STOPPED, BenchSessionCoordinator.engineSnapshot.value.status)
            assertFalse(BenchSessionCoordinator.engineSnapshot.value.isStopDialogVisible)
            assertEquals("Остановка без зачёта не создаёт завершение",
                completionsBefore, BenchSessionCoordinator.realCompletionsCount.value)
        } finally {
            controller.destroy()
        }
    }
}
