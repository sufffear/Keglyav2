package com.example.ui

import com.example.data.DailySlotEntity
import java.util.Locale

internal fun formatSecondsMinSec(totalSec: Int): String {
    val clamped = totalSec.coerceAtLeast(0)
    val min = clamped / 60
    val sec = clamped % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

internal fun formatHoldDurationCompactRu(holdSeconds: Int): String {
    if (holdSeconds <= 0) return "0 с"
    val min = holdSeconds / 60
    val sec = holdSeconds % 60
    return when {
        min == 0 -> "${sec} с"
        sec == 0 -> "${min} мин"
        else -> "${min}м ${sec}с"
    }
}

internal fun formatDurationCompact(ms: Long): String {
    val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}

internal fun resolveWorkoutSubtitleRu(slot: DailySlotEntity): String {
    val cSec = (slot.contractionMs / 1000L).toInt()
    return when {
        cSec <= 2 && slot.repetitions >= 50 -> "Тренировка быстрых мышц · Быстрые сжимания"
        cSec in 8..15 -> "Медленная тренировка · Контроль тонуса"
        cSec >= 20 -> "Очень медленные сжимания · Глубокое удержание"
        else -> "Интервальная сессия по расписанию"
    }
}

internal fun dayOfWeekShortLabelRu(isoDay: Int): String = when (isoDay) {
    1 -> "Пн"
    2 -> "Вт"
    3 -> "Ср"
    4 -> "Чт"
    5 -> "Пт"
    6 -> "Сб"
    7 -> "Вс"
    else -> ""
}

internal fun monthGenitiveShortRu(month: Int): String = when (month) {
    1 -> "янв."
    2 -> "февр."
    3 -> "мар."
    4 -> "апр."
    5 -> "мая"
    6 -> "июн."
    7 -> "июл."
    8 -> "авг."
    9 -> "сент."
    10 -> "окт."
    11 -> "нояб."
    12 -> "дек."
    else -> ""
}

internal fun monthFullTitleRu(month: Int, year: Int): String {
    val name = when (month) {
        1 -> "Январь"
        2 -> "Февраль"
        3 -> "Март"
        4 -> "Апрель"
        5 -> "Май"
        6 -> "Июнь"
        7 -> "Июль"
        8 -> "Август"
        9 -> "Сентябрь"
        10 -> "Октябрь"
        11 -> "Ноябрь"
        12 -> "Декабрь"
        else -> ""
    }
    return "$name $year"
}
