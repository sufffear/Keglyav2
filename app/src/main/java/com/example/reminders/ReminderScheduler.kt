package com.example.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.VelarisDao
import com.example.data.VelarisDatabase
import com.example.data.WorkoutPersistenceRepository
import com.example.service.BenchSessionCoordinator
import com.example.ui.KEY_EVENING_REMINDER
import com.example.ui.OPORA_PREFS_NAME
import com.example.ui.OPEN_OPORA
import com.example.ui.OporaReminderReceiver
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException

internal const val REMINDER_CHANNEL_ID = "velaris_evening"
internal const val REMINDER_ACTION_FIRE = "com.example.reminders.action.FIRE"
internal const val REMINDER_ACTION_SNOOZE = "com.example.reminders.action.SNOOZE"
internal const val REMINDER_ACTION_SKIP = "com.example.reminders.action.SKIP"
internal const val EXTRA_REMINDER_KIND = "reminder_kind"
internal const val EXTRA_REMINDER_ATTEMPT = "reminder_attempt"
internal const val EXTRA_REMINDER_EVENT_ID = "reminder_event_id"
internal const val EXTRA_REMINDER_SOURCE_ID = "reminder_source_id"
internal const val OPEN_PLAN = "com.velaris.app.plus.OPEN_PLAN"
private const val REQUEST_BASE = 5100
private const val LEGACY_OPORA_REQUEST_CODE = 1901
private const val MAX_PENDING_LATENESS_MS = 24 * 60 * 60 * 1000L
private const val EARLY_DELIVERY_TOLERANCE_MS = 1_000L
private const val TAG = "VelarisReminders"

internal enum class TrainingPlanState {
    /** Запись дневного плана ещё не сформирована и действующий реальный план не найден. */
    NOT_FORMED,
    /** Реальный день отдыха: в плане нет тренировок для периода. */
    REST_DAY,
    /** Тренировки назначены, выполненных пока нет. */
    ASSIGNED,
    /** Период выполнен частично. */
    PARTIAL,
    /** Период полностью выполнен. */
    COMPLETED,
    /** Ошибка чтения локальной БД. */
    READ_ERROR,
}

internal data class TrainingPlanStatus(
    val state: TrainingPlanState,
    val total: Int = 0,
    val completed: Int = 0,
    val errorMessageRu: String? = null,
) {
    val shouldSkip: Boolean
        get() = state == TrainingPlanState.REST_DAY || state == TrainingPlanState.COMPLETED
    val partial: Boolean
        get() = state == TrainingPlanState.PARTIAL
}

private data class SourceSchedule(
    val date: String,
    val hour: Int,
    val minute: Int,
)

internal object ReminderScheduler {
    @Synchronized
    fun updateState(context: Context, transform: (ReminderState) -> ReminderState): ReminderState {
        ReminderStore.update(context, transform)
        return rescheduleAllLocked(context)
    }

    @Synchronized
    fun rescheduleAll(context: Context) {
        rescheduleAllLocked(context)
    }

