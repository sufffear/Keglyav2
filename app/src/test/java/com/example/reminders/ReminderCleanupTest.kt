package com.example.reminders

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReminderCleanupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dayMs = 24L * 60L * 60L * 1000L

    @Before fun setup() {
        context.getSharedPreferences(ReminderStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun pruneKeepsPendingLinksLatestDeliveredAndRecentTerminalEvents() {
        val now = 1_800_000_000_000L
        val old = now - 30 * dayMs
        val recent = now - dayMs
        val pendingPrimary = ReminderEvent(
            id = "srcA|primary", kind = ReminderKind.OPORA_READING, sourceEventId = "srcA",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = now + 60_000L,
        )
        val pendingRepeat = ReminderEvent(
            id = "srcA|repeat", kind = ReminderKind.OPORA_READING, sourceEventId = "srcA",
            type = ReminderEventType.AUTO_REPEAT, scheduledAtMillis = now + 300_000L,
        )
        val pendingSnooze = ReminderEvent(
            id = "srcA|snooze|1", kind = ReminderKind.OPORA_READING, sourceEventId = "srcA",
            type = ReminderEventType.SNOOZE, scheduledAtMillis = now + 900_000L,
        )
        val oldCompletedLinkedToPending = ReminderEvent(
            id = "old-linked", kind = ReminderKind.OPORA_READING, sourceEventId = "srcA",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = old, status = ReminderEventStatus.COMPLETED,
        )
        val oldStaleCompleted = ReminderEvent(
            id = "old-stale", kind = ReminderKind.OPORA_READING, sourceEventId = "srcOld",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = old, status = ReminderEventStatus.COMPLETED,
        )
        val oldStaleCancelled = ReminderEvent(
            id = "old-cancelled", kind = ReminderKind.TRAINING_MORNING, sourceEventId = "srcOld2",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = old - dayMs, status = ReminderEventStatus.CANCELLED,
        )
        val recentCompleted = ReminderEvent(
            id = "recent-completed", kind = ReminderKind.TRAINING_NOON, sourceEventId = "srcRecent",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = recent, status = ReminderEventStatus.COMPLETED,
        )
        val latestOldCompleted = ReminderEvent(
            id = "latest-completed", kind = ReminderKind.TRAINING_EVENING,
            sourceEventId = "srcLatest", type = ReminderEventType.PRIMARY,
            scheduledAtMillis = old - 2 * dayMs, status = ReminderEventStatus.COMPLETED,
        )
        val oldPending = ReminderEvent(
            id = "old-pending", kind = ReminderKind.TRAINING_MORNING, sourceEventId = "srcPending",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = old,
        )
        val deliveredOld = ReminderEvent(
            id = "delivered-old", kind = ReminderKind.TRAINING_MORNING, sourceEventId = "srcDelivered",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = old - dayMs, status = ReminderEventStatus.COMPLETED,
        )
        val state = ReminderState.defaults().copy(
            lastDelivered = mapOf(ReminderKind.TRAINING_MORNING to "delivered-old"),
            events = listOf(
                pendingPrimary, pendingRepeat, pendingSnooze, oldCompletedLinkedToPending,
                oldStaleCompleted, oldStaleCancelled, recentCompleted, latestOldCompleted, oldPending, deliveredOld,
            ),
        )
        val pruned = ReminderStore.pruneStaleEvents(state, now)
        val ids = pruned.events.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf(
            "srcA|primary", "srcA|repeat", "srcA|snooze|1", "old-linked", "recent-completed",
            "latest-completed", "old-pending", "delivered-old",
        )))
        assertFalse("Устаревшее завершённое событие без связей удаляется", "old-stale" in ids)
        assertFalse("Устаревшее отменённое событие удаляется", "old-cancelled" in ids)
        assertEquals("Все PENDING-события сохраняются", 4, pruned.events.count { it.isPending })
    }

    @Test fun longPeriodAccumulationIsBoundByAtomicUpdate() {
        val now = System.currentTimeMillis()
        val events = mutableListOf<ReminderEvent>()
        // 365 дней по 4 события: завершённые, отменённые и повторы; плюс активные.
        for (day in 0 until 365) {
            val at = now - day * dayMs
            ReminderKind.entries.forEachIndexed { index, kind ->
                val src = "${kind.id}|2026-01-01|08:00"
                events += ReminderEvent(
                    id = "$src|primary|$day", kind = kind, sourceEventId = src,
                    type = ReminderEventType.PRIMARY, scheduledAtMillis = at,
                    status = if (index % 2 == 0) ReminderEventStatus.COMPLETED else ReminderEventStatus.CANCELLED,
                )
            }
        }
        val active = ReminderEvent(
            id = "active-primary", kind = ReminderKind.OPORA_READING, sourceEventId = "srcActive",
            type = ReminderEventType.PRIMARY, scheduledAtMillis = now + dayMs,
        )
        val linkedTerminal = ReminderEvent(
            id = "linked-old", kind = ReminderKind.OPORA_READING, sourceEventId = "srcActive",
            type = ReminderEventType.SNOOZE, scheduledAtMillis = now - 100 * dayMs,
            status = ReminderEventStatus.COMPLETED,
        )
        ReminderStore.save(context, ReminderState.defaults().copy(events = events + active + linkedTerminal))
        assertEquals(1462, ReminderStore.load(context).events.size)

        val updated = ReminderStore.update(context) { it }
        assertTrue("Накопление событий ограничивается очисткой", updated.events.size < 20)
        assertTrue(updated.events.any { it.id == "active-primary" && it.isPending })
        assertTrue("Связь активного события с завершённым сохраняется", updated.events.any { it.id == "linked-old" })
        assertEquals(updated.events.size, ReminderStore.load(context).events.size)
    }
}
