package com.example.ui

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderStore
import java.util.Calendar

internal const val OPEN_OPORA = "com.velaris.app.plus.OPEN_OPORA"

internal const val OPORA_PREFS_NAME = "opora_week"
internal const val KEY_EVENING_REMINDER = "evening_reminder"

/**
 * Совместимая обёртка над единым хранилищем напоминаний.
 * Старый ключ opora_week/evening_reminder переносится в ReminderStore при первой загрузке.
 */
internal object OporaReminder {
    fun enabled(context: Context): Boolean =
        ReminderStore.load(context).config(ReminderKind.OPORA_READING).enabled

    fun notificationsAllowed(context: Context): Boolean =
        ReminderScheduler.notificationsAllowed(context)

    fun setEnabled(context: Context, enabled: Boolean) {
        ReminderScheduler.updateState(context) { state ->
            state.withConfig(state.config(ReminderKind.OPORA_READING).copy(enabled = enabled))
        }
        if (!enabled) {
            ReminderScheduler.cancelNotification(context, ReminderKind.OPORA_READING)
        }
    }

    fun schedule(context: Context) {
        ReminderScheduler.rescheduleAll(context)
    }

    /** Совместимая немедленная доставка старого будильника «Опоры» (ID 1901). */
    fun deliver(context: Context) {
        if (!enabled(context)) return
        schedule(context)
        ReminderScheduler.postOporaNow(context)
    }
}

/** Старый будильник «Опоры»: доставка при срабатывании и перепланирование по системным событиям. */
class OporaReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (com.example.data.RestoreRecoveryGate.hasPendingRecoveryOrCleanup(context)) return
        if (intent.action == null) OporaReminder.deliver(context)
        else OporaReminder.schedule(context)
    }
}

/** Совместимая функция расчёта следующего вечера (используется тестами прежних версий). */
internal fun nextOporaEvening(now: Calendar): Long {
    val evening = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 20)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (!evening.after(now)) evening.add(Calendar.DAY_OF_MONTH, 1)
    return evening.timeInMillis
}
