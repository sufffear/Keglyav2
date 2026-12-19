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
    private val app get() = application as VelarisApplication
    private val session get() = app.session
    private val handler = Handler(Looper.getMainLooper())
    private val update = Runnable { session.tick() }
    private val finish = Runnable { syncExecution() }
    private var diagnosticCue: WorkoutCue? = null
    private val playDiagnostic = Runnable {
        val cue = diagnosticCue ?: return@Runnable
        diagnosticCue = null
        app.signals.play(cue, app.signalSettings.options.value)
        syncExecution()
    }
    private lateinit var wakeLock: PowerManager.WakeLock
    private var activeNotificationStatus: RunStatus? = null

    override fun onCreate() {
        super.onCreate()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Velaris:workout")
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Тренировка Velaris", NotificationManager.IMPORTANCE_LOW).apply {
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
        )
        session.onStateChanged = ::syncExecution
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val program = app.programs().firstOrNull { it.id == intent?.getStringExtra(EXTRA_PROGRAM) }
        val testCue = WorkoutCue.entries.firstOrNull { it.name == intent?.getStringExtra(EXTRA_TEST_CUE) }
        val diagnostic = testCue != null && session.state.value.status == RunStatus.IDLE
        app.signals.preloadAudio()
        startForeground(NOTIFICATION_ID, notification(paused = false, diagnostic = diagnostic))
        if (intent?.action == ACTION_CONTINUE) {
            app.setOptions.value = app.signalSettings.options.value
            app.gain.value = maxOf(app.setOptions.value.cueVolume, app.setOptions.value.metronomeVolume)
            session.continueInterrupted()
        } else if (diagnostic) {
            handler.removeCallbacks(playDiagnostic)
            app.signals.cancel()
            diagnosticCue = testCue
            handler.postDelayed(playDiagnostic, TEST_DELAY_MS)
        } else if (program != null) {
            if (session.state.value.status == RunStatus.IDLE) {
                app.signals.cancel()
                app.setOptions.value = app.signalSettings.options.value
                app.gain.value = maxOf(app.setOptions.value.cueVolume, app.setOptions.value.metronomeVolume)
            }
            diagnosticCue = null
            handler.removeCallbacks(playDiagnostic)
            if (session.start(program)) app.rememberProgram(program.id)
        }
        syncExecution()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        session.onStateChanged = null
        handler.removeCallbacksAndMessages(null)
        app.signals.cancel()
        if (wakeLock.isHeld) wakeLock.release()
        session.serviceEnded()
        super.onDestroy()
    }

    private fun syncExecution() {
        handler.removeCallbacks(update)
        handler.removeCallbacks(finish)
        val status = session.state.value.status
        val running = status == RunStatus.PREPARING || status == RunStatus.RUNNING
        val paused = status == RunStatus.PAUSED
        val outputMs = if (running || paused) 0L else app.signals.remainingMs
        if (running || session.state.value.saving || diagnosticCue != null || outputMs > 0) {
            if (!wakeLock.isHeld) {
                // A single uninterrupted attempt and its final cue fit within this timeout.
                wakeLock.acquire(11 * 60_000L)
            }
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }
        if (running) handler.postDelayed(update, session.delayToNextUpdate(SystemClock.elapsedRealtime()))

        if (!running && !paused) {
            if (diagnosticCue != null || session.state.value.saving) return
            if (outputMs > 0) {
                handler.postDelayed(finish, outputMs)
                return
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else if (status != activeNotificationStatus) {
            activeNotificationStatus = status
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, notification(paused))
        }
    }

    private fun notification(paused: Boolean, diagnostic: Boolean = false): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_velaris)
            .setContentTitle("Velaris")
            .setContentText(
                when {
                    diagnostic -> "Проверка сигнала"
                    paused -> "Тренировка на паузе"
                    else -> "Идёт тренировка"
                }
            )
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setLocalOnly(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .build()
    }

    companion object {
        const val ACTION_CONTINUE = "com.velaris.wear.CONTINUE"
        internal const val EXTRA_PROGRAM = "program"
        internal const val EXTRA_TEST_CUE = "test_cue"
        internal const val TEST_DELAY_MS = 5_000L
        private const val CHANNEL_ID = "workout"
        private const val NOTIFICATION_ID = 1
    }
}
