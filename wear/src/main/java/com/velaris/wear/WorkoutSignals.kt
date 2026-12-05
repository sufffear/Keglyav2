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
    val audio: CueAudio?,
    val amplitude: Int = 255
) {
    CONTRACTION("Сжатие", listOf(0, 170, 80, 170, 80, 170), listOf(0, 175, 80, 175, 80, 175), CueAudio.CONTRACTION, 230),
    RELAXATION("Отдых", listOf(0, 340), listOf(0, 520), CueAudio.RELAXATION),
    COMPLETED("Завершение", listOf(0, 120, 100, 120, 100, 220), listOf(0, 150, 100, 150, 100, 250), CueAudio.COMPLETED),
    INTERRUPTED("Прерывание", listOf(0, 290, 120, 100), listOf(0, 380, 125, 125), null),
    CONTRACTION_RHYTHM("Ритм сжатия", listOf(0, 140, 100, 140), listOf(0, 170, 100, 170), null, 190),
    RELAXATION_RHYTHM("Ритм отдыха", listOf(0, 220), listOf(0, 280), null, 190);

    fun timings(extendedPattern: Boolean): List<Long> = if (extendedPattern) extended else standard
}

// Leave room for the engine’s 300 ms scheduling tolerance in a one-second phase.
internal fun maxPulseDuration(count: Int, gap: Int) = (690 - (count - 1) * gap) / count

internal data class PulsePattern(val count: Int, val duration: Int, val strength: Int) {
    fun timings(gap: Int) = LongArray(count * 2) { index ->
        when {
            index == 0 -> 0L
            index % 2 == 1 -> duration.toLong()
            else -> gap.toLong()
        }
    }

    fun fits(gap: Int) = count in 1..4 && duration in 40..maxPulseDuration(count, gap) && strength in 1..100
}

internal val WorkoutCue.adjustable get() = this != WorkoutCue.COMPLETED && this != WorkoutCue.INTERRUPTED
internal val WorkoutCue.gap get() = if (this == WorkoutCue.CONTRACTION_RHYTHM || this == WorkoutCue.RELAXATION_RHYTHM) 100 else 80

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
    val metronomeVolume: Int = 32,
    val custom: Map<WorkoutCue, PulsePattern> = emptyMap(),
    val tactileRhythm: Boolean = true
) {
    fun pattern(cue: WorkoutCue): PulsePattern {
        val times = cue.timings(cue in extended)
        return custom[cue] ?: PulsePattern(times.size / 2, times[1].toInt(), (cue.amplitude * 100 + 127) / 255)
    }

    fun withProfile(profile: SignalProfile): SignalOptions = when (profile) {
        SignalProfile.QUIET -> copy(vibration = true, sound = false, metronome = false, tactileRhythm = true)
        SignalProfile.RHYTHM -> copy(sound = true, metronome = true, tactileRhythm = false)
    }
}

internal enum class SignalProfile { QUIET, RHYTHM }

internal class SignalSettings(context: Context) {
    private val preferences = context.getSharedPreferences("workout-signals", Context.MODE_PRIVATE)
    private val mutableOptions = MutableStateFlow(
        SignalOptions(
            custom = buildMap {
                for (cue in WorkoutCue.entries.filter { it.adjustable }) {
                    val key = cue.name
                    val pattern = PulsePattern(preferences.getInt("$key.count", 0),
                        preferences.getInt("$key.ms", 0), preferences.getInt("$key.strength", 0))
                    if (pattern.fits(cue.gap)) put(cue, pattern)
                }
            },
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
            metronomeVolume = preferences.getInt("metronome_volume", 32).coerceIn(0, 100),
            tactileRhythm = preferences.getBoolean("tactile_rhythm", !preferences.getBoolean("sound", false))
        )
    )
    val options = mutableOptions.asStateFlow()

    fun update(value: SignalOptions) {
        preferences.edit().apply {
            for (cue in WorkoutCue.entries.filter { it.adjustable }) {
                val key = cue.name
                val pattern = value.custom[cue]
                if (pattern == null) {
                    remove("$key.count")
                    remove("$key.ms")
                    remove("$key.strength")
                } else {
                    require(pattern.fits(cue.gap))
                    putInt("$key.count", pattern.count)
                    putInt("$key.ms", pattern.duration)
                    putInt("$key.strength", pattern.strength)
                }
            }
            putBoolean("vibration", value.vibration)
            putBoolean("sound", value.sound)
            putString("vibration_mode", value.mode.name)
            putBoolean("metronome", value.metronome)
            putBoolean("tactile_rhythm", value.tactileRhythm)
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
    val supportsIntensity get() = vibrator.hasAmplitudeControl()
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
        var duration = vibrate(cue, options)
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

    fun playTactileRhythm(cue: WorkoutCue, options: SignalOptions) {
        if (options.tactileRhythm) vibrate(cue, options)
    }

    private fun vibrate(cue: WorkoutCue, options: SignalOptions): Long {
        if (!options.vibration || !vibrator.hasVibrator()) return 0L
        val pattern = options.custom[cue]
        val strength = pattern?.let { (it.strength * 255 + 50) / 100 } ?: cue.amplitude
        val timings = pattern?.timings(cue.gap) ?: cue.timings(cue in options.extended).toLongArray()
        val effect = if (vibrator.hasAmplitudeControl()) {
            val amplitudes = IntArray(timings.size) { if (it % 2 == 0) 0 else strength }
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
        vibrator.vibrate(effect, VibrationAttributes.createForUsage(options.mode.usage))
        return timings.sum() + 40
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
