package com.example.ui

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import java.util.Calendar

internal const val OPEN_OPORA = "com.velaris.app.plus.OPEN_OPORA"
private const val CHANNEL_ID = "velaris_evening"
private const val REMINDER_ID = 1901

internal const val OPORA_PREFS_NAME = "opora_week"
internal const val KEY_EVENING_REMINDER = "evening_reminder"

internal object OporaReminder {
    private fun preferences(context: Context) =
        context.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = preferences(context).getBoolean(KEY_EVENING_REMINDER, false)

    fun notificationsAllowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_EVENING_REMINDER, enabled).apply()
        schedule(context)
        if (!enabled) context.getSystemService(NotificationManager::class.java).cancel(REMINDER_ID)
    }

    fun schedule(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val alarm = PendingIntent.getBroadcast(
            context, REMINDER_ID, Intent(context, OporaReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        if (enabled(context)) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextOporaEvening(Calendar.getInstance()), alarm)
        } else {
            manager.cancel(alarm)
        }
    }

    fun deliver(context: Context) {
        if (!enabled(context)) return
        schedule(context)
        if (!notificationsAllowed(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Вечерние напоминания", NotificationManager.IMPORTANCE_LOW).apply {
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                }
            )
        }
        val open = PendingIntent.getActivity(
            context, REMINDER_ID, Intent(context, MainActivity::class.java).setAction(OPEN_OPORA)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        manager.notify(REMINDER_ID, NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Velaris")
            .setContentText("Время для короткой паузы")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}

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

class OporaReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == null) OporaReminder.deliver(context)
        else OporaReminder.schedule(context)
    }
}
