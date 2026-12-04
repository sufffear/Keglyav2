package com.velaris.wear

import android.app.Application
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import com.example.domain.SignalType

class VelarisApplication : Application() {
    internal val history by lazy { WorkoutHistory(this) }

    internal val session by lazy {
        val vibrator = getSystemService(VibratorManager::class.java).defaultVibrator
        val cueAttributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_NOTIFICATION)
        val contraction = VibrationEffect.createOneShot(160, VibrationEffect.DEFAULT_AMPLITUDE)
        val rest = VibrationEffect.createWaveform(longArrayOf(0, 65, 75, 65), -1)

        WorkoutSession(
            clock = SystemClock::elapsedRealtime,
            wallTimeMs = System::currentTimeMillis,
            save = { workout ->
                try {
                    history.save(workout)
                    true
                } catch (error: SQLiteException) {
                    Log.e("VelarisWear", "Could not save workout", error)
                    false
                }
            },
            cue = { signal ->
                vibrator.vibrate(if (signal == SignalType.CONTRACTION) contraction else rest, cueAttributes)
            },
            cancelCue = vibrator::cancel
        )
    }
}
