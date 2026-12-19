package com.example.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.VelarisDatabase
import com.example.service.BenchSessionCoordinator
import com.example.ui.OPEN_OPORA
import com.example.ui.OporaReminderReceiver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal const val REMINDER_CHANNEL_ID = "velaris_evening"
internal const val REMINDER_ACTION_FIRE = "com.example.reminders.action.FIRE"
internal const val REMINDER_ACTION_SNOOZE = "com.example.reminders.action.SNOOZE"
internal const val REMINDER_ACTION_SKIP = "com.example.reminders.action.SKIP"
internal const val EXTRA_REMINDER_KIND = "reminder_kind"
internal const val EXTRA_REMINDER_ATTEMPT = "reminder_attempt"
internal const val OPEN_PLAN = "com.velaris.app.plus.OPEN_PLAN"
private const val REQUEST_BASE = 5100
private const val LEGACY_OPORA_REQUEST_CODE = 1901

internal data class TrainingPlanStatus(val total: Int, val completed: Int) {
    val shouldSkip: Boolean get() = total == 0 || completed >= total
    val partial: Boolean get() = completed in 1 until total
}

internal object ReminderScheduler {
    fun notificationsAllowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return false
        return Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(REMINDER_CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun rescheduleAll(context: Context) {
        val state = ReminderStore.load(context)
        cancelLegacyAlarm(context)
        val now = System.currentTimeMillis()
        for (kind in ReminderKind.entries) {
            for (slot in 0..2) cancelAlarm(context, kind, slot)
            val cfg = state.config(kind)
            if (cfg.enabled && cfg.daysMask != 0) {
                val at = nextTriggerMillis(state, kind, now) ?: continue
                scheduleAlarm(context, kind, slot = 0, triggerAt = at, attempt = 0)
            }
        }
    }

    fun nextTriggerMillis(state: ReminderState, kind: ReminderKind, nowMillis: Long): Long? {
        val cfg = state.config(kind)
        if (!cfg.enabled || cfg.daysMask == 0) return null
        val cal = Calendar.getInstance()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        for (offset in 0..15) {
            cal.timeInMillis = nowMillis
            cal.add(Calendar.DAY_OF_YEAR, offset)
            cal.set(Calendar.HOUR_OF_DAY, cfg.hour.coerceIn(0, 23))
            cal.set(Calendar.MINUTE, cfg.minute.coerceIn(0, 59))
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dayIndex = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Пн=0 … Вс=6
            if (!cfg.isDayEnabled(dayIndex)) continue
            if (cal.timeInMillis <= nowMillis) continue
            val localDate = dateFormat.format(Date(cal.timeInMillis))
            if (state.skippedDates[kind] == localDate) continue
            return cal.timeInMillis
        }
        return null
    }

    private fun scheduleNextRegular(
        context: Context,
        state: ReminderState,
        kind: ReminderKind,
        nowMillis: Long,
    ) {
        cancelAlarm(context, kind, 0)
        val at = nextTriggerMillis(state, kind, nowMillis) ?: return
        scheduleAlarm(context, kind, slot = 0, triggerAt = at, attempt = 0)
    }

    private fun requestCode(kind: ReminderKind, slot: Int): Int =
        REQUEST_BASE + kind.ordinal * 10 + slot

    private fun fireAction(kind: ReminderKind, slot: Int): String =
        "$REMINDER_ACTION_FIRE:${kind.id}:$slot"

    private fun alarmIntent(context: Context, kind: ReminderKind, slot: Int, attempt: Int): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            action = fireAction(kind, slot)
            putExtra(EXTRA_REMINDER_KIND, kind.id)
            putExtra(EXTRA_REMINDER_ATTEMPT, attempt)
        }

    private fun scheduleAlarm(
        context: Context,
        kind: ReminderKind,
        slot: Int,
        triggerAt: Long,
        attempt: Int,
    ) {
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode(kind, slot),
            alarmIntent(context, kind, slot, attempt),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Неточный будильник: не требует разрешения на точные будильники.
        context.getSystemService(AlarmManager::class.java)
            ?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
    }

