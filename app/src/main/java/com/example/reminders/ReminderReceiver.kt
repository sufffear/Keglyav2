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
        val action = intent?.action.orEmpty()
        if (action.startsWith(REMINDER_ACTION_FIRE) ||
            action == REMINDER_ACTION_SNOOZE ||
            action == REMINDER_ACTION_SKIP
        ) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val kind = ReminderKind.fromId(intent?.getStringExtra(EXTRA_REMINDER_KIND))
                        ?: return@launch
                    when {
                        action.startsWith(REMINDER_ACTION_FIRE) -> ReminderScheduler.onFire(
                            appContext,
                            kind,
                            intent?.getIntExtra(EXTRA_REMINDER_ATTEMPT, 0) ?: 0
                        )
                        action == REMINDER_ACTION_SNOOZE -> ReminderScheduler.snooze(appContext, kind)
                        action == REMINDER_ACTION_SKIP -> ReminderScheduler.skipToday(appContext, kind)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        } else {
            ReminderScheduler.rescheduleAll(context.applicationContext)
        }
    }
}
