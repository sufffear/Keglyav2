package com.example.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Приём будильников напоминаний, действий уведомлений и системных событий перепланирования. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (com.example.data.RestoreRecoveryGate.hasPendingRecoveryOrCleanup(context)) {
            // Журнал восстановления или незавершённая очистка обрабатываются при следующем запуске приложения.
            return
        }
        val action = intent?.action.orEmpty()
        if (action.startsWith(REMINDER_ACTION_FIRE) ||
            action == REMINDER_ACTION_SNOOZE ||
            action == REMINDER_ACTION_SKIP
        ) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            val kind = ReminderKind.fromId(intent?.getStringExtra(EXTRA_REMINDER_KIND))
            val eventId = intent?.getStringExtra(EXTRA_REMINDER_EVENT_ID)
            val attempt = intent?.getIntExtra(EXTRA_REMINDER_ATTEMPT, 0) ?: 0
            val sourceId = intent?.getStringExtra(EXTRA_REMINDER_SOURCE_ID)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (kind != null) {
                        when {
                            action.startsWith(REMINDER_ACTION_FIRE) -> {
                                if (eventId != null) {
                                    ReminderScheduler.onFire(appContext, kind, eventId)
                                } else {
                                    ReminderScheduler.onFire(appContext, kind, attempt)
                                }
                            }
                            action == REMINDER_ACTION_SNOOZE -> {
                                ReminderScheduler.snooze(appContext, kind, sourceId)
                            }
                            action == REMINDER_ACTION_SKIP -> {
                                ReminderScheduler.skipToday(appContext, kind, sourceId)
                            }
                        }
                    }
                } finally {
                    pendingResult?.finish()
                }
            }
        } else {
            // BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, DATE_CHANGED, MY_PACKAGE_REPLACED.
            ReminderScheduler.rescheduleAll(context.applicationContext)
        }
    }
}
