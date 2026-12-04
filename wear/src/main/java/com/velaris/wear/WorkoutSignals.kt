package com.velaris.wear

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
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
    val audio: CueAudio?
) {
    CONTRACTION("Сжатие", listOf(0, 200), listOf(0, 310), CueAudio.CONTRACTION),
    RELAXATION("Отдых", listOf(0, 95, 95, 95), listOf(0, 135, 125, 135), CueAudio.RELAXATION),
    COMPLETED("Завершение", listOf(0, 95, 90, 95, 90, 180), listOf(0, 125, 100, 125, 100, 230), CueAudio.COMPLETED),
    INTERRUPTED("Прерывание", listOf(0, 230, 110, 75), listOf(0, 320, 130, 95), null);

    fun timings(extendedPattern: Boolean): List<Long> = if (extendedPattern) extended else standard
}

internal enum class CueAudio(val resource: Int, val durationMs: Long) {
    CONTRACTION(R.raw.cue_contraction, 260),
    RELAXATION(R.raw.cue_relaxation, 336),
    COMPLETED(R.raw.cue_completed, 290),
    METRONOME(R.raw.cue_metronome, 30)
}

internal enum class VibrationMode(val title: String, val usage: Int) {
    TIMER("Таймер", VibrationAttributes.USAGE_ALARM),
    NOTIFICATION("Уведомление", VibrationAttributes.USAGE_NOTIFICATION)
}

internal data class SignalOptions(
    val vibration: Boolean = true,
    val sound: Boolean = false,
    val mode: VibrationMode = VibrationMode.TIMER,
    val extended: Set<WorkoutCue> = emptySet(),
    val metronome: Boolean = false,
    val cueVolume: Int = 83,
    val metronomeVolume: Int = 32
) {
    fun withProfile(profile: SignalProfile): SignalOptions = when (profile) {
        SignalProfile.QUIET -> copy(vibration = true, sound = false, metronome = false)
        SignalProfile.RHYTHM -> copy(sound = true, metronome = true)
    }
}

internal enum class SignalProfile { QUIET, RHYTHM }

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
            }.toSet(),
            metronome = preferences.getBoolean("metronome", false),
            cueVolume = preferences.getInt("cue_volume", 83).coerceIn(0, 100),
            metronomeVolume = preferences.getInt("metronome_volume", 32).coerceIn(0, 100)
        )
    )
    val options = mutableOptions.asStateFlow()

    fun update(value: SignalOptions) {
        preferences.edit().apply {
            putBoolean("vibration", value.vibration)
            putBoolean("sound", value.sound)
            putString("vibration_mode", value.mode.name)
            putBoolean("metronome", value.metronome)
            putInt("cue_volume", value.cueVolume)
            putInt("metronome_volume", value.metronomeVolume)
            WorkoutCue.entries.forEach { putBoolean("extended_${it.name}", it in value.extended) }
        }.apply()
        mutableOptions.value = value
    }
}

// Owned by the application and called on the main thread.
internal class WorkoutSignals(private val context: Context) {
    private val vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private val pool by lazy {
        SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
    }
    private var samples: Map<CueAudio, Int> = emptyMap()
    private var audioStream = 0

    fun preloadAudio() {
        if (samples.isEmpty()) samples = CueAudio.entries.associateWith { pool.load(context, it.resource, 1) }
    }
    private var activeUntil = 0L

    val remainingMs: Long get() = (activeUntil - SystemClock.uptimeMillis()).coerceAtLeast(0)

    fun play(cue: WorkoutCue, options: SignalOptions, inWorkout: Boolean = false) {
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
        val audio = cue.audio
        val phase = cue == WorkoutCue.CONTRACTION || cue == WorkoutCue.RELAXATION
        if (options.sound && options.cueVolume > 0 && audio != null) {
            duration = maxOf(duration, playAudio(audio, options.cueVolume))
        } else if (inWorkout && phase && options.metronome) {
            duration = maxOf(duration, playAudio(CueAudio.METRONOME, options.metronomeVolume))
        }
        activeUntil = SystemClock.uptimeMillis() + duration
    }

    fun tick(options: SignalOptions) {
        if (options.metronome) playAudio(CueAudio.METRONOME, options.metronomeVolume)
    }

    private fun playAudio(audio: CueAudio, level: Int): Long {
        if (level <= 0) return 0L
        preloadAudio()
        if (audioStream != 0) pool.stop(audioStream)
        val volume = level / 100f
        audioStream = pool.play(samples.getValue(audio), volume, volume, 1, 0, 1f)
        return if (audioStream != 0) audio.durationMs + 40 else 0
    }

    fun cancel() {
        vibrator.cancel()
        if (audioStream != 0) pool.stop(audioStream)
        audioStream = 0
        activeUntil = 0L
    }
}
