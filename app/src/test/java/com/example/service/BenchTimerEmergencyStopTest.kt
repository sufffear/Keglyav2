package com.example.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.FreeIntervalTemplateEntity
import com.example.domain.RunStatus
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.After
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
class BenchTimerEmergencyStopTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        BenchSessionCoordinator.ensureInitialized(context)
        BenchSessionCoordinator.resetToIdle()
    }

    @After
    fun tearDown() {
        BenchSessionCoordinator.resetToIdle()
    }

    private fun sendAction(service: BenchTimerService, action: String, runId: String? = null) {
        val intent = Intent(service, BenchTimerService::class.java).apply {
            this.action = action
            if (runId != null) putExtra(BenchTimerService.EXTRA_RUN_ID, runId)
        }
        service.onStartCommand(intent, 0, 1)
    }

    private fun startSession(service: BenchTimerService): String {
        sendAction(service, BenchTimerService.ACTION_START_DEMO)
        val snapshot = BenchSessionCoordinator.engineSnapshot.value
        assertEquals(
            "status=${snapshot.status}, reason=${snapshot.interruptionReason}, log=${BenchSessionCoordinator.eventLog.value.takeLast(4)}",
            RunStatus.PREPARING,
            snapshot.status,
        )
        return requireNotNull(snapshot.runId)
    }

    private fun advanceUntilRunning() {
        var guard = 0
        while (BenchSessionCoordinator.engineSnapshot.value.status == RunStatus.PREPARING && guard < 400) {
            ShadowSystemClock.advanceBy(Duration.ofMillis(50))
            BenchSessionCoordinator.onServiceTick()
            guard++
        }
        assertEquals(RunStatus.RUNNING, BenchSessionCoordinator.engineSnapshot.value.status)
    }

    private fun notificationActions(): List<String> {
        val manager = context.getSystemService(NotificationManager::class.java)
        val notification = shadowOf(manager).getNotification(BenchTimerService.NOTIFICATION_ID)
            ?: return emptyList()
        return notification.actions?.map { it.title.toString() }.orEmpty()
    }

    @Test
    fun emergencyStopFromNotificationPausesRunningAndConfirmsStopWithoutCredit() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            val runId = startSession(service)
            advanceUntilRunning()

            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, runId)
            var snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals("Первое нажатие сразу ставит на паузу", RunStatus.PAUSED, snapshot.status)
            assertTrue("Показано подтверждение остановки", snapshot.isStopDialogVisible)
            val actions = notificationActions()
            assertTrue(actions.contains("Завершить без зачёта"))
            assertTrue(actions.contains("Продолжить"))

            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, runId)
            snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.STOPPED, snapshot.status)
            assertFalse(snapshot.isStopDialogVisible)
            assertFalse(BenchSessionCoordinator.isWakeLockHeld.value)
            assertFalse(BenchSessionCoordinator.isServiceForeground.value)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun emergencyStopFromNotificationWorksDuringPreparation() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            val runId = startSession(service)
            assertEquals(RunStatus.PREPARING, BenchSessionCoordinator.engineSnapshot.value.status)

            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, runId)
            var snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.PAUSED, snapshot.status)
            assertTrue(snapshot.isStopDialogVisible)
            assertTrue(notificationActions().contains("Завершить без зачёта"))

            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, runId)
            snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.STOPPED, snapshot.status)
            assertFalse(BenchSessionCoordinator.isWakeLockHeld.value)
            assertFalse(BenchSessionCoordinator.isServiceForeground.value)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun cancelStopAndContinueFromNotificationResumesSession() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            val runId = startSession(service)
            advanceUntilRunning()

            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, runId)
            sendAction(service, BenchTimerService.ACTION_CANCEL_STOP, runId)
            var snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.PAUSED, snapshot.status)
            assertFalse(snapshot.isStopDialogVisible)
            // После отмены подтверждения обычный вызов остановки не завершает тренировку.
            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, runId)
            assertEquals(RunStatus.PAUSED, BenchSessionCoordinator.engineSnapshot.value.status)

            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, runId)
            assertTrue(BenchSessionCoordinator.engineSnapshot.value.isStopDialogVisible)
            sendAction(service, BenchTimerService.ACTION_RESUME_MANUAL, runId)
            snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.PREPARING, snapshot.status)
            assertFalse(snapshot.isStopDialogVisible)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun staleNotificationCommandFromPreviousSessionDoesNotStopNewWorkout() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            val firstRunId = startSession(service)
            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, firstRunId)
            val manager = context.getSystemService(NotificationManager::class.java)
            val oldNotification = requireNotNull(
                shadowOf(manager).getNotification(BenchTimerService.NOTIFICATION_ID)
            )
            val oldConfirmIntent = shadowOf(
                requireNotNull(oldNotification.actions)
                    .first { it.title.toString() == "Завершить без зачёта" }
                    .actionIntent
            ).savedIntent
            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, firstRunId)
            assertEquals(RunStatus.STOPPED, BenchSessionCoordinator.engineSnapshot.value.status)

            val secondRunId = startSession(service)
            assertTrue(firstRunId != secondRunId)

            // Старый PendingIntent из уведомления предыдущей сессии и команды со старым runId.
            service.onStartCommand(oldConfirmIntent, 0, 1)
            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, firstRunId)
            sendAction(service, BenchTimerService.ACTION_PAUSE_FROM_NOTIFICATION, firstRunId)
            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, firstRunId)
            sendAction(service, BenchTimerService.ACTION_RESUME_MANUAL, firstRunId)

            val snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.PREPARING, snapshot.status)
            assertEquals(secondRunId, snapshot.runId)
            assertFalse(snapshot.isStopDialogVisible)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun emergencyStopFromPausedSessionPausesAndConfirmsStop() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            val runId = startSession(service)
            advanceUntilRunning()
            sendAction(service, BenchTimerService.ACTION_PAUSE_FROM_NOTIFICATION, runId)
            assertEquals(RunStatus.PAUSED, BenchSessionCoordinator.engineSnapshot.value.status)
            assertFalse(BenchSessionCoordinator.engineSnapshot.value.isStopDialogVisible)

            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, runId)
            var snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.PAUSED, snapshot.status)
            assertTrue(snapshot.isStopDialogVisible)
            assertTrue(notificationActions().contains("Завершить без зачёта"))

            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, runId)
            snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.STOPPED, snapshot.status)
            assertFalse(BenchSessionCoordinator.isWakeLockHeld.value)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun emergencyStopConfirmationWorksWithPocketModeEnabled() {
        val previousSettings = BenchSessionCoordinator.settings.value
        BenchSessionCoordinator.updateSettings { it.copy(pocketModeEnabled = true) }
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            assertTrue(BenchSessionCoordinator.settings.value.pocketModeEnabled)
            val runId = startSession(service)
            advanceUntilRunning()

            sendAction(service, BenchTimerService.ACTION_EMERGENCY_STOP, runId)
            var snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.PAUSED, snapshot.status)
            assertTrue(snapshot.isStopDialogVisible)
            assertTrue(notificationActions().contains("Завершить без зачёта"))

            sendAction(service, BenchTimerService.ACTION_CONFIRM_STOP, runId)
            snapshot = BenchSessionCoordinator.engineSnapshot.value
            assertEquals(RunStatus.STOPPED, snapshot.status)
            assertFalse(BenchSessionCoordinator.isWakeLockHeld.value)
        } finally {
            controller.destroy()
            BenchSessionCoordinator.updateSettings {
                it.copy(pocketModeEnabled = previousSettings.pocketModeEnabled)
            }
        }
    }

    @Test
    fun naturalCompletionReleasesAudioFocusAndServiceResources() {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val previousSettings = BenchSessionCoordinator.settings.value
        val prefsRepository = com.example.data.PreferencesRepository(context)
        kotlinx.coroutines.runBlocking {
            prefsRepository.updateSettings(
                previousSettings.copy(soundEnabled = true, duckOtherApps = true)
            )
        }
        BenchSessionCoordinator.updateSettings { it.copy(soundEnabled = true, duckOtherApps = true) }
        val settingsDeadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < settingsDeadline &&
            !(BenchSessionCoordinator.settings.value.soundEnabled && BenchSessionCoordinator.settings.value.duckOtherApps)
        ) {
            Thread.sleep(20)
        }
        runCatching { audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL }
        val template = FreeIntervalTemplateEntity(
            slotIndex = 4,
            name = "Короткий тест",
            targetDurationMinutes = 0,
            targetDurationSeconds = 2,
            contractionSec = 1,
            relaxationSec = 1,
            isConfigured = true,
        )
        assertTrue(template.isValid)
        val started = BenchSessionCoordinator.startFreeSession(template)
        assertTrue("Свободная тренировка должна запуститься", started)
        assertEquals(RunStatus.PREPARING, BenchSessionCoordinator.engineSnapshot.value.status)
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            sendAction(service, BenchTimerService.ACTION_START_FREE)
            assertTrue(BenchSessionCoordinator.isServiceForeground.value)
            assertTrue(BenchSessionCoordinator.isWakeLockHeld.value)
            val focusLogs = BenchSessionCoordinator.eventLog.value
            assertTrue(
                "Аудиофокус должен быть получен при старте: ${focusLogs.take(5).map { it.message }}",
                focusLogs.any { it.category == "AUDIO_FOCUS" && it.message.contains("Аудиофокус получен") }
            )
            val releasesBefore = focusLogs.count { it.message.contains("Аудиофокус освобождён") }

            var guard = 0
            while (BenchSessionCoordinator.engineSnapshot.value.status != RunStatus.COMPLETED && guard < 600) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(50))
                BenchSessionCoordinator.onServiceTick()
                guard++
            }
            assertEquals("Тренировка должна завершиться естественно",
                RunStatus.COMPLETED, BenchSessionCoordinator.engineSnapshot.value.status)
            val releasesAfter = BenchSessionCoordinator.eventLog.value
                .count { it.message.contains("Аудиофокус освобождён") }
            assertTrue(
                "Естественное завершение освобождает аудиофокус (было $releasesBefore, стало $releasesAfter)",
                releasesAfter > releasesBefore
            )

            // Фоновый цикл службы замечает COMPLETED, снимает WakeLock и уведомление, затем останавливается.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
            assertFalse("WakeLock освобождён после завершения", BenchSessionCoordinator.isWakeLockHeld.value)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2000))
            assertFalse("Foreground-уведомление снято после завершения", BenchSessionCoordinator.isServiceForeground.value)
        } finally {
            controller.destroy()
            BenchSessionCoordinator.updateSettings {
                it.copy(
                    soundEnabled = previousSettings.soundEnabled,
                    duckOtherApps = previousSettings.duckOtherApps,
                )
            }
            kotlinx.coroutines.runBlocking {
                prefsRepository.updateSettings(
                    previousSettings.copy(
                        soundEnabled = previousSettings.soundEnabled,
                        duckOtherApps = previousSettings.duckOtherApps,
                    )
                )
            }
        }
    }
}
