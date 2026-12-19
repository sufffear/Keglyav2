package com.example.domain

/** Профиль вибрации тренировки. */
enum class VibrationProfile(val id: String, val titleRu: String) {
    SOFT("soft", "Мягкая"),
    STANDARD("standard", "Стандартная"),
    STRONG("strong", "Выраженная"),
    CUSTOM("custom", "Индивидуальная");

    companion object {
        fun fromId(id: String?): VibrationProfile =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

/** Независимо управляемые события вибрации. */
enum class VibrationEvent(
    val id: String,
    val titleRu: String,
    val signal: SignalType,
) {
    PREPARATION("preparation", "Подготовка", SignalType.PREP_TICK),
    CONTRACTION("contraction", "Сжатие", SignalType.CONTRACTION),
    RELAXATION("relaxation", "Расслабление", SignalType.RELAXATION),
    TRANSITION("transition", "Переход между упражнениями", SignalType.SET_COMPLETED),
    COMPLETION("completion", "Завершение тренировки", SignalType.GROUP_COMPLETED);

    companion object {
        fun forSignal(signal: SignalType): VibrationEvent? = when (signal) {
            SignalType.PREP_TICK -> PREPARATION
            SignalType.CONTRACTION, SignalType.PAUSED -> CONTRACTION
            SignalType.RELAXATION -> RELAXATION
            SignalType.SET_COMPLETED -> TRANSITION
            SignalType.GROUP_COMPLETED -> COMPLETION
            SignalType.METRONOME_TICK -> null
        }

        fun fromId(id: String?): VibrationEvent? = entries.firstOrNull { it.id == id }
    }
}

/** Независимо управляемые звуковые события тренировки. */
enum class SoundCueEvent(val id: String, val titleRu: String) {
    PREPARATION("preparation", "Подготовка к тренировке"),
    CONTRACTION_START("contraction_start", "Начало сжатия"),
    RELAXATION_START("relaxation_start", "Начало расслабления"),
    MIDPOINT("midpoint", "Середина упражнения"),
    LAST_REPETITION("last_repetition", "Последнее повторение"),
    COMPLETION("completion", "Завершение тренировки"),
}
