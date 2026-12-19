package com.example.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.DailyPlanEntity
import com.example.data.DailySlotEntity
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.domain.PlanGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReminderSchedulerTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun clearStores() {
        context.getSharedPreferences("velaris_reminders", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun legacyOporaChoiceMigratesIdempotentlyWithTime2000() {
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
            .edit().putBoolean("evening_reminder", true).commit()

        val migrated = ReminderStore.load(context)
        val opora = migrated.config(ReminderKind.OPORA_READING)
        assertTrue(opora.enabled)
        assertEquals(20, opora.hour)
        assertEquals(0, opora.minute)
        assertEquals(ALL_DAYS_MASK, opora.daysMask)
        ReminderKind.entries.filter { it.isTraining }.forEach { kind ->
            assertFalse("Тренировочные напоминания выключены по умолчанию", migrated.config(kind).enabled)
        }

        // Повторная загрузка и изменение старого ключа не перезаписывают новое состояние.
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE)
            .edit().putBoolean("evening_reminder", false).commit()
        val again = ReminderStore.load(context)
        assertTrue(again.config(ReminderKind.OPORA_READING).enabled)
    }

    @Test fun defaultTimesAndDistinctNotificationIds() {
        val state = ReminderState.defaults()
        assertEquals(listOf(8 to 0, 14 to 0, 20 to 0, 20 to 0), ReminderKind.entries.map {
            val cfg = state.config(it)
            cfg.hour to cfg.minute
        })
        assertEquals(4, ReminderKind.entries.map { it.notificationId }.distinct().size)
        assertEquals(1901, ReminderKind.OPORA_READING.notificationId)
        assertTrue(ReminderKind.entries.filter { it.isTraining }.none { state.config(it).enabled })
    }

    @Test fun nextTriggerRespectsWeekdaysAndSkippedDate() {
        val state = ReminderState.defaults().withConfig(
            ReminderConfig(
                kind = ReminderKind.TRAINING_MORNING,
                enabled = true,
                hour = 8,
                minute = 0,
                daysMask = 0b0010101, // Пн, Ср, Пт
            )
        )
        val monday7 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 21, 7, 0, 0)
        }.timeInMillis
        val monday8 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 21, 8, 0, 0)
        }.timeInMillis
        val wednesday8 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 23, 8, 0, 0)
        }.timeInMillis
        val monday801 = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 21, 8, 1, 0)
        }.timeInMillis

        assertEquals(monday8, ReminderScheduler.nextTriggerMillis(state, ReminderKind.TRAINING_MORNING, monday7))
        assertEquals(wednesday8, ReminderScheduler.nextTriggerMillis(state, ReminderKind.TRAINING_MORNING, monday801))

        val skipped = state.copy(skippedDates = mapOf(ReminderKind.TRAINING_MORNING to "2026-12-21"))
        assertEquals(wednesday8, ReminderScheduler.nextTriggerMillis(skipped, ReminderKind.TRAINING_MORNING, monday7))
    }

    @Test fun quietHoursHandleDayAndMidnightIntervals() {
        val quiet = QuietHours(enabled = true, startHour = 22, startMinute = 0, endHour = 8, endMinute = 0)
        assertTrue(quiet.contains(22 * 60))
        assertTrue(quiet.contains(23 * 60 + 30))
        assertTrue(quiet.contains(7 * 60 + 59))
        assertFalse(quiet.contains(8 * 60))
        assertFalse(quiet.contains(12 * 60))
        assertFalse(quiet.copy(enabled = false).contains(23 * 60))
    }

    @Test fun rescheduleCreatesUniqueAlarmsAndCancelsDisabled() {
        val manager = context.getSystemService(AlarmManager::class.java)
        val state = ReminderState.defaults()
            .withConfig(ReminderConfig(ReminderKind.TRAINING_MORNING, enabled = true, hour = 8, minute = 0))
            .withConfig(ReminderConfig(ReminderKind.OPORA_READING, enabled = false))
        ReminderStore.save(context, state)
        ReminderScheduler.rescheduleAll(context)
        val alarms = shadowOf(manager).scheduledAlarms
        assertEquals(1, alarms.size)

        ReminderStore.save(context, state.withConfig(state.config(ReminderKind.TRAINING_MORNING).copy(enabled = false)))
        ReminderScheduler.rescheduleAll(context)
        assertTrue(shadowOf(manager).scheduledAlarms.isEmpty())
    }

    @Test fun planStatusSkipsRestDayAndCompletedAndMarksPartial() = runBlocking(Dispatchers.IO) {
        val db = VelarisDatabase.getInstance(context)
        val dao = db.velarisDao()
        val date = "2099-01-15"
        dao.insertDailyPlanIgnore(
            DailyPlanEntity(
                id = "real_$date",
                localDate = date,
                planId = "real_plan",
                planVersion = 2,
                isDemo = false,
            )
        )
        dao.insertDailySlotsIgnore(
            listOf(
                DailySlotEntity(
                    id = "slot_a_$date", dailyPlanId = "real_$date", localDate = date,
                    assignmentId = "a", groupCode = PlanGroup.MORNING.code, sortOrder = 1,
                    titleRu = "A", contractionMs = 1_000, relaxationMs = 1_000, repetitions = 10,
                    isLastInGroup = false, isDemo = false,
                ),
                DailySlotEntity(
                    id = "slot_b_$date", dailyPlanId = "real_$date", localDate = date,
                    assignmentId = "b", groupCode = PlanGroup.MORNING.code, sortOrder = 2,
                    titleRu = "B", contractionMs = 1_000, relaxationMs = 1_000, repetitions = 10,
                    isLastInGroup = true, isDemo = false,
                ),
            )
        )

        val empty = ReminderScheduler.evaluateTrainingStatus(context, PlanGroup.NOON.code, date)
        assertTrue("День отдыха без слотов пропускается", empty.shouldSkip)

        val started = ReminderScheduler.evaluateTrainingStatus(context, PlanGroup.MORNING.code, date)
        assertEquals(2, started.total)
        assertEquals(0, started.completed)
        assertFalse(started.shouldSkip)
        assertFalse(started.partial)

        dao.insertCompletionIgnore(
            WorkoutCompletionEntity(
                runId = "run_a", slotId = "slot_a_$date", localDate = date,
                completedAtEpochMs = 1L, optionalDifficulty = null, isDemo = false,
            )
        )
        val partial = ReminderScheduler.evaluateTrainingStatus(context, PlanGroup.MORNING.code, date)
        assertEquals(1, partial.completed)
        assertTrue(partial.partial)
        assertFalse(partial.shouldSkip)

        dao.insertCompletionIgnore(
            WorkoutCompletionEntity(
                runId = "run_b", slotId = "slot_b_$date", localDate = date,
                completedAtEpochMs = 2L, optionalDifficulty = null, isDemo = false,
            )
        )
        val complete = ReminderScheduler.evaluateTrainingStatus(context, PlanGroup.MORNING.code, date)
        assertEquals(2, complete.completed)
        assertTrue("Полностью выполненный период пропускается", complete.shouldSkip)
        assertFalse(complete.partial)
    }

    @Test fun notificationAllowedRequiresPermissionAndEnabledChannel() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue(ReminderScheduler.notificationsAllowed(context))
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(ReminderScheduler.notificationsAllowed(context))
    }
}
