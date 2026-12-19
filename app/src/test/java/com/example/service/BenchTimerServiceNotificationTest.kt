package com.example.service

import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.PhaseType
import com.example.domain.RunStatus
import com.example.domain.DEFAULT_DEMO_PROTOCOLS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BenchTimerServiceNotificationTest {

    @Test
    fun activeWorkoutNotificationIsPrivateAndPublicVersionIsNeutral() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val service = controller.get()
            val snapshot = PhaseEngineSnapshot(
                status = RunStatus.RUNNING,
                protocol = DEFAULT_DEMO_PROTOCOLS.first(),
                currentPhase = PhaseType.CONTRACTION,
                currentRepetition = 3,
                totalRepetitions = 10,
                phaseRemainingMs = 5_000L,
                phaseDurationMs = 5_000L,
                totalActiveDurationMs = 60_000L,
                isCustomProgram = true,
                currentBlockName = "Секретный блок",
            )
            val method = BenchTimerService::class.java.getDeclaredMethod(
                "buildSessionNotification",
                PhaseEngineSnapshot::class.java,
            ).apply { isAccessible = true }
            val notification = method.invoke(service, snapshot) as Notification

            assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
            val mainText = notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            assertTrue("Полная версия должна содержать детали для разблокированного устройства", mainText.contains("Секретный блок"))
            assertTrue("Кнопки управления должны оставаться в полной версии", notification.actions?.isNotEmpty() == true)

            val publicVersion = requireNotNull(notification.publicVersion)
            val publicTitle = publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val publicText = publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
            val context = ApplicationProvider.getApplicationContext<android.content.Context>()
            assertEquals(context.getString(R.string.notification_public_title), publicTitle)
            assertEquals(context.getString(R.string.notification_public_text), publicText)
            val publicCombined = "$publicTitle $publicText"
            listOf("Секретный", "блок", "Удержание", "3/10", "5 с").forEach { secret ->
                assertFalse("Публичная версия не должна содержать «$secret»", publicCombined.contains(secret))
            }
            assertTrue("Публичная версия не должна содержать кнопки управления", publicVersion.actions.isNullOrEmpty())
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun sessionChannelUsesPrivateLockscreenVisibility() {
        val controller = Robolectric.buildService(BenchTimerService::class.java).create()
        try {
            val manager = ApplicationProvider.getApplicationContext<android.content.Context>()
                .getSystemService(NotificationManager::class.java)
            val channel = requireNotNull(manager.getNotificationChannel(BenchTimerService.CHANNEL_ID))
            assertEquals(Notification.VISIBILITY_PRIVATE, channel.lockscreenVisibility)
        } finally {
            controller.destroy()
        }
    }
}
