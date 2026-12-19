package com.example.ui

internal data class Lesson(
    val id: String,
    val title: String,
    val scene: String,
    val insight: String,
    val practice: String,
    val evening: String,
    val support: String,
    val source: LessonSource,
    val example: String
)

internal data class LessonSource(val title: String, val url: String, val firstAid: Boolean = false)

private const val CCI = "https://www.cci.health.wa.gov.au/Resources/Looking-After-Yourself/"
private const val WHO = "https://www.who.int/publications/i/item/"

private fun lessonSource(code: String): LessonSource {
    val number = code.drop(1).toInt()
    fun cci(topic: String, path: String, modules: IntRange): LessonSource {
        require(number in modules)
        return LessonSource("CCI · $topic · модуль $number", CCI + path)
    }
    return when (code.first()) {
        'E' -> cci("Самооценка", "Self-Esteem", 1..9)
        'C' -> cci("Доброта к себе", "Self-Compassion", 1..7)
        'A' -> cci("Уверенное общение", "Assertiveness", 1..10)
        'P' -> cci("Перфекционизм", "Perfectionism", 1..9)
        'W' -> {
            require(number in 1..5)
            LessonSource("ВОЗ · Важные навыки в периоды стресса · часть $number", WHO + "9789240003927")
        }
        'H' -> {
            require(number in 3..4)
            LessonSource("ВОЗ · Первая психологическая помощь · глава $number", WHO + "9789241548205", firstAid = true)
        }
        else -> error("Unknown lesson source: $code")
    }
}

internal val oporaWeekTitles = listOf(
    "Как я говорю с собой", "Когда я собой недоволен", "Рядом с другими",
    "Чего я хочу", "Разговор на равных", "Ошибки и критика",
    "Как быть рядом", "Мои ориентиры"
)

internal const val OPORA_WEEK_LENGTH = 7

internal fun readOporaCourse(lines: Sequence<String>): List<Lesson> {
    val lessons = lines.filter(String::isNotBlank).mapIndexed { index, line ->
        val fields = line.split('\t')
        require(fields.size == 9 && fields.none(String::isBlank))
        require(fields[0] == "opora-${index + 1}")
        Lesson(
            fields[0], fields[1], fields[2], fields[3].replace("\\n", "\n"),
            fields[4], fields[5], fields[6], lessonSource(fields[7]), fields[8]
        )
    }.toList()
    require(lessons.size == oporaWeekTitles.size * OPORA_WEEK_LENGTH)
    return lessons
}
