package com.example.data

data class ExtraPresetConfig(
    val slotIndex: Int,
    val contractionSec: Int,
    val relaxationSec: Int,
    val repetitions: Int,
    val setsCount: Int = 1,
    val restBetweenSetsSec: Int = 15
)

object ExtraWorkoutPresets {
    val all = listOf(
        FreeIntervalTemplateEntity(101, "Быстрые сокращения", 3, 0, 1, 1, true),
        FreeIntervalTemplateEntity(102, "Силовые сокращения", 5, 0, 10, 5, true),
        FreeIntervalTemplateEntity(103, "Длительные удержания", 5, 50, 25, 10, true)
    )

    fun maxCyclesFor(contractionSec: Int, relaxationSec: Int): Int {
        val cycleSec = (contractionSec.coerceIn(1, 120) + relaxationSec.coerceIn(1, 120)).coerceAtLeast(1)
        return (5400 / cycleSec).coerceIn(1, 300)
    }

    fun maxCyclesFor(template: FreeIntervalTemplateEntity): Int {
        return maxCyclesFor(template.contractionSec, template.relaxationSec)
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

    fun withConfig(
        template: FreeIntervalTemplateEntity,
        contractionSec: Int,
        relaxationSec: Int,
        repetitions: Int
    ): FreeIntervalTemplateEntity {
        val clampedC = contractionSec.coerceIn(1, 120)
        val clampedR = relaxationSec.coerceIn(1, 120)
        val maxCycles = maxCyclesFor(clampedC, clampedR)
        val clampedReps = repetitions.coerceIn(1, maxCycles)
        val totalSec = clampedReps * (clampedC + clampedR)
        return template.copy(
            contractionSec = clampedC,
            relaxationSec = clampedR,
            targetDurationMinutes = totalSec / 60,
            targetDurationSeconds = totalSec % 60,
            isConfigured = true
        )
    }

    fun resolveAll(customCycles: Map<Int, Int> = emptyMap()): List<FreeIntervalTemplateEntity> {
        if (customCycles.isEmpty()) return all
        return all.map { preset ->
            val customReps = customCycles[preset.slotIndex]
            if (customReps != null) withRepetitions(preset, customReps) else preset
        }
    }

    fun resolveAllWithConfigs(
        customCycles: Map<Int, Int> = emptyMap(),
        customConfigs: Map<Int, ExtraPresetConfig> = emptyMap()
    ): List<FreeIntervalTemplateEntity> {
        if (customCycles.isEmpty() && customConfigs.isEmpty()) return all
        return all.map { preset ->
            val cfg = customConfigs[preset.slotIndex]
            if (cfg != null) {
                withConfig(preset, cfg.contractionSec, cfg.relaxationSec, cfg.repetitions)
            } else {
                val customReps = customCycles[preset.slotIndex]
                if (customReps != null) withRepetitions(preset, customReps) else preset
            }
        }
    }

    fun resolveConfigFor(
        slotIndex: Int,
        customCycles: Map<Int, Int> = emptyMap(),
        customConfigs: Map<Int, ExtraPresetConfig> = emptyMap()
    ): ExtraPresetConfig {
        val preset = all.firstOrNull { it.slotIndex == slotIndex } ?: all.first()
        val existing = customConfigs[slotIndex]
        if (existing != null) return existing
        val customReps = customCycles[slotIndex]
        val resolvedTemplate = if (customReps != null) withRepetitions(preset, customReps) else preset
        return ExtraPresetConfig(
            slotIndex = resolvedTemplate.slotIndex,
            contractionSec = resolvedTemplate.contractionSec,
            relaxationSec = resolvedTemplate.relaxationSec,
            repetitions = resolvedTemplate.calculatedCycles,
            setsCount = 1,
            restBetweenSetsSec = 15
        )
    }
}


