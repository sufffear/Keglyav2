package com.velaris.wear

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

import com.example.domain.DemoProtocolConfig
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.PhaseType

internal data class WatchCheckpoint(
    val id: String,
    val program: DemoProtocolConfig,
    val elapsed: Long,
    val repetition: Int,
    val phase: PhaseType,
    val remaining: Long
)

internal const val HISTORY_DATABASE = "workout-history.db"

internal class WorkoutHistory(context: Context) :
    SQLiteOpenHelper(context, HISTORY_DATABASE, null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE completed_workouts (
                id TEXT PRIMARY KEY NOT NULL,
                completed_at_ms INTEGER NOT NULL,
                title TEXT NOT NULL,
                duration_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createCheckpointTable(db)
    }

    private fun createCheckpointTable(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE pending_run (
                singleton INTEGER PRIMARY KEY CHECK(singleton = 1),
                id TEXT NOT NULL, program TEXT NOT NULL, title TEXT NOT NULL,
                hold INTEGER NOT NULL, rest INTEGER NOT NULL, cycles INTEGER NOT NULL,
                elapsed INTEGER NOT NULL, repetition INTEGER NOT NULL,
                phase TEXT NOT NULL, remaining INTEGER NOT NULL
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createCheckpointTable(db)
    }

    fun checkpoint(snapshot: PhaseEngineSnapshot) {
        val program = snapshot.protocol
        writableDatabase.execSQL("""
            INSERT OR REPLACE INTO pending_run
            VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent(), arrayOf(
            requireNotNull(snapshot.runId), program.id, program.titleRu,
            program.contractionMs, program.relaxationMs, program.repetitions,
            snapshot.confirmedActiveMs, snapshot.currentRepetition,
            snapshot.currentPhase.name, snapshot.phaseRemainingMs
        ))
    }

    fun pending(): WatchCheckpoint? =
        readableDatabase.rawQuery("SELECT * FROM pending_run", null).use { row ->
            if (!row.moveToFirst()) return null
            val program = DemoProtocolConfig(
                row.getString(2), row.getString(3), row.getLong(4), row.getLong(5), row.getInt(6)
            )
            WatchCheckpoint(row.getString(1), program, row.getLong(7), row.getInt(8),
                PhaseType.valueOf(row.getString(9)), row.getLong(10))
        }

    fun discard(id: String) {
        writableDatabase.delete("pending_run", "id = ?", arrayOf(id))
    }

    fun save(workout: CompletedWorkout) {
        val values = ContentValues().apply {
            put("id", workout.id)
            put("completed_at_ms", workout.completedAtMs)
            put("title", workout.title)
            put("duration_ms", workout.durationMs)
        }
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.insertWithOnConflict("completed_workouts", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            discard(workout.id)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun list(): List<CompletedWorkout> =
        readableDatabase.query(
            "completed_workouts",
            arrayOf("id", "completed_at_ms", "title", "duration_ms"),
            null, null, null, null, "completed_at_ms DESC, rowid DESC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        CompletedWorkout(
                            cursor.getString(0),
                            cursor.getLong(1),
                            cursor.getString(2),
                            cursor.getLong(3)
                        )
                    )
                }
            }
        }

    fun lastCompletedTitle(): String? =
        readableDatabase.query(
            "completed_workouts", arrayOf("title"), null, null, null, null,
            "completed_at_ms DESC, rowid DESC", "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}
