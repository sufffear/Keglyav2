package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.RunStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground Service технического стенда этапа 0B.
 * - Тип: specialUse (работает и в звуковом, и в чисто вибрационном режиме без фиктивных сенсоров и тишины в аудиопотоке).
 * - Монотонный цикл тиков каждые 100 мс.
 * - Минимальный PARTIAL_WAKE_LOCK удерживается ТОЛЬКО в состояниях PREPARING и RUNNING с жёстким таймаутом
 *   и гарантированно освобождается на паузе, остановке, завершении или уничтожении сервиса.
 * - Отслеживает отключение наушников (ACTION_AUDIO_BECOMING_NOISY + AudioDeviceCallback) и ставит сессию на паузу.
 * - Показывает нейтральное уведомление «Velaris · Сессия» с кнопкой «Пауза».
 */
class BenchTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var noisyReceiverRegistered = false
    private var audioDeviceCallbackRegistered = false
    private var lastObservedNoticeText: String = ""

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                BenchSessionCoordinator.refreshHardwareStatus()
                val snap = BenchSessionCoordinator.onExternalInterruption(
                    "Отключены наушники (ACTION_AUDIO_BECOMING_NOISY)"
                )
                releaseWakeLockSafely()
                updateForegroundNotification(snap, force = true)
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            BenchSessionCoordinator.refreshHardwareStatus()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            BenchSessionCoordinator.refreshHardwareStatus()
            val removedHeadset = removedDevices?.any { dev ->
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
            } == true

            if (removedHeadset) {
                val current = BenchSessionCoordinator.engineSnapshot.value
                if (current.status == RunStatus.PREPARING || current.status == RunStatus.RUNNING) {
                    val snap = BenchSessionCoordinator.onExternalInterruption(
                        "Отключены наушники (AudioDeviceCallback)"
                    )
                    releaseWakeLockSafely()
                    updateForegroundNotification(snap, force = true)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        BenchSessionCoordinator.ensureInitialized(applicationContext)
        ensureNotificationChannel()
        registerHeadphoneMonitors()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        BenchSessionCoordinator.ensureInitialized(applicationContext)
        if (com.example.data.RestoreRecoveryGate.hasPendingRecoveryOrCleanup(applicationContext) ||
            BenchSessionCoordinator.isRestoreRecoveryPending()
        ) {
            // До разрешения прерванного восстановления/очистки не запускаем и не меняем тренировки.
            if (!BenchSessionCoordinator.engineSnapshot.value.isActiveOrPaused) stopSelf()
            return START_NOT_STICKY
        }

        val actionRunId = intent?.getStringExtra(EXTRA_RUN_ID)
        val action = intent?.action?.substringBefore('#')
        if (actionRunId != null && !BenchSessionCoordinator.isCurrentRunId(actionRunId)) {
            // PendingIntent от прошлой сессии не должен останавливать/возобновлять новую тренировку.
            val current = BenchSessionCoordinator.engineSnapshot.value
            if (!current.isActiveOrPaused && !BenchSessionCoordinator.isServiceForeground.value) {
                stopSelf()
            }
            return START_NOT_STICKY
        }

        when (action) {
            ACTION_START_DEMO -> {
                val started = BenchSessionCoordinator.startDemoSession()
                if (started) {
                    promoteToForeground(BenchSessionCoordinator.engineSnapshot.value)
                    acquireWakeLockForActiveRun()
                    startMonotonicLoop()
                }
            }

            ACTION_START_FREE -> {
                val snap = BenchSessionCoordinator.engineSnapshot.value
                promoteToForeground(snap)
                acquireWakeLockForActiveRun()
                startMonotonicLoop()
            }

            ACTION_PAUSE_FROM_NOTIFICATION,
            ACTION_PAUSE_MANUAL -> {
                val reason = if (action == ACTION_PAUSE_FROM_NOTIFICATION) {
                    "Нажата кнопка «Пауза» в уведомлении"
                } else {
                    "Пауза нажата на экране стенда"
                }
                val snap = BenchSessionCoordinator.pauseSession(reason, actionRunId)
                releaseWakeLockSafely()
                updateForegroundNotification(snap, force = true)
            }

            ACTION_RESUME_MANUAL -> {
                val resumed = BenchSessionCoordinator.resumeSession(actionRunId)
                if (resumed) {
                    val snap = BenchSessionCoordinator.engineSnapshot.value
                    promoteToForeground(snap)
                    acquireWakeLockForActiveRun()
                    startMonotonicLoop()
                } else if (actionRunId != null) {
                    updateForegroundNotification(BenchSessionCoordinator.engineSnapshot.value, force = true)
                }
            }

            ACTION_REQUEST_STOP,
            ACTION_EMERGENCY_STOP -> {
                // Первое нажатие «Остановить» в уведомлении (как и запрос из приложения)
                // немедленно ставит тренировку на паузу и показывает подтверждение остановки.
                val snap = BenchSessionCoordinator.requestStopWithConfirmation(actionRunId)
                releaseWakeLockSafely()
                updateForegroundNotification(snap, force = true)
            }

            ACTION_CONFIRM_STOP -> {
                val snap = BenchSessionCoordinator.confirmStopWithoutCredit(actionRunId)
                if (snap.status == RunStatus.STOPPED) {
                    stopLoopAndLeaveForeground()
                } else {
                    updateForegroundNotification(snap, force = true)
                }
            }

            ACTION_CANCEL_STOP -> {
                val snap = BenchSessionCoordinator.cancelStopConfirmation(actionRunId)
                releaseWakeLockSafely()
                updateForegroundNotification(snap, force = true)
            }

            ACTION_COMPLETE_EARLY -> {
                val snap = BenchSessionCoordinator.completeSessionEarly()
                releaseWakeLockSafely()
                updateForegroundNotification(snap, force = true)
                stopLoopAndLeaveForeground()
            }

            else -> {
                // Если система перезапустила сервис после нехватки памяти (process death recovery)
                val current = BenchSessionCoordinator.engineSnapshot.value
                if (!current.isActiveOrPaused) {
                    BenchSessionCoordinator.appendLog(
                        "RECOVERY",
                        "Сервис перезапущен системой после выгрузки процесса -> восстановлен статус INTERRUPTED"
                    )
                    BenchSessionCoordinator.onExternalInterruption(
                        "Процесс был выгружен системой (восстановлено состояние прерывания)"
                    )
                    stopLoopAndLeaveForeground()
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Обработка системного таймаута FGS на Android 15+ (API 35–37) во избежание ANR
        BenchSessionCoordinator.appendLog(
            "FGS_TIMEOUT",
            "Получен системный callback onTimeout(fgsType=$fgsType). Безопасный переход в паузу и остановка FGS."
        )
        BenchSessionCoordinator.onExternalInterruption("Системный таймаут фоновой службы ОС")
        stopLoopAndLeaveForeground()
    }

    private fun startMonotonicLoop() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                val snap = BenchSessionCoordinator.onServiceTick()
                when (snap.status) {
                    RunStatus.PREPARING,
                    RunStatus.RUNNING -> {
                        updateForegroundNotification(snap, force = false)
                    }

                    RunStatus.PAUSED,
                    RunStatus.INTERRUPTED -> {
                        releaseWakeLockSafely()
                        updateForegroundNotification(snap, force = true)
                        break
                    }

                    RunStatus.COMPLETED -> {
                        releaseWakeLockSafely()
                        updateForegroundNotification(snap, force = true)
                        // Оставляем финальное уведомление на 1.5 сек и завершаем foreground-режим,
                        // только если за это время пользователь не запустил следующее упражнение.
                        delay(1_500L)
                        if (!BenchSessionCoordinator.engineSnapshot.value.isActiveOrPaused) {
                            stopLoopAndLeaveForeground()
                        }
                        break
                    }

                    RunStatus.STOPPED,
                    RunStatus.IDLE -> {
                        stopLoopAndLeaveForeground()
                        break
                    }
                }
                delay(50L)
            }
        }
    }

    private fun promoteToForeground(snapshot: PhaseEngineSnapshot) {
        val notification = buildSessionNotification(snapshot)
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            BenchSessionCoordinator.setServiceForeground(true)
        } catch (e: Exception) {
            BenchSessionCoordinator.appendLog(
                "FGS_ERROR",
                "Не удалось перевести сервис в foreground: ${e.javaClass.simpleName}"
            )
        }
    }

    private fun updateForegroundNotification(snapshot: PhaseEngineSnapshot, force: Boolean) {
        val contentText = formatNotificationBody(snapshot)
        val noticeKey = "${snapshot.runId}|${snapshot.status}|${snapshot.isStopDialogVisible}|$contentText"
        if (!force && noticeKey == lastObservedNoticeText) return
        lastObservedNoticeText = noticeKey

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            nm.notify(NOTIFICATION_ID, buildSessionNotification(snapshot))
        } catch (_: Exception) {
        }
    }

    private fun formatNotificationBody(snapshot: PhaseEngineSnapshot): String {
        return when (snapshot.status) {
            RunStatus.PREPARING -> {
                val sec = ((snapshot.prepRemainingMs + 999L) / 1000L).coerceAtLeast(1L)
                val prefix = if (snapshot.isCustomProgram) "Программа" else "Тренировка"
                "$prefix · Подготовка ($sec сек)"
            }
            RunStatus.RUNNING -> {
                val sec = ((snapshot.phaseRemainingMs + 999L) / 1000L).coerceAtLeast(1L)
                val setPrefix = if (snapshot.totalSets > 1) {
                    "Подход ${snapshot.currentSet}/${snapshot.totalSets} · "
                } else {
                    ""
                }
                if (snapshot.isCustomProgram && snapshot.currentBlockName.isNotBlank()) {
                    "${snapshot.currentBlockName} · ${snapshot.currentPhase.labelRu} · $sec с"
                } else if (snapshot.isInterSetRest) {
                    "${setPrefix}Отдых между подходами · $sec с"
                } else {
                    "${setPrefix}Цикл ${snapshot.currentRepetition}/${snapshot.totalRepetitions} · ${snapshot.currentPhase.labelRu} · $sec с"
                }
            }
            RunStatus.PAUSED,
            RunStatus.INTERRUPTED -> {
                if (snapshot.isStopDialogVisible) {
                    "Пауза — расслабьтесь · Подтвердите остановку или продолжите"
                } else {
                    "Пауза — расслабьтесь · Можно продолжить или остановить"
                }
            }
            RunStatus.COMPLETED -> "Сессия завершена"
            RunStatus.STOPPED -> "Сессия остановлена"
            RunStatus.IDLE -> "Готов к запуску"
        }
    }

    private fun buildSessionNotification(snapshot: PhaseEngineSnapshot): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(formatNotificationBody(snapshot))
            .setContentIntent(openPendingIntent)
            .setOngoing(snapshot.isActiveOrPaused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            // Приватное уведомление: детали тренировки и кнопки доступны после разблокировки.
            // На защищённом экране блокировки показывается только нейтральная publicVersion.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(buildPublicVersionNotification(openPendingIntent))

        val runId = snapshot.runId
        fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
            val serviceIntent = Intent(this, BenchTimerService::class.java).apply {
                // Уникальное действие на попытку не даёт FLAG_UPDATE_CURRENT переписать
                // PendingIntent прошлой сессии и защищает новую тренировку от старых кнопок.
                this.action = if (runId != null) "$action#$runId" else action
                if (runId != null) putExtra(EXTRA_RUN_ID, runId)
            }
            return PendingIntent.getService(
                this,
                requestCode,
                serviceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        when {
            snapshot.isStopDialogVisible -> {
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    getString(R.string.notification_action_confirm_stop),
                    servicePendingIntent(ACTION_CONFIRM_STOP, 103)
                )
                builder.addAction(
                    android.R.drawable.ic_media_play,
                    getString(R.string.notification_action_continue),
                    servicePendingIntent(ACTION_RESUME_MANUAL, 104)
                )
            }
            snapshot.status == RunStatus.PREPARING || snapshot.status == RunStatus.RUNNING -> {
                builder.addAction(
                    android.R.drawable.ic_media_pause,
                    getString(R.string.notification_action_pause),
                    servicePendingIntent(ACTION_PAUSE_FROM_NOTIFICATION, 101)
                )
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    getString(R.string.notification_action_stop),
                    servicePendingIntent(ACTION_EMERGENCY_STOP, 102)
                )
            }
            snapshot.status == RunStatus.PAUSED || snapshot.status == RunStatus.INTERRUPTED -> {
                builder.addAction(
                    android.R.drawable.ic_media_play,
                    getString(R.string.notification_action_continue),
                    servicePendingIntent(ACTION_RESUME_MANUAL, 104)
                )
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    getString(R.string.notification_action_stop),
                    servicePendingIntent(ACTION_EMERGENCY_STOP, 102)
                )
            }
        }

        return builder.build()
    }

    /** Нейтральная публичная версия для экрана блокировки: без названия программы, фазы и повторов. */
    private fun buildPublicVersionNotification(openPendingIntent: PendingIntent): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notification_public_title))
            .setContentText(getString(R.string.notification_public_text))
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
    }

    private fun acquireWakeLockForActiveRun() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "Velaris:BenchTimerWakeLock"
                ).apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                // Динамический таймаут WakeLock, согласованный с оставшейся продолжительностью подхода (Итерация v1.3 п. 6)
                val remainingActiveMs = BenchSessionCoordinator.engineSnapshot.value.remainingActiveMs
                val lockTimeoutMs = (remainingActiveMs + 60_000L).coerceAtLeast(5 * 60 * 1000L)
                wakeLock?.acquire(lockTimeoutMs)
                BenchSessionCoordinator.setWakeLockHeld(true)
            }
        } catch (e: Exception) {
            BenchSessionCoordinator.appendLog(
                "WAKELOCK_ERR",
                "Ошибка захвата WakeLock: ${e.javaClass.simpleName}"
            )
        }
    }

    private fun releaseWakeLockSafely() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
        BenchSessionCoordinator.setWakeLockHeld(false)
    }

    private fun stopLoopAndLeaveForeground() {
        tickerJob?.cancel()
        tickerJob = null
        releaseWakeLockSafely()
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        BenchSessionCoordinator.setServiceForeground(false)
        stopSelf()
    }

    private fun registerHeadphoneMonitors() {
        if (!noisyReceiverRegistered) {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(becomingNoisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        }
        if (!audioDeviceCallbackRegistered) {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.registerAudioDeviceCallback(audioDeviceCallback, null)
            audioDeviceCallbackRegistered = true
        }
    }

    private fun unregisterHeadphoneMonitors() {
        if (noisyReceiverRegistered) {
            try {
                unregisterReceiver(becomingNoisyReceiver)
            } catch (_: Exception) {
            }
            noisyReceiverRegistered = false
        }
        if (audioDeviceCallbackRegistered) {
            try {
                val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.unregisterAudioDeviceCallback(audioDeviceCallback)
            } catch (_: Exception) {
            }
            audioDeviceCallbackRegistered = false
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        releaseWakeLockSafely()
        unregisterHeadphoneMonitors()
        BenchSessionCoordinator.setServiceForeground(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "velaris_session_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START_DEMO = "com.velaris.app.action.START_DEMO"
        const val ACTION_START_FREE = "com.velaris.app.action.START_FREE"
        const val ACTION_PAUSE_MANUAL = "com.velaris.app.action.PAUSE_MANUAL"
        const val ACTION_PAUSE_FROM_NOTIFICATION = "com.velaris.app.action.PAUSE_FROM_NOTIFICATION"
        const val ACTION_RESUME_MANUAL = "com.velaris.app.action.RESUME_MANUAL"
        const val ACTION_REQUEST_STOP = "com.velaris.app.action.REQUEST_STOP"
        const val ACTION_CONFIRM_STOP = "com.velaris.app.action.CONFIRM_STOP"
        const val ACTION_COMPLETE_EARLY = "com.velaris.app.action.COMPLETE_EARLY"
        const val ACTION_EMERGENCY_STOP = "com.velaris.app.action.EMERGENCY_STOP"
        const val ACTION_CANCEL_STOP = "com.velaris.app.action.CANCEL_STOP"
        const val EXTRA_RUN_ID = "com.velaris.app.extra.RUN_ID"

        fun sendCommand(context: Context, action: String) {
            val intent = Intent(context, BenchTimerService::class.java).apply {
                this.action = action
            }
            if (action == ACTION_START_DEMO || action == ACTION_START_FREE || action == ACTION_RESUME_MANUAL) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } else {
                context.startService(intent)
            }
        }
    }
}
