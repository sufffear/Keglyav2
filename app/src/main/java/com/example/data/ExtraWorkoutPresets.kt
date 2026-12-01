package com.example.data

object ExtraWorkoutPresets {
    val all = listOf(
        FreeIntervalTemplateEntity(101, "Быстрые сокращения", 3, 0, 1, 1, true),
        FreeIntervalTemplateEntity(102, "Силовые сокращения", 5, 0, 10, 5, true),
        FreeIntervalTemplateEntity(103, "Длительные удержания", 5, 50, 25, 10, true)
    )

    fun maxCyclesFor(template: FreeIntervalTemplateEntity): Int {
        val cycleSec = template.cycleSec.coerceAtLeast(1)
        return (5400 / cycleSec).coerceAtMost(300).coerceAtLeast(1)
    }

    fun withRepetitions(template: FreeIntervalTemplateEntity, repetitions: Int): FreeIntervalTemplateEntity {
        val maxCycles = maxCyclesFor(template)
        val clampedReps = repetitions.coerceIn(1, maxCycles)
        val totalSec = clampedReps * template.cycleSec.coerceAtLeast(1)
        return template.copy(
            targetDurationMinutes = totalSec / 60,
            targetDurationSeconds = totalSec % 60
        )
    }

    fun resolveAll(customCycles: Map<Int, Int> = emptyMap()): List<FreeIntervalTemplateEntity> {
        if (customCycles.isEmpty()) return all
        return all.map { preset ->
            val customReps = customCycles[preset.slotIndex]
            if (customReps != null) withRepetitions(preset, customReps) else preset
        }
    }
}

