package com.example.ui

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OporaReminderTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun at(tz: String, y: Int, mo: Int, d: Int, h: Int, min: Int): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone(tz)).apply { clear(); set(y, mo, d, h, min, 0) }
    private fun at20(tz: String, y: Int, mo: Int, d: Int): Long = at(tz, y, mo, d, 20, 0).timeInMillis

    @Test fun nextOporaEveningIsStrictlyFutureAndDoesNotMutate() {
        val now = at("Europe/Moscow", 2026, Calendar.JUNE, 15, 19, 59)
        val before = now.timeInMillis
        val zone = now.timeZone.id
        assertEquals(at20("Europe/Moscow", 2026, Calendar.JUNE, 15), nextOporaEvening(now))
        assertEquals(before, now.timeInMillis)
        assertEquals(zone, now.timeZone.id)
        val exact = at("Europe/Moscow", 2026, Calendar.JUNE, 15, 20, 0)
        assertEquals(at20("Europe/Moscow", 2026, Calendar.JUNE, 16), nextOporaEvening(exact))
    }

    @Test fun nextOporaEveningHandlesDst() {
        val spring = at("America/New_York", 2026, Calendar.MARCH, 7, 21, 0)
        assertEquals(at20("America/New_York", 2026, Calendar.MARCH, 8), nextOporaEvening(spring))
        val fall = at("America/New_York", 2026, Calendar.OCTOBER, 31, 21, 0)
        assertEquals(at20("America/New_York", 2026, Calendar.NOVEMBER, 1), nextOporaEvening(fall))
    }

    @Test fun disabledByDefaultAndOptInSchedulesAlarm() {
        assertFalse(OporaReminder.enabled(context))
        OporaReminder.setEnabled(context, true)
        assertTrue(OporaReminder.enabled(context))
        val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test fun blockedNotificationsDoNotPost() {
        val manager = context.getSystemService(NotificationManager::class.java)
        OporaReminder.setEnabled(context, true)
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(OporaReminder.notificationsAllowed(context))
        OporaReminder.deliver(context)
        assertNull(shadowOf(manager).getNotification(1901))
        shadowOf(manager).setNotificationsEnabled(true)
        assertTrue(OporaReminder.notificationsAllowed(context))
    }

    @Test fun deliverWhenEnabledPostsNeutralId1901() {
        OporaReminder.setEnabled(context, true)
        OporaReminder.deliver(context)
        val notifications = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
        val notification = requireNotNull(notifications.getNotification(1901))
        assertEquals("Velaris", notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals("Время для короткой паузы", notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals(OPEN_OPORA, shadowOf(notification.contentIntent).savedIntent.action)
        assertEquals(1, notifications.size())
    }

    @Test fun receiverDeliversAndDisablingCancelsAlarmAndNotification() {
        OporaReminder.setEnabled(context, true)
        OporaReminderReceiver().onReceive(context, Intent(context, OporaReminderReceiver::class.java))
        val alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
        val notifications = shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
        assertNotNull(notifications.getNotification(1901))
        assertFalse(alarms.scheduledAlarms.isEmpty())
        OporaReminder.setEnabled(context, false)
        assertFalse(OporaReminder.enabled(context))
        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertEquals(0, notifications.size())
    }
}
