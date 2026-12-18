package com.velaris.wear

import android.app.Application
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import androidx.wear.tiles.TileService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import android.database.sqlite.SQLiteException
import android.os.SystemClock
import android.util.Log

class VelarisApplication : Application() {
    private val shortcutPrefs by lazy { getSharedPreferences("workout-shortcuts", MODE_PRIVATE) }
    private val mutableLastProgram by lazy {
        val stored = shortcutPrefs.getString("last_program", null)
        val restored = if (stored == null && getDatabasePath(HISTORY_DATABASE).isFile) {
            try {
                val title = history.lastCompletedTitle()
                watchPrograms.firstOrNull { it.titleRu == title }?.id
            } catch (error: SQLiteException) {
                Log.e("VelarisWear", "Could not restore last program", error)
                null
            }
        } else {
            stored
        }
        MutableStateFlow(restored)
    }
    internal val lastProgram by lazy { mutableLastProgram.asStateFlow() }
    internal val tileToken by lazy {
        shortcutPrefs.getString("tile_token", null) ?: UUID.randomUUID().toString().also {
            shortcutPrefs.edit().putString("tile_token", it).apply()
        }
    }

    internal fun rememberProgram(programId: String) {
        val previous = mutableLastProgram.value
        if (shortcutPrefs.getString("last_program", null) != programId) {
            shortcutPrefs.edit().putString("last_program", programId).apply()
        }
        if (previous == programId) return
        mutableLastProgram.value = programId
        TileService.getUpdater(this).requestUpdate(WorkoutTileService::class.java)
    }

    private val presets by lazy { getSharedPreferences("watch-presets", MODE_PRIVATE) }
    internal fun programs() = watchPrograms.map { base ->
        base.copy(repetitions = presets.getInt(base.id + ".cycles", base.repetitions),
            contractionMs = presets.getLong(base.id + ".hold", base.contractionMs),
            relaxationMs = presets.getLong(base.id + ".rest", base.relaxationMs))
    }

    internal fun saveProgram(p: com.example.domain.DemoProtocolConfig) {
        require(p.totalActiveDurationMs <= 600_000)
        presets.edit().putInt(p.id + ".cycles", p.repetitions)
            .putLong(p.id + ".hold", p.contractionMs).putLong(p.id + ".rest", p.relaxationMs).apply()
        TileService.getUpdater(this).requestUpdate(WorkoutTileService::class.java)
    }

    internal val setOptions = MutableStateFlow(SignalOptions())
    internal val gain = MutableStateFlow(100)
    private fun playbackOptions() = setOptions.value.let {
        val peak = maxOf(it.cueVolume, it.metronomeVolume, 1)
        it.copy(cueVolume = it.cueVolume * gain.value / peak, metronomeVolume = it.metronomeVolume * gain.value / peak)
    }

    private val writes = Executors.newSingleThreadExecutor()
    private val storage = writes.asCoroutineDispatcher()
    private val main = Handler(Looper.getMainLooper())
    private var restored = false

    internal suspend fun restoreSession() {
        if (restored) return
        val pending = withContext(storage) { history.pending() }
        if (restored) return
        pending?.let { session.restore(it) }
        restored = true
    }

    private fun enqueue(action: () -> Unit) {
        writes.execute {
            try {
                action()
            } catch (error: SQLiteException) {
                Log.e("VelarisWear", "Could not update checkpoint", error)
            }
        }
    }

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
            checkpoint = { snapshot -> enqueue { history.checkpoint(snapshot) } },
            discard = { id -> enqueue { history.discard(id) } },
            saveAsync = { write, done ->
                writes.execute {
                    val success = write()
                    main.post { done(success) }
                }
            },
            cue = { signals.play(it, playbackOptions(), inWorkout = true) },
            cancelCue = signals::cancel,
            metronomeTick = { signals.tick(playbackOptions()) },
            metronomeEnabled = { playbackOptions().metronome },
            tactileRhythm = { signals.playTactileRhythm(it, playbackOptions()) }
        )
    }
}
