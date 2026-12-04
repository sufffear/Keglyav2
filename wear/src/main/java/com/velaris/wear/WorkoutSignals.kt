package com.velaris.wear

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class WorkoutCue(
    val title: String,
    val standard: List<Long>,
    val extended: List<Long>,
    val tone: Int
) {
    CONTRACTION("Сжатие", listOf(0, 200), listOf(0, 310), ToneGenerator.TONE_PROP_BEEP),
    RELAXATION("Отдых", listOf(0, 95, 95, 95), listOf(0, 135, 125, 135), ToneGenerator.TONE_PROP_BEEP2),
    COMPLETED("Завершение", listOf(0, 95, 90, 95, 90, 180), listOf(0, 125, 100, 125, 100, 230), ToneGenerator.TONE_PROP_ACK),
    INTERRUPTED("Прерывание", listOf(0, 230, 110, 75), listOf(0, 320, 130, 95), ToneGenerator.TONE_PROP_NACK);

    fun timings(extendedPattern: Boolean): List<Long> = if (extendedPattern) extended else standard
}

internal enum class VibrationMode(val title: String, val usage: Int) {
    TIMER("Таймер", VibrationAttributes.USAGE_ALARM),
    NOTIFICATION("Уведомление", VibrationAttributes.USAGE_NOTIFICATION)
}

internal data class SignalOptions(
    val vibration: Boolean = true,
    val sound: Boolean = false,
    val mode: VibrationMode = VibrationMode.TIMER,
    val extended: Set<WorkoutCue> = emptySet()
)

internal class SignalSettings(context: Context) {
    private val preferences = context.getSharedPreferences("workout-signals", Context.MODE_PRIVATE)
    private val mutableOptions = MutableStateFlow(
        SignalOptions(
            vibration = preferences.getBoolean("vibration", true),
            sound = preferences.getBoolean("sound", false),
            mode = VibrationMode.entries.firstOrNull {
                it.name == preferences.getString("vibration_mode", null)
            } ?: VibrationMode.TIMER,
            extended = WorkoutCue.entries.filter {
                preferences.getBoolean("extended_${it.name}", false)
            }.toSet()
        )
    )
    val options = mutableOptions.asStateFlow()

    fun update(value: SignalOptions) {
        preferences.edit().apply {
            putBoolean("vibration", value.vibration)
            putBoolean("sound", value.sound)
            putString("vibration_mode", value.mode.name)
            WorkoutCue.entries.forEach { putBoolean("extended_${it.name}", it in value.extended) }
        }.apply()
        mutableOptions.value = value
    }
}

// Owned by the application and called on the main thread.
internal class WorkoutSignals(context: Context) {
    private val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private var toneGenerator: ToneGenerator? = null
    private var activeUntil = 0L

    val remainingMs: Long get() = (activeUntil - SystemClock.uptimeMillis()).coerceAtLeast(0)

    fun play(cue: WorkoutCue, options: SignalOptions) {
        cancel()
        var duration = 0L
        if (options.vibration && vibrator.hasVibrator()) {
            val timings = cue.timings(cue in options.extended)
            val effect = if (cue == WorkoutCue.CONTRACTION) {
                VibrationEffect.createOneShot(timings.last(), VibrationEffect.DEFAULT_AMPLITUDE)
            } else {
                VibrationEffect.createWaveform(timings.toLongArray(), -1)
            }
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(options.mode.usage))
            duration = timings.sum() + 40
        }
        if (options.sound) {
            val output = toneGenerator ?: runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 55) }
                .getOrNull()?.also { toneGenerator = it }
            if (output?.startTone(cue.tone, 220) == true) {
                duration = maxOf(duration, 220)
            }
        }
        activeUntil = SystemClock.uptimeMillis() + duration
    }

    fun cancel() {
        vibrator.cancel()
        toneGenerator?.stopTone()
        activeUntil = 0L
    }

    fun release() {
        cancel()
        toneGenerator?.release()
        toneGenerator = null
    }
}
