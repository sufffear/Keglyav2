package com.velaris.wear

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal const val HISTORY_DATABASE = "workout-history.db"

internal class WorkoutHistory(context: Context) :
    SQLiteOpenHelper(context, HISTORY_DATABASE, null, 1) {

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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
        error("Unsupported history migration: $oldVersion to $newVersion")

    fun save(workout: CompletedWorkout) {
        val values = ContentValues().apply {
            put("id", workout.id)
            put("completed_at_ms", workout.completedAtMs)
            put("title", workout.title)
            put("duration_ms", workout.durationMs)
        }
        writableDatabase.insertWithOnConflict(
            "completed_workouts", null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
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
