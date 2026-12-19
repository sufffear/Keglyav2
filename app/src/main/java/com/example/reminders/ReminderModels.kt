package com.example.reminders

import com.example.domain.PlanGroup

/** Недельная маска: понедельник — бит 0, воскресенье — бит 6. */
internal const val ALL_DAYS_MASK = 0b1111111
internal val DAY_LABELS_RU = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

internal enum class ReminderKind(
    val id: String,
    val titleRu: String,
    val defaultHour: Int,
    val defaultMinute: Int,
    val notificationId: Int,
) {
    TRAINING_MORNING("morning", "Утренняя тренировка", 8, 0, 1902),
    TRAINING_NOON("noon", "Дневная тренировка", 14, 0, 1903),
    TRAINING_EVENING("evening", "Вечерняя тренировка", 20, 0, 1904),
    OPORA_READING("opora", "Ежедневное чтение «Опора»", 20, 0, 1901);

    val isTraining: Boolean get() = this != OPORA_READING

    val planGroupCode: String?
        get() = when (this) {
            TRAINING_MORNING -> PlanGroup.MORNING.code
            TRAINING_NOON -> PlanGroup.NOON.code
            TRAINING_EVENING -> PlanGroup.EVENING.code
            OPORA_READING -> null
        }

    companion object {
        fun fromId(id: String?): ReminderKind? = entries.firstOrNull { it.id == id }
    }
}

internal data class ReminderConfig(
    val kind: ReminderKind,
    val enabled: Boolean = false,
    val hour: Int = kind.defaultHour,
    val minute: Int = kind.defaultMinute,
    val daysMask: Int = ALL_DAYS_MASK,
    val repeatMinutes: Int = 0,
) {
    fun isDayEnabled(dayIndex: Int): Boolean = (daysMask and (1 shl dayIndex)) != 0

    fun timeLabel(): String = "%02d:%02d".format(hour, minute)

    fun daysLabel(): String = when (daysMask and ALL_DAYS_MASK) {
        0 -> "Дни не выбраны"
        ALL_DAYS_MASK -> "Ежедневно"
        0b0011111 -> "Пн–Пт"
        0b1100000 -> "Сб, Вс"
        else -> DAY_LABELS_RU.mapIndexedNotNull { index, label ->
            label.takeIf { isDayEnabled(index) }
        }.joinToString(", ")
    }

    fun repeatLabel(): String = when (repeatMinutes) {
        15, 30, 60 -> " · повтор через $repeatMinutes мин"
        else -> ""
    }

    fun summaryRu(): String =
        if (!enabled) "Выключено" else "${timeLabel()} · ${daysLabel()}${repeatLabel()}"
}

internal data class QuietHours(
    val enabled: Boolean = false,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 8,
    val endMinute: Int = 0,
) {
    fun startLabel(): String = "%02d:%02d".format(startHour, startMinute)
    fun endLabel(): String = "%02d:%02d".format(endHour, endMinute)

    fun contains(minuteOfDay: Int): Boolean {
        if (!enabled) return false
        val start = startHour.coerceIn(0, 23) * 60 + startMinute.coerceIn(0, 59)
        val end = endHour.coerceIn(0, 23) * 60 + endMinute.coerceIn(0, 59)
        if (start == end) return false
        return if (start < end) {
            minuteOfDay in start until end
        } else {
            minuteOfDay >= start || minuteOfDay < end
        }
    }
}

internal data class ReminderState(
    val configs: Map<ReminderKind, ReminderConfig>,
    val quiet: QuietHours = QuietHours(),
    val skippedDates: Map<ReminderKind, String> = emptyMap(),
    val lastDelivered: Map<ReminderKind, String> = emptyMap(),
) {
    fun config(kind: ReminderKind): ReminderConfig =
        configs[kind] ?: ReminderConfig(kind)

    fun withConfig(config: ReminderConfig): ReminderState =
        copy(configs = configs + (config.kind to config))

    companion object {
        fun defaults(): ReminderState = ReminderState(
            configs = ReminderKind.entries.associateWith { ReminderConfig(it) }
        )
    }
}
