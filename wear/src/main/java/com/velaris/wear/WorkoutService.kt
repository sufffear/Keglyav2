package com.velaris.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import com.example.domain.RunStatus

class WorkoutService : Service() {
    private val session get() = (application as VelarisApplication).session
    private val handler = Handler(Looper.getMainLooper())
    private val update = Runnable { session.tick() }
    private lateinit var wakeLock: PowerManager.WakeLock
    private var activeNotificationStatus: RunStatus? = null

    override fun onCreate() {
        super.onCreate()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Velaris:workout")
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Тренировка Velaris", NotificationManager.IMPORTANCE_LOW)
        )
        session.onStateChanged = ::syncExecution
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val program = watchPrograms.firstOrNull { it.id == intent?.getStringExtra(EXTRA_PROGRAM) }
        startForeground(NOTIFICATION_ID, notification(paused = false))
        if (program != null) session.start(program)
        syncExecution()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        session.onStateChanged = null
        handler.removeCallbacks(update)
        if (wakeLock.isHeld) wakeLock.release()
        session.serviceEnded()
        super.onDestroy()
    }

    private fun syncExecution() {
        handler.removeCallbacks(update)
        val status = session.state.value.status
        val running = status == RunStatus.PREPARING || status == RunStatus.RUNNING
        val paused = status == RunStatus.PAUSED
        if (running) {
            if (!wakeLock.isHeld) {
                // A single uninterrupted attempt fits within this 11-minute timeout.
                wakeLock.acquire(11 * 60_000L)
            }
            handler.postDelayed(update, session.delayToNextUpdate(SystemClock.elapsedRealtime()))
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }

        if (!running && !paused) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else if (status != activeNotificationStatus) {
            activeNotificationStatus = status
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, notification(paused))
        }
    }

    private fun notification(paused: Boolean): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_velaris)
            .setContentTitle("Velaris")
            .setContentText(if (paused) "Тренировка на паузе" else "Идёт тренировка")
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setLocalOnly(true)
            .build()
    }

    companion object {
        internal const val EXTRA_PROGRAM = "program"
        private const val CHANNEL_ID = "workout"
        private const val NOTIFICATION_ID = 1
    }
}