    /** Полная очистка пользовательских расписаний, системных будильников и уведомлений напоминаний. */
    @Synchronized
    fun clearAll(context: Context) {
        for (kind in ReminderKind.entries) {
            for (slot in 0..2) cancelAlarm(context, kind, slot)
            cancelNotification(context, kind)
        }
        cancelLegacyAlarm(context)
        ReminderStore.resetToDefaults(context)
        context.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_EVENING_REMINDER, false)
            .commit()
    }

    fun cancelAllNotifications(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        for (kind in ReminderKind.entries) manager.cancel(kind.notificationId)
    }

    fun notificationsAllowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return false
        return Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(REMINDER_CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun rescheduleAllLocked(context: Context): ReminderState {
        cancelLegacyAlarm(context)
        val now = System.currentTimeMillis()
        for (kind in ReminderKind.entries) {
            for (slot in 0..2) cancelAlarm(context, kind, slot)
        }
        val finalState = ReminderStore.update(context) { current ->
            rebuildStateForReschedule(current, now)
        }
        finalState.pendingEvents().forEach { event ->
            scheduleAlarmForEvent(context, event)
        }
        return finalState
    }

    private fun rebuildStateForReschedule(current: ReminderState, now: Long): ReminderState {
        val events = mutableListOf<ReminderEvent>()
        val seenRepeatSources = mutableSetOf<String>()
        val seenSnoozeKinds = mutableSetOf<ReminderKind>()

        for (event in current.events) {
            if (!event.isPending) {
                events.add(event)
                continue
            }
            val cfg = current.config(event.kind)
            if (!cfg.enabled || cfg.daysMask == 0) {
                events.add(event.copy(status = ReminderEventStatus.CANCELLED))
                continue
            }
            when (event.type) {
                ReminderEventType.PRIMARY -> {
                    // Основное событие пересчитывается по актуальному расписанию ниже.
                    events.add(event.copy(status = ReminderEventStatus.CANCELLED))
                }
                ReminderEventType.AUTO_REPEAT -> {
                    val unique = seenRepeatSources.add(event.sourceEventId)
                    val valid = unique && continuationStillValid(event, cfg, current, now)
                    events.add(
                        if (valid) event
                        else event.copy(status = ReminderEventStatus.CANCELLED)
                    )
                }
                ReminderEventType.SNOOZE -> {
                    val unique = seenSnoozeKinds.add(event.kind)
                    val valid = unique && continuationStillValid(event, cfg, current, now)
                    events.add(
                        if (valid) event
                        else event.copy(status = ReminderEventStatus.CANCELLED)
                    )
                }
            }
        }

        for (kind in ReminderKind.entries) {
            val cfg = current.config(kind)
            if (!cfg.enabled || cfg.daysMask == 0) continue
            val at = nextTriggerMillis(current, kind, now) ?: continue
            val source = buildSourceEventId(kind, at)
            val primaryId = "$source|primary"
            val index = events.indexOfFirst { it.id == primaryId }
            if (index >= 0) {
                val existing = events[index]
                if (existing.status == ReminderEventStatus.COMPLETED) continue
                events[index] = existing.copy(
                    scheduledAtMillis = at,
                    status = ReminderEventStatus.PENDING,
                )
            } else {
                events.add(
                    ReminderEvent(
                        id = primaryId,
                        kind = kind,
                        sourceEventId = source,
                        type = ReminderEventType.PRIMARY,
                        scheduledAtMillis = at,
                    )
                )
            }
        }
        return current.copy(events = events)
    }

    private fun continuationStillValid(
        event: ReminderEvent,
        cfg: ReminderConfig,
        state: ReminderState,
        now: Long,
    ): Boolean {
        if (now - event.scheduledAtMillis > MAX_PENDING_LATENESS_MS) return false
        if (!sourceMatchesConfig(event, cfg)) return false
        val source = parseSource(event.sourceEventId)
        if (source != null) {
            if (state.skippedDates[event.kind] == source.date) return false
        }
        val skippedDate = state.skippedDates[event.kind]
        if (skippedDate != null && skippedDate == formatLocalDate(event.scheduledAtMillis)) {
            return false
        }
        return true
    }

    fun nextTriggerMillis(state: ReminderState, kind: ReminderKind, nowMillis: Long): Long? {
        val cfg = state.config(kind)
        if (!cfg.enabled || cfg.daysMask == 0) return null
        val cal = Calendar.getInstance()
        for (offset in 0..15) {
            cal.timeInMillis = nowMillis
            cal.add(Calendar.DAY_OF_YEAR, offset)
            cal.set(Calendar.HOUR_OF_DAY, cfg.hour.coerceIn(0, 23))
            cal.set(Calendar.MINUTE, cfg.minute.coerceIn(0, 59))
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dayIndex = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Пн=0 … Вс=6
            if (!cfg.isDayEnabled(dayIndex)) continue
            if (cal.timeInMillis <= nowMillis) continue
            val localDate = formatLocalDate(cal.timeInMillis)
            if (state.skippedDates[kind] == localDate) continue
            return cal.timeInMillis
        }
        return null
    }

    private fun scheduleNextRegular(
        context: Context,
        kind: ReminderKind,
        nowMillis: Long,
        skipSourceEventId: String? = null,
    ) {
        var toSchedule: ReminderEvent? = null
        ReminderStore.update(context) { state ->
            val cfg = state.config(kind)
            if (!cfg.enabled || cfg.daysMask == 0) return@update state
            var at = nextTriggerMillis(state, kind, nowMillis) ?: return@update state
            var source = buildSourceEventId(kind, at)
            if (skipSourceEventId != null && source == skipSourceEventId) {
                at = nextTriggerMillis(state, kind, at) ?: return@update state
                source = buildSourceEventId(kind, at)
            }
            val primaryId = "$source|primary"
            val existing = state.eventById(primaryId)
            if (existing?.status == ReminderEventStatus.COMPLETED) return@update state
            val event = existing?.copy(
                scheduledAtMillis = at,
                status = ReminderEventStatus.PENDING,
            ) ?: ReminderEvent(
                id = primaryId,
                kind = kind,
                sourceEventId = source,
                type = ReminderEventType.PRIMARY,
                scheduledAtMillis = at,
            )
            toSchedule = event
            val mapped = state.events.map { current ->
                when {
                    current.id == primaryId -> event
                    current.kind == kind && current.type == ReminderEventType.PRIMARY && current.isPending ->
                        current.copy(status = ReminderEventStatus.CANCELLED)
                    else -> current
                }
            }
            state.copy(
                events = if (mapped.any { it.id == primaryId }) mapped else mapped + event
            )
        }
        val scheduled = toSchedule
        if (scheduled != null) {
            scheduleAlarmForEvent(context, scheduled)
        } else {
            cancelAlarm(context, kind, ReminderEventType.PRIMARY.slot)
        }
    }

    private fun requestCode(kind: ReminderKind, slot: Int): Int =
        REQUEST_BASE + kind.ordinal * 10 + slot

    private fun fireAction(kind: ReminderKind, slot: Int): String =
        "$REMINDER_ACTION_FIRE:${kind.id}:$slot"

    private fun alarmIntent(
        context: Context,
        kind: ReminderKind,
        slot: Int,
        attempt: Int,
        eventId: String?,
    ): Intent = Intent(context, ReminderReceiver::class.java).apply {
        action = fireAction(kind, slot)
        putExtra(EXTRA_REMINDER_KIND, kind.id)
        putExtra(EXTRA_REMINDER_ATTEMPT, attempt)
        if (eventId != null) putExtra(EXTRA_REMINDER_EVENT_ID, eventId)
    }

    private fun scheduleAlarmForEvent(context: Context, event: ReminderEvent) {
        val attempt = if (event.type == ReminderEventType.PRIMARY) 0 else 1
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode(event.kind, event.type.slot),
            alarmIntent(context, event.kind, event.type.slot, attempt, event.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Неточный будильник: не требует разрешения на точные будильники.
        context.getSystemService(AlarmManager::class.java)
            ?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.scheduledAtMillis, pending)
    }

    private fun cancelAlarm(context: Context, kind: ReminderKind, slot: Int) {
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode(kind, slot),
            alarmIntent(context, kind, slot, 1, null),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            context.getSystemService(AlarmManager::class.java)?.cancel(pending)
            pending.cancel()
        }
    }

    private fun cancelLegacyAlarm(context: Context) {
        val pending = PendingIntent.getBroadcast(
            context,
            LEGACY_OPORA_REQUEST_CODE,
            Intent(context, OporaReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            context.getSystemService(AlarmManager::class.java)?.cancel(pending)
            pending.cancel()
        }
    }

    suspend fun onFire(context: Context, kind: ReminderKind, eventId: String?) {
        val now = System.currentTimeMillis()
        val initialState = ReminderStore.load(context)
        val event = eventId?.let { initialState.eventById(it) } ?: return
        if (!event.isPending || event.kind != kind) return

        if (event.scheduledAtMillis > now + EARLY_DELIVERY_TOLERANCE_MS) {
            scheduleAlarmForEvent(context, event)
            return
        }

        try {
            val cfg = initialState.config(kind)
            if (!cfg.enabled || cfg.daysMask == 0 ||
                !eventStillScheduled(initialState, event, cfg, now)
            ) {
                cancelEvent(context, event.id)
                return
            }
            if (isQuietNow(initialState.quiet, now)) {
                cancelEvent(context, event.id)
                return
            }
            if (BenchSessionCoordinator.engineSnapshot.value.isActiveOrPaused) {
                cancelEvent(context, event.id)
                return
            }
            if (!notificationsAllowed(context)) {
                cancelEvent(context, event.id)
                return
            }

            var partial = false
            if (kind.isTraining) {
                val groupCode = kind.planGroupCode ?: return
                val status = evaluateTrainingStatus(context, groupCode, formatLocalDate(now))
                when (status.state) {
                    TrainingPlanState.REST_DAY,
                    TrainingPlanState.COMPLETED -> {
                        cancelEvent(context, event.id)
                        return
                    }
                    TrainingPlanState.PARTIAL -> partial = true
                    TrainingPlanState.ASSIGNED -> partial = false
                    TrainingPlanState.NOT_FORMED,
                    TrainingPlanState.READ_ERROR -> {
                        // Не приравниваем отсутствие плана/ошибку чтения к выполненной тренировке.
                        Log.w(
                            TAG,
                            "Reminder $kind: cannot verify training plan (${status.state}): " +
                                (status.errorMessageRu ?: "no details")
                        )
                        partial = false
                    }
                }
            }

            if (BenchSessionCoordinator.engineSnapshot.value.isActiveOrPaused) {
                cancelEvent(context, event.id)
                return
            }

            var accepted = false
            var repeatEvent: ReminderEvent? = null
            val updated = ReminderStore.update(context) { latest ->
                val latestEvent = latest.eventById(event.id)
                val latestCfg = latest.config(kind)
                if (latestEvent == null || !latestEvent.isPending ||
                    !latestCfg.enabled || latestCfg.daysMask == 0 ||
                    !eventStillScheduled(latest, latestEvent, latestCfg, now)
                ) {
                    accepted = false
                    if (latestEvent != null && latestEvent.isPending) {
                        return@update latest.copy(
                            events = latest.events.map {
                                if (it.id == event.id) it.copy(status = ReminderEventStatus.CANCELLED)
                                else it
                            }
                        )
                    }
                    return@update latest
                }
                var events = latest.events.map {
                    if (it.id == event.id) it.copy(status = ReminderEventStatus.COMPLETED) else it
                }
                if (latestEvent.type == ReminderEventType.PRIMARY && latestCfg.repeatMinutes > 0) {
                    val source = latestEvent.sourceEventId
                    val repeatAlreadyExists = latest.events.any { existing ->
                        existing.kind == kind &&
                            existing.type == ReminderEventType.AUTO_REPEAT &&
                            existing.sourceEventId == source
                    }
                    if (!repeatAlreadyExists) {
                        val repeatAt = now + latestCfg.repeatMinutes * 60_000L
                        val repeat = ReminderEvent(
                            id = "$source|repeat",
                            kind = kind,
                            sourceEventId = source,
                            type = ReminderEventType.AUTO_REPEAT,
                            scheduledAtMillis = repeatAt,
                        )
                        repeatEvent = repeat
                        events = events + repeat
                    }
                }
                accepted = true
                latest.copy(
                    events = events,
                    lastDelivered = latest.lastDelivered + (kind to event.id),
                )
            }
            if (!accepted) return

            repeatEvent?.let { scheduleAlarmForEvent(context, it) }
            val sourceId = updated.eventById(event.id)?.sourceEventId ?: event.sourceEventId
            postReminderNotification(context, kind, partial, sourceId)
        } finally {
            if (event.type == ReminderEventType.PRIMARY) {
                // Следующее плановое событие ставится независимо от исхода текущей доставки,
                // но то же самое событие никогда не пересоздаётся после отмены/доставки.
                scheduleNextRegular(
                    context = context,
                    kind = kind,
                    nowMillis = maxOf(System.currentTimeMillis(), event.scheduledAtMillis),
                    skipSourceEventId = event.sourceEventId,
                )
            }
        }
    }

    /** Совместимый вход для старых тестов/будильников без идентификатора события. */
    suspend fun onFire(context: Context, kind: ReminderKind, attempt: Int) {
        val state = ReminderStore.load(context)
        val type = if (attempt == 0) ReminderEventType.PRIMARY else ReminderEventType.AUTO_REPEAT
        val event = state.events
            .filter { it.kind == kind && it.isPending && it.type == type }
            .minByOrNull { it.scheduledAtMillis }
        if (event != null) {
            onFire(context, kind, event.id)
        }
    }

    private fun cancelEvent(context: Context, eventId: String) {
        ReminderStore.update(context) { state ->
            state.copy(
                events = state.events.map {
                    if (it.id == eventId && it.isPending) {
                        it.copy(status = ReminderEventStatus.CANCELLED)
                    } else {
                        it
                    }
                }
            )
        }
    }

    suspend fun snooze(context: Context, kind: ReminderKind, sourceEventId: String? = null) {
        cancelNotification(context, kind)
        val now = System.currentTimeMillis()
        var snoozeEvent: ReminderEvent? = null
        ReminderStore.update(context) { state ->
            val cfg = state.config(kind)
            if (!cfg.enabled || cfg.daysMask == 0) return@update state
            val source = sourceEventId?.takeIf { it.isNotBlank() }
                ?: state.events
                    .filter { it.kind == kind && it.status == ReminderEventStatus.COMPLETED }
                    .maxByOrNull { it.scheduledAtMillis }
                    ?.sourceEventId
                ?: sourceIdForConfig(kind, cfg, formatLocalDate(now))
            val cancelled = state.events.map { event ->
                if (event.kind == kind && event.isPending &&
                    (event.type == ReminderEventType.AUTO_REPEAT || event.type == ReminderEventType.SNOOZE)
                ) {
                    event.copy(status = ReminderEventStatus.CANCELLED)
                } else {
                    event
                }
            }
            val scheduledAt = now + 15 * 60_000L
            var id = "$source|snooze|$scheduledAt"
            var suffix = 0
            while (cancelled.any { it.id == id }) {
                suffix++
                id = "$source|snooze|$scheduledAt|$suffix"
            }
            val event = ReminderEvent(
                id = id,
                kind = kind,
                sourceEventId = source,
                type = ReminderEventType.SNOOZE,
                scheduledAtMillis = scheduledAt,
            )
            snoozeEvent = event
            state.copy(events = cancelled + event)
        }
        cancelAlarm(context, kind, ReminderEventType.AUTO_REPEAT.slot)
        cancelAlarm(context, kind, ReminderEventType.SNOOZE.slot)
        snoozeEvent?.let { scheduleAlarmForEvent(context, it) }
    }

    suspend fun skipToday(context: Context, kind: ReminderKind, sourceEventId: String? = null) {
        cancelNotification(context, kind)
        val now = System.currentTimeMillis()
        val today = formatLocalDate(now)
        ReminderStore.update(context) { state ->
            val events = state.events.map { event ->
                if (event.kind == kind && event.isPending) {
                    event.copy(status = ReminderEventStatus.CANCELLED)
                } else {
                    event
                }
            }
            state.copy(
                events = events,
                skippedDates = state.skippedDates + (kind to today),
            )
        }
        for (slot in 0..2) cancelAlarm(context, kind, slot)
        scheduleNextRegular(context, kind, System.currentTimeMillis())
    }

    private fun isQuietNow(quiet: QuietHours, nowMillis: Long): Boolean {
        if (!quiet.enabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return quiet.contains(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))
    }

    internal suspend fun evaluateTrainingStatus(
        context: Context,
        groupCode: String,
        localDate: String,
    ): TrainingPlanStatus {
        val dao = try {
            VelarisDatabase.getInstance(context).velarisDao()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            Log.e(TAG, "Не удалось открыть локальную БД для проверки плана", e)
            return TrainingPlanStatus(
                state = TrainingPlanState.READ_ERROR,
                errorMessageRu = e.message ?: e.javaClass.simpleName,
            )
        }
        return evaluateTrainingStatus(dao, groupCode, localDate)
    }

    /** Читающая проверка без создания DailyPlan, сессий, завершений или записей прогресса. */
    internal suspend fun evaluateTrainingStatus(
        dao: VelarisDao,
        groupCode: String,
        localDate: String,
    ): TrainingPlanStatus {
        return try {
            val daily = dao.getDailyPlan(localDate, false)
            if (daily != null) {
                val slots = dao.getSlotsForDailyPlan(daily.id).filter { it.groupCode == groupCode }
                if (slots.isEmpty()) {
                    return TrainingPlanStatus(TrainingPlanState.REST_DAY, 0, 0)
                }
                val completedIds = dao.getCompletionsForDate(localDate, false)
                    .map { it.slotId }
                    .toSet()
                return statusFromCounts(slots.size, slots.count { it.id in completedIds })
            }

            // Дневной снимок ещё не создан (например, первый запуск в новые сутки).
            // Используем действующий реальный план и его назначения только на чтение.
            val realPlan = dao.getTrainingPlanById(WorkoutPersistenceRepository.REAL_PLAN_STANDARD_3)
                ?: return TrainingPlanStatus(
                    state = TrainingPlanState.NOT_FORMED,
                    errorMessageRu = "План текущего дня ещё не сформирован",
                )
            val assignments = dao.getAssignmentsForPlan(realPlan.id, realPlan.version)
                .filter { it.groupCode == groupCode }
            if (assignments.isEmpty()) {
                return TrainingPlanStatus(TrainingPlanState.REST_DAY, 0, 0)
            }
            val completedIds = dao.getCompletionsForDate(localDate, false)
                .map { it.slotId }
                .toSet()
            val expectedSlotIds = assignments.map { "real_${localDate}_${it.id}" }
            return statusFromCounts(
                total = assignments.size,
                completed = expectedSlotIds.count { it in completedIds },
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка чтения плана дня $localDate ($groupCode)", e)
            TrainingPlanStatus(
                state = TrainingPlanState.READ_ERROR,
                errorMessageRu = e.message ?: e.javaClass.simpleName,
            )
        }
    }

    private fun statusFromCounts(total: Int, completed: Int): TrainingPlanStatus {
        if (total <= 0) return TrainingPlanStatus(TrainingPlanState.REST_DAY, 0, 0)
        val clamped = completed.coerceIn(0, total)
        val state = when {
            clamped <= 0 -> TrainingPlanState.ASSIGNED
            clamped >= total -> TrainingPlanState.COMPLETED
            else -> TrainingPlanState.PARTIAL
        }
        return TrainingPlanStatus(state = state, total = total, completed = clamped)
    }

    fun postOporaNow(context: Context) {
        if (!notificationsAllowed(context)) return
        ensureChannel(context)
        postReminderNotification(context, ReminderKind.OPORA_READING, partial = false, sourceEventId = null)
    }

    private fun postReminderNotification(
        context: Context,
        kind: ReminderKind,
        partial: Boolean,
        sourceEventId: String?,
    ) {
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val isOpora = kind == ReminderKind.OPORA_READING
        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = if (isOpora) OPEN_OPORA else OPEN_PLAN
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            kind.notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Velaris")
            .setContentText(
                when {
                    isOpora -> "Время для короткой паузы"
                    partial -> "Можно продолжить тренировку"
                    else -> "Время для тренировки"
                }
            )
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .addAction(0, if (isOpora) "Открыть раздел чтения" else "Открыть план", openPending)
            .addAction(
                0,
                "Напомнить позже",
                broadcastAction(context, kind, REMINDER_ACTION_SNOOZE, 0, sourceEventId),
            )
        if (!isOpora) {
            builder.addAction(
                0,
                "Пропустить сегодня",
                broadcastAction(context, kind, REMINDER_ACTION_SKIP, 1, sourceEventId),
            )
        }
        manager.notify(kind.notificationId, builder.build())
    }

    private fun broadcastAction(
        context: Context,
        kind: ReminderKind,
        action: String,
        index: Int,
        sourceEventId: String?,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        kind.notificationId + 100 + index,
        Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_REMINDER_KIND, kind.id)
            if (sourceEventId != null) putExtra(EXTRA_REMINDER_SOURCE_ID, sourceEventId)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            manager.createNotificationChannel(
                NotificationChannel(
                    REMINDER_CHANNEL_ID,
                    "Напоминания Velaris",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                    setShowBadge(false)
                }
            )
        }
    }

    fun cancelNotification(context: Context, kind: ReminderKind) {
        context.getSystemService(NotificationManager::class.java)?.cancel(kind.notificationId)
    }

    private fun eventStillScheduled(
        state: ReminderState,
        event: ReminderEvent,
        cfg: ReminderConfig,
        now: Long,
    ): Boolean {
        if (!cfg.enabled || cfg.daysMask == 0) return false
        if (now - event.scheduledAtMillis > MAX_PENDING_LATENESS_MS) return false
        if (!sourceMatchesConfig(event, cfg)) return false
        val source = parseSource(event.sourceEventId)
        if (source != null && state.skippedDates[event.kind] == source.date) return false
        val skipped = state.skippedDates[event.kind]
        if (skipped != null && skipped == formatLocalDate(now)) return false
        return true
    }

    private fun sourceMatchesConfig(event: ReminderEvent, cfg: ReminderConfig): Boolean {
        val source = parseSource(event.sourceEventId) ?: return true
        if (source.hour != cfg.hour.coerceIn(0, 23) || source.minute != cfg.minute.coerceIn(0, 59)) {
            return false
        }
        val dayIndex = dayIndexForDate(source.date) ?: return false
        return cfg.isDayEnabled(dayIndex)
    }

    private fun buildSourceEventId(kind: ReminderKind, scheduledAtMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = scheduledAtMillis }
        return sourceIdForConfig(
            kind = kind,
            cfg = ReminderConfig(kind, hour = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE)),
            date = formatLocalDate(scheduledAtMillis),
        )
    }

    private fun sourceIdForConfig(kind: ReminderKind, cfg: ReminderConfig, date: String): String =
        "${kind.id}|$date|${"%02d:%02d".format(Locale.US, cfg.hour.coerceIn(0, 23), cfg.minute.coerceIn(0, 59))}"

    private fun parseSource(sourceId: String): SourceSchedule? {
        val parts = sourceId.split("|")
        if (parts.size < 3) return null
        val timeParts = parts[2].split(":")
        if (timeParts.size != 2) return null
        val hour = timeParts[0].toIntOrNull() ?: return null
        val minute = timeParts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return SourceSchedule(date = parts[1], hour = hour, minute = minute)
    }

    private fun dayIndexForDate(date: String): Int? =
        runCatching { LocalDate.parse(date).dayOfWeek.value - 1 }.getOrNull()

    private fun formatLocalDate(nowMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
}
