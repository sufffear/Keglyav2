package com.example.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.data.DailyPlanEntity
import com.example.data.DailySlotEntity
import com.example.data.VelarisDao
import com.example.data.VelarisDatabase
import com.example.data.WorkoutCompletionEntity
import com.example.data.WorkoutPersistenceRepository
import com.example.domain.PlanGroup
import com.example.domain.SystemTimeProvider
import com.example.service.BenchSessionCoordinator
import java.lang.reflect.Proxy
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ReminderSchedulerTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before fun clearStores() {
        context.getSharedPreferences("velaris_reminders", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        BenchSessionCoordinator.resetToIdle()
    }

    private fun grantNotifications() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationsEnabled(true)
    }

    private fun formatDateForTest(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    private fun sourceFor(kind: ReminderKind, cfg: ReminderConfig, date: String): String =
        "${kind.id}|$date|${String.format(Locale.US, "%02d:%02d", cfg.hour, cfg.minute)}"

    private fun primaryEventPast(
        kind: ReminderKind,
        cfg: ReminderConfig,
        nowMillis: Long,
    ): ReminderEvent {
        val source = sourceFor(kind, cfg, formatDateForTest(nowMillis))
        return ReminderEvent(
            id = "$source|primary",
            kind = kind,
            sourceEventId = source,
            type = ReminderEventType.PRIMARY,
            scheduledAtMillis = nowMillis - 1_000L,
            status = ReminderEventStatus.PENDING,
        )
    }

    private fun oporaState(repeatMinutes: Int = 0): ReminderState =
        ReminderState.defaults().withConfig(
            ReminderConfig(
                kind = ReminderKind.OPORA_READING,
                enabled = true,
                hour = 20,
                minute = 0,
                daysMask = ALL_DAYS_MASK,
                repeatMinutes = repeatMinutes,
            )
        )

    private suspend fun clearRealPlanState() {
        val dao = VelarisDatabase.getInstance(context).velarisDao()
        dao.deleteRealWorkoutCompletions()
        dao.deleteRealWorkoutRuns()
        dao.deleteRealDailySlots()
        dao.deleteRealDailyPlans()
    }

    private fun alarmForEvent(eventId: String) =
        shadowOf(context.getSystemService(AlarmManager::class.java))
            .scheduledAlarms
            .firstOrNull {
                shadowOf(it.operation).savedIntent
                    .getStringExtra(EXTRA_REMINDER_EVENT_ID) == eventId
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
        val primary = ReminderStore.load(context).pendingEvents(ReminderKind.TRAINING_MORNING)
            .single { it.type == ReminderEventType.PRIMARY }
        assertEquals(primary.id, shadowOf(alarms[0].operation).savedIntent.getStringExtra(EXTRA_REMINDER_EVENT_ID))

        ReminderStore.save(context, state.withConfig(state.config(ReminderKind.TRAINING_MORNING).copy(enabled = false)))
        ReminderScheduler.rescheduleAll(context)
        assertTrue(shadowOf(manager).scheduledAlarms.isEmpty())
        assertTrue(ReminderStore.load(context).pendingEvents().isEmpty())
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
        assertEquals(TrainingPlanState.REST_DAY, empty.state)
        assertTrue("День отдыха без слотов пропускается", empty.shouldSkip)
        assertFalse(empty.partial)

        val started = ReminderScheduler.evaluateTrainingStatus(context, PlanGroup.MORNING.code, date)
        assertEquals(TrainingPlanState.ASSIGNED, started.state)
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
        assertEquals(TrainingPlanState.PARTIAL, partial.state)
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
        assertEquals(TrainingPlanState.COMPLETED, complete.state)
        assertEquals(2, complete.completed)
        assertTrue("Полностью выполненный период пропускается", complete.shouldSkip)
        assertFalse(complete.partial)
    }

    @Test
    fun missingDailyPlanUsesRealPlanReadOnlyBeforeAppOpensNewDay() = runBlocking(Dispatchers.IO) {
        val db = VelarisDatabase.getInstance(context)
        val dao = db.velarisDao()
        clearRealPlanState()
        WorkoutPersistenceRepository(dao, SystemTimeProvider()).ensureBuiltinPlansSeeded()
        val date = "2099-02-20"
        assertNull(dao.getDailyPlan(date, false))

        val status = ReminderScheduler.evaluateTrainingStatus(context, PlanGroup.MORNING.code, date)
        assertEquals(TrainingPlanState.ASSIGNED, status.state)
        assertEquals(3, status.total)
        assertEquals(0, status.completed)
        assertFalse(status.shouldSkip)
        assertFalse(status.partial)

        // Проверка напоминания не создаёт дневной план, сессии, завершения или прогресс.
        assertNull(dao.getDailyPlan(date, false))
        assertTrue(dao.getCompletionsForDate(date, false).isEmpty())
        assertTrue(dao.getActiveOrInterruptedRuns().isEmpty())
    }

    @Test
    fun realRestDayIsDistinctFromMissingPlan() = runBlocking(Dispatchers.IO) {
        val db = VelarisDatabase.getInstance(context)
        val dao = db.velarisDao()
        val date = "2099-02-21"
        dao.insertDailyPlanIgnore(
            DailyPlanEntity(
                id = "real_$date",
                localDate = date,
                planId = WorkoutPersistenceRepository.REAL_PLAN_STANDARD_3,
                planVersion = WorkoutPersistenceRepository.REAL_PLAN_CURRENT_VERSION,
                isDemo = false,
            )
        )
        val status = ReminderScheduler.evaluateTrainingStatus(context, PlanGroup.MORNING.code, date)
        assertEquals(TrainingPlanState.REST_DAY, status.state)
        assertEquals(0, status.total)
        assertTrue(status.shouldSkip)
    }

    @Test
    fun databaseReadErrorIsExplicitAndNeverCountsAsCompletedWorkout() = runBlocking {
        val failingDao = Proxy.newProxyInstance(
            VelarisDao::class.java.classLoader,
            arrayOf(VelarisDao::class.java),
        ) { _, _, _ -> throw IllegalStateException("database unavailable") } as VelarisDao

        val status = ReminderScheduler.evaluateTrainingStatus(
            failingDao,
            PlanGroup.MORNING.code,
            "2099-03-01",
        )
        assertEquals(TrainingPlanState.READ_ERROR, status.state)
        assertFalse(status.shouldSkip)
        assertFalse(status.partial)
        assertTrue(status.errorMessageRu?.contains("unavailable") == true)
    }

    @Test
    fun notificationAllowedRequiresPermissionAndEnabledChannel() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue(ReminderScheduler.notificationsAllowed(context))
        shadowOf(manager).setNotificationsEnabled(false)
        assertFalse(ReminderScheduler.notificationsAllowed(context))
    }

    @Test
    fun primarySchedulesSingleAutoRepeatAndSameEventIsNotDeliveredTwice() = runBlocking {
        grantNotifications()
        val now = System.currentTimeMillis()
        val state = oporaState(repeatMinutes = 15)
        val event = primaryEventPast(ReminderKind.OPORA_READING, state.config(ReminderKind.OPORA_READING), now)
        ReminderStore.save(context, state.copy(events = listOf(event)))

        ReminderScheduler.onFire(context, ReminderKind.OPORA_READING, event.id)

        val after = ReminderStore.load(context)
        assertEquals(ReminderEventStatus.COMPLETED, after.eventById(event.id)?.status)
        val repeats = after.events.filter {
            it.kind == ReminderKind.OPORA_READING &&
                it.type == ReminderEventType.AUTO_REPEAT &&
                it.sourceEventId == event.sourceEventId
        }
        assertEquals("Максимум один автоматический повтор на основное событие", 1, repeats.size)
        assertTrue(repeats.single().isPending)
        assertNotNull(alarmForEvent(repeats.single().id))

        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))
        val countBefore = notifications.size()
        ReminderScheduler.onFire(context, ReminderKind.OPORA_READING, event.id)
        assertEquals("Повторное срабатывание того же события не создаёт новое уведомление", countBefore, notifications.size())
        assertEquals(1, ReminderStore.load(context).events.count {
            it.kind == ReminderKind.OPORA_READING &&
                it.type == ReminderEventType.AUTO_REPEAT &&
                it.sourceEventId == event.sourceEventId
        })
    }

    @Test
    fun manualSnoozeWorksAfterAutoRepeatAndUsesDistinctEventId() = runBlocking {
        grantNotifications()
        val now = System.currentTimeMillis()
        val state = oporaState(repeatMinutes = 15)
        val primary = primaryEventPast(ReminderKind.OPORA_READING, state.config(ReminderKind.OPORA_READING), now)
        ReminderStore.save(context, state.copy(events = listOf(primary)))
        ReminderScheduler.onFire(context, ReminderKind.OPORA_READING, primary.id)

        val repeat = ReminderStore.load(context).pendingEvents(ReminderKind.OPORA_READING)
            .single { it.type == ReminderEventType.AUTO_REPEAT }
        val repeatAlarm = requireNotNull(alarmForEvent(repeat.id))
        val repeatRequestCode = shadowOf(repeatAlarm.operation).requestCode

        // Имитируем срабатывание автоматического повтора.
        ReminderStore.update(context) { latest ->
            latest.copy(events = latest.events.map {
                if (it.id == repeat.id) it.copy(scheduledAtMillis = System.currentTimeMillis() - 1_000L) else it
            })
        }
        ReminderScheduler.onFire(context, ReminderKind.OPORA_READING, repeat.id)
        val afterRepeat = ReminderStore.load(context)
        assertEquals(ReminderEventStatus.COMPLETED, afterRepeat.eventById(repeat.id)?.status)
        assertEquals(1, afterRepeat.events.count {
            it.kind == ReminderKind.OPORA_READING && it.type == ReminderEventType.AUTO_REPEAT &&
                it.sourceEventId == primary.sourceEventId
        })

        val snoozeStartedAt = System.currentTimeMillis()
        ReminderScheduler.snooze(context, ReminderKind.OPORA_READING, primary.sourceEventId)
        val afterSnooze = ReminderStore.load(context)
        val snooze = afterSnooze.pendingEvents(ReminderKind.OPORA_READING)
            .single { it.type == ReminderEventType.SNOOZE }
        assertNotEquals(repeat.id, snooze.id)
        assertTrue(snooze.id != repeat.id && snooze.sourceEventId == primary.sourceEventId)
        assertTrue(snooze.scheduledAtMillis in (snoozeStartedAt + 15 * 60_000L)..(snoozeStartedAt + 15 * 60_000L + 5_000L))
        val snoozeAlarm = requireNotNull(alarmForEvent(snooze.id))
        assertNotEquals(repeatRequestCode, shadowOf(snoozeAlarm.operation).requestCode)
        assertNull("После выбора «Напомнить позже» старое уведомление снимается",
            shadowOf(context.getSystemService(NotificationManager::class.java))
                .getNotification(ReminderKind.OPORA_READING.notificationId))
    }

    @Test
    fun manualSnoozeSurvivesActivityRescheduleAndReboot() = runBlocking {
        grantNotifications()
        ReminderStore.save(context, oporaState())
        ReminderScheduler.rescheduleAll(context)
        ReminderScheduler.snooze(context, ReminderKind.OPORA_READING)
        val snooze = ReminderStore.load(context).pendingEvents(ReminderKind.OPORA_READING)
            .single { it.type == ReminderEventType.SNOOZE }

        // Пересоздание Activity (MainActivity.onCreate вызывает rescheduleAll()).
        val activityController = Robolectric.buildActivity(MainActivity::class.java).create()
        try {
            val afterAppReschedule = ReminderStore.load(context).eventById(snooze.id)
            assertEquals(ReminderEventStatus.PENDING, afterAppReschedule?.status)
            assertEquals(snooze.scheduledAtMillis, afterAppReschedule?.scheduledAtMillis)
            assertNotNull(alarmForEvent(snooze.id))
        } finally {
            activityController.destroy()
        }

        val originalZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            ReminderReceiver().onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
            assertEquals(ReminderEventStatus.PENDING, ReminderStore.load(context).eventById(snooze.id)?.status)
            assertNotNull(alarmForEvent(snooze.id))

            ReminderReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
            assertEquals(ReminderEventStatus.PENDING, ReminderStore.load(context).eventById(snooze.id)?.status)
            assertNotNull(alarmForEvent(snooze.id))

            ReminderReceiver().onReceive(context, Intent(Intent.ACTION_DATE_CHANGED))
            assertNotNull(alarmForEvent(snooze.id))
        } finally {
            TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun autoRepeatSurvivesChangingAnotherReminderSchedule() = runBlocking {
        grantNotifications()
        val now = System.currentTimeMillis()
        val state = oporaState(repeatMinutes = 15)
        val primary = primaryEventPast(ReminderKind.OPORA_READING, state.config(ReminderKind.OPORA_READING), now)
        ReminderStore.save(context, state.copy(events = listOf(primary)))
        ReminderScheduler.onFire(context, ReminderKind.OPORA_READING, primary.id)

        val repeat = ReminderStore.load(context).pendingEvents(ReminderKind.OPORA_READING)
            .single { it.type == ReminderEventType.AUTO_REPEAT }
        val repeatTrigger = repeat.scheduledAtMillis

        ReminderScheduler.updateState(context) { latest ->
            latest.withConfig(
                latest.config(ReminderKind.TRAINING_EVENING).copy(
                    enabled = true,
                    hour = 19,
                    minute = 30,
                    repeatMinutes = 30,
                )
            )
        }

        val after = ReminderStore.load(context)
        val preserved = after.eventById(repeat.id)
        assertEquals(ReminderEventStatus.PENDING, preserved?.status)
        assertEquals(repeatTrigger, preserved?.scheduledAtMillis)
        assertNotNull(alarmForEvent(repeat.id))
    }

    @Test
    fun quietHoursCancelPendingEventWithoutAutoRepeat() = runBlocking {
        grantNotifications()
        val now = System.currentTimeMillis()
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        val quiet = QuietHours(
            enabled = true,
            startHour = hour,
            startMinute = 0,
            endHour = (hour + 1) % 24,
            endMinute = 0,
        )
        val state = oporaState(repeatMinutes = 15).copy(quiet = quiet)
        val event = primaryEventPast(ReminderKind.OPORA_READING, state.config(ReminderKind.OPORA_READING), now)
        ReminderStore.save(context, state.copy(events = listOf(event)))

        ReminderScheduler.onFire(context, ReminderKind.OPORA_READING, event.id)

        val after = ReminderStore.load(context)
        assertEquals(ReminderEventStatus.CANCELLED, after.eventById(event.id)?.status)
        assertTrue(after.events.none {
            it.kind == ReminderKind.OPORA_READING && it.type == ReminderEventType.AUTO_REPEAT
        })
        assertNull(
            shadowOf(context.getSystemService(NotificationManager::class.java))
                .getNotification(ReminderKind.OPORA_READING.notificationId)
        )
    }

    @Test
    fun skipTodayCancelsPendingSnoozeAndSchedulesNextDay() = runBlocking {
        grantNotifications()
        val today = formatDateForTest(System.currentTimeMillis())
        ReminderStore.save(context, oporaState())
        ReminderScheduler.rescheduleAll(context)
        ReminderScheduler.snooze(context, ReminderKind.OPORA_READING)
        val snooze = ReminderStore.load(context).pendingEvents(ReminderKind.OPORA_READING)
            .single { it.type == ReminderEventType.SNOOZE }

        ReminderScheduler.skipToday(context, ReminderKind.OPORA_READING)

        val after = ReminderStore.load(context)
        assertEquals(today, after.skippedDates[ReminderKind.OPORA_READING])
        assertEquals(ReminderEventStatus.CANCELLED, after.eventById(snooze.id)?.status)
        val pending = after.pendingEvents(ReminderKind.OPORA_READING)
        assertEquals(1, pending.size)
        assertEquals(ReminderEventType.PRIMARY, pending.single().type)
        val nextDate = pending.single().sourceEventId.split("|").getOrNull(1)
        assertNotEquals(today, nextDate)
        assertNotNull(alarmForEvent(pending.single().id))
        assertNull(alarmForEvent(snooze.id))
    }

    @Test
    fun coldStartReceiverDeliversMorningReminderWithoutDailyPlanOrActivity() = runBlocking {
        grantNotifications()
        val db = VelarisDatabase.getInstance(context)
        val dao = db.velarisDao()
        clearRealPlanState()
        WorkoutPersistenceRepository(dao, SystemTimeProvider()).ensureBuiltinPlansSeeded()
        val now = System.currentTimeMillis()
        val date = formatDateForTest(now)
        val cfg = ReminderConfig(
            kind = ReminderKind.TRAINING_MORNING,
            enabled = true,
            hour = 8,
            minute = 0,
            daysMask = ALL_DAYS_MASK,
            repeatMinutes = 0,
        )
        val state = ReminderState.defaults().withConfig(cfg)
        val event = primaryEventPast(ReminderKind.TRAINING_MORNING, cfg, now)
        ReminderStore.save(context, state.copy(events = listOf(event)))
        assertNull(dao.getDailyPlan(date, false))

        val intent = Intent("$REMINDER_ACTION_FIRE:${ReminderKind.TRAINING_MORNING.id}:0").apply {
            putExtra(EXTRA_REMINDER_KIND, ReminderKind.TRAINING_MORNING.id)
            putExtra(EXTRA_REMINDER_EVENT_ID, event.id)
            putExtra(EXTRA_REMINDER_ATTEMPT, 0)
        }
        ReminderReceiver().onReceive(context, intent)
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline &&
            ReminderStore.load(context).eventById(event.id)?.status == ReminderEventStatus.PENDING
        ) {
            Thread.sleep(20L)
        }

        val after = ReminderStore.load(context)
        assertEquals(ReminderEventStatus.COMPLETED, after.eventById(event.id)?.status)
        assertNotNull(
            shadowOf(context.getSystemService(NotificationManager::class.java))
                .getNotification(ReminderKind.TRAINING_MORNING.notificationId)
        )
        assertNull("Доставка напоминания не создаёт DailyPlan", dao.getDailyPlan(date, false))
        assertTrue(dao.getCompletionsForDate(date, false).isEmpty())
    }
}