    private fun cancelAlarm(context: Context, kind: ReminderKind, slot: Int) {
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode(kind, slot),
            alarmIntent(context, kind, slot, 1),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            context.getSystemService(AlarmManager::class.java)?.cancel(pending)
            pending.cancel()
        }
    }

    private fun cancelLegacyAlarm(context: Context) {
        val pending = PendingIntent.getBroadcast(
            context,
            LEGACY_OPORA_REQUEST_CODE,
            Intent(context, OporaReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            context.getSystemService(AlarmManager::class.java)?.cancel(pending)
            pending.cancel()
        }
    }

    suspend fun onFire(context: Context, kind: ReminderKind, attempt: Int) {
        val state = ReminderStore.load(context)
        val cfg = state.config(kind)
        if (!cfg.enabled || cfg.daysMask == 0) return
        val now = System.currentTimeMillis()
        if (attempt == 0) {
            // Следующее плановое событие ставим сразу, независимо от исхода текущего.
            scheduleNextRegular(context, state, kind, now)
        }
        if (isQuietNow(state.quiet, now)) return
        if (BenchSessionCoordinator.engineSnapshot.value.isActiveOrPaused) return
        if (!notificationsAllowed(context)) return

        val eventKey = "${formatLocalDate(now)}:${cfg.hour}:${cfg.minute}:${attempt}"
        var partial = false
        if (kind.isTraining) {
            val groupCode = kind.planGroupCode ?: return
            val status = evaluateTrainingStatus(context, groupCode, formatLocalDate(now))
            if (status.shouldSkip) return
            partial = status.partial
        }
        if (state.lastDelivered[kind] == eventKey) return
        postReminderNotification(context, kind, partial)
        // Отметка защищает от повторной доставки того же события (например, после перепланирования).
        val latest = ReminderStore.load(context)
        ReminderStore.save(context, latest.copy(lastDelivered = latest.lastDelivered + (kind to eventKey)))
        // Максимум один автоматический повтор на событие: только для первой доставки.
        if (attempt == 0 && cfg.repeatMinutes > 0) {
            cancelAlarm(context, kind, 1)
            scheduleAlarm(
                context,
                kind,
                slot = 1,
                triggerAt = now + cfg.repeatMinutes * 60_000L,
                attempt = 1,
            )
        }
    }

    suspend fun snooze(context: Context, kind: ReminderKind) {
        cancelNotification(context, kind)
        cancelAlarm(context, kind, 1)
        cancelAlarm(context, kind, 2)
        val now = System.currentTimeMillis()
        scheduleAlarm(
            context,
            kind,
            slot = 2,
            triggerAt = now + 15 * 60_000L,
            attempt = 1,
        )
    }

    suspend fun skipToday(context: Context, kind: ReminderKind) {
        cancelNotification(context, kind)
        cancelAlarm(context, kind, 1)
        cancelAlarm(context, kind, 2)
        val state = ReminderStore.load(context)
        val today = formatLocalDate(System.currentTimeMillis())
        val updated = state.copy(skippedDates = state.skippedDates + (kind to today))
        ReminderStore.save(context, updated)
        scheduleNextRegular(context, updated, kind, System.currentTimeMillis())
    }

    private fun isQuietNow(quiet: QuietHours, nowMillis: Long): Boolean {
        if (!quiet.enabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return quiet.contains(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))
    }

    internal suspend fun evaluateTrainingStatus(
        context: Context,
        groupCode: String,
        localDate: String,
    ): TrainingPlanStatus {
        // Только чтение существующей БД: без создания планов, сессий и зачётов.
        val dao = VelarisDatabase.getInstance(context).velarisDao()
        val daily = dao.getDailyPlan(localDate, false) ?: return TrainingPlanStatus(0, 0)
        val slots = dao.getSlotsForDailyPlan(daily.id).filter { it.groupCode == groupCode }
        if (slots.isEmpty()) return TrainingPlanStatus(0, 0)
        val completedIds = dao.getCompletionsForDate(localDate, false).map { it.slotId }.toSet()
        return TrainingPlanStatus(
            total = slots.size,
            completed = slots.count { it.id in completedIds },
        )
    }

    fun postOporaNow(context: Context) {
        if (!notificationsAllowed(context)) return
        ensureChannel(context)
        postReminderNotification(context, ReminderKind.OPORA_READING, partial = false)
    }

    private fun postReminderNotification(context: Context, kind: ReminderKind, partial: Boolean) {
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val isOpora = kind == ReminderKind.OPORA_READING
        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = if (isOpora) OPEN_OPORA else OPEN_PLAN
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            kind.notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Velaris")
            .setContentText(
                when {
                    isOpora -> "Время для короткой паузы"
                    partial -> "Можно продолжить тренировку"
                    else -> "Время для тренировки"
                }
            )
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, if (isOpora) "Открыть раздел чтения" else "Открыть план", openPending)
            .addAction(0, "Напомнить позже", broadcastAction(context, kind, REMINDER_ACTION_SNOOZE, 0))
        if (!isOpora) {
            builder.addAction(0, "Пропустить сегодня", broadcastAction(context, kind, REMINDER_ACTION_SKIP, 1))
        }
        manager.notify(kind.notificationId, builder.build())
    }

    private fun broadcastAction(
        context: Context,
        kind: ReminderKind,
        action: String,
        index: Int,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        kind.notificationId + 100 + index,
        Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_REMINDER_KIND, kind.id)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(
                    REMINDER_CHANNEL_ID,
                    "Напоминания Velaris",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                    setShowBadge(false)
                }
            )
        }
    }

    fun cancelNotification(context: Context, kind: ReminderKind) {
        context.getSystemService(NotificationManager::class.java)?.cancel(kind.notificationId)
    }

    private fun formatLocalDate(nowMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
}
