package com.velaris.wear

import android.app.Application
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import android.util.Log

class VelarisApplication : Application() {
    internal val history by lazy { WorkoutHistory(this) }

    internal val signalSettings by lazy { SignalSettings(this) }
    internal val signals by lazy { WorkoutSignals(this) }

    internal val session by lazy {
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
            cue = { signals.play(it, signalSettings.options.value) },
            cancelCue = signals::cancel
        )
    }
}
