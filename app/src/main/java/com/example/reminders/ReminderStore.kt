package com.example.reminders

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.KEY_EVENING_REMINDER
import com.example.ui.OPORA_PREFS_NAME
import org.json.JSONArray
import org.json.JSONObject

internal object ReminderStore {
    internal const val PREFS_NAME = "velaris_reminders"
    internal const val KEY_STATE = "state_v1"
    private const val KEY_MIGRATED = "legacy_opora_migrated_v1"

    private val lock = Any()

    fun load(context: Context): ReminderState = synchronized(lock) {
        loadUnlocked(context)
    }

    fun save(context: Context, state: ReminderState) {
        synchronized(lock) {
            write(context, state)
        }
    }

    /**
     * Атомарное чтение-изменение-запись. UI и BroadcastReceiver не перезаписывают
     * изменения друг друга (например, отметку доставки или отложенное событие).
     */
    fun update(context: Context, transform: (ReminderState) -> ReminderState): ReminderState =
        synchronized(lock) {
            val current = loadUnlocked(context)
            val updated = transform(current)
            write(context, updated)
            updated
        }

    private fun loadUnlocked(context: Context): ReminderState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_MIGRATED, false)) {
            return migrateLegacy(context, prefs)
        }
        val raw = prefs.getString(KEY_STATE, null) ?: return ReminderState.defaults()
        return runCatching { decode(raw) }.getOrElse { ReminderState.defaults() }
    }

    private fun migrateLegacy(context: Context, prefs: SharedPreferences): ReminderState {
        val legacy = context.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyEnabled = legacy.getBoolean(KEY_EVENING_REMINDER, false)
        val base = ReminderState.defaults()
        val migrated = if (legacyEnabled) {
            base.withConfig(
                ReminderConfig(
                    kind = ReminderKind.OPORA_READING,
                    enabled = true,
                    hour = 20,
                    minute = 0,
                    daysMask = ALL_DAYS_MASK,
                    repeatMinutes = 0,
                )
            )
        } else {
            base
        }
        writePrefs(prefs, migrated)
        return migrated
    }

    private fun write(context: Context, state: ReminderState) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        writePrefs(prefs, state)
    }

    private fun writePrefs(prefs: SharedPreferences, state: ReminderState) {
        // commit(), а не apply(): состояние будильников должно быть на диске до перезагрузки.
        prefs.edit()
            .putString(KEY_STATE, encode(state))
            .putBoolean(KEY_MIGRATED, true)
            .commit()
    }

    private fun encode(state: ReminderState): String {
        val root = JSONObject()
        root.put("quiet_enabled", state.quiet.enabled)
        root.put("quiet_start_h", state.quiet.startHour)
        root.put("quiet_start_m", state.quiet.startMinute)
        root.put("quiet_end_h", state.quiet.endHour)
        root.put("quiet_end_m", state.quiet.endMinute)
        val arr = JSONArray()
        ReminderKind.entries.forEach { kind ->
            val cfg = state.config(kind)
            arr.put(
                JSONObject()
                    .put("kind", kind.id)
                    .put("enabled", cfg.enabled)
                    .put("hour", cfg.hour.coerceIn(0, 23))
                    .put("minute", cfg.minute.coerceIn(0, 59))
                    .put("days", cfg.daysMask and ALL_DAYS_MASK)
                    .put("repeat", listOf(0, 15, 30, 60).firstOrNull { it == cfg.repeatMinutes } ?: 0)
            )
        }
        root.put("reminders", arr)
        val skipped = JSONObject()
        state.skippedDates.forEach { (kind, date) -> skipped.put(kind.id, date) }
        root.put("skipped", skipped)
        val delivered = JSONObject()
        state.lastDelivered.forEach { (kind, key) -> delivered.put(kind.id, key) }
        root.put("delivered", delivered)
        val events = JSONArray()
        state.events.forEach { event ->
            events.put(
                JSONObject()
                    .put("id", event.id)
                    .put("kind", event.kind.id)
                    .put("source", event.sourceEventId)
                    .put("type", event.type.id)
                    .put("at", event.scheduledAtMillis)
                    .put("status", event.status.id)
            )
        }
        root.put("events", events)
        return root.toString()
    }

    private fun decode(raw: String): ReminderState {
        val root = JSONObject(raw)
        val quiet = QuietHours(
            enabled = root.optBoolean("quiet_enabled", false),
            startHour = root.optInt("quiet_start_h", 22).coerceIn(0, 23),
            startMinute = root.optInt("quiet_start_m", 0).coerceIn(0, 59),
            endHour = root.optInt("quiet_end_h", 8).coerceIn(0, 23),
            endMinute = root.optInt("quiet_end_m", 0).coerceIn(0, 59),
        )
        val configs = ReminderState.defaults().configs.toMutableMap()
        val arr = root.optJSONArray("reminders")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val kind = ReminderKind.fromId(obj.optString("kind")) ?: continue
                val defaults = ReminderConfig(kind)
                configs[kind] = defaults.copy(
                    enabled = obj.optBoolean("enabled", defaults.enabled),
                    hour = obj.optInt("hour", defaults.hour).coerceIn(0, 23),
                    minute = obj.optInt("minute", defaults.minute).coerceIn(0, 59),
                    daysMask = obj.optInt("days", defaults.daysMask) and ALL_DAYS_MASK,
                    repeatMinutes = obj.optInt("repeat", 0).let { r ->
                        listOf(0, 15, 30, 60).firstOrNull { it == r } ?: 0
                    },
                )
            }
        }
        val skipped = mutableMapOf<ReminderKind, String>()
        val skipObj = root.optJSONObject("skipped")
        if (skipObj != null) {
            val keys = skipObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val kind = ReminderKind.fromId(key) ?: continue
                skipped[kind] = skipObj.optString(key)
            }
        }
        val delivered = mutableMapOf<ReminderKind, String>()
        val deliveredObj = root.optJSONObject("delivered")
        if (deliveredObj != null) {
            val keys = deliveredObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val kind = ReminderKind.fromId(key) ?: continue
                delivered[kind] = deliveredObj.optString(key)
            }
        }
        val events = mutableListOf<ReminderEvent>()
        val eventsArr = root.optJSONArray("events")
        if (eventsArr != null) {
            for (i in 0 until eventsArr.length()) {
                val obj = eventsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val kind = ReminderKind.fromId(obj.optString("kind")) ?: continue
                val type = ReminderEventType.fromId(obj.optString("type")) ?: continue
                val status = ReminderEventStatus.fromId(obj.optString("status"))
                    ?: ReminderEventStatus.PENDING
                val source = obj.optString("source").ifBlank { id }
                if (id.isBlank()) continue
                events.add(
                    ReminderEvent(
                        id = id,
                        kind = kind,
                        sourceEventId = source,
                        type = type,
                        scheduledAtMillis = obj.optLong("at", 0L),
                        status = status,
                    )
                )
            }
        }
        return ReminderState(
            configs = configs,
            quiet = quiet,
            skippedDates = skipped,
            lastDelivered = delivered,
            events = events.distinctBy { it.id },
        )
    }
}
