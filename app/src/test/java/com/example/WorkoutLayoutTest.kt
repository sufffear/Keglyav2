package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.ui.ExtraWorkoutsSection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w360dp-h800dp")
class WorkoutLayoutTest {
    @get:Rule val compose = createComposeRule()
    @Test fun largeTextPresetStartsImmediatelyAndRespectsSessionLock() {
        var started = 0
        val locked = mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ExtraWorkoutsSection(locked.value) { started++; locked.value = true }
                }
            }
        }
        // Нажатие на карточку/название открывает настройки, а не запускает тренировку сразу
        compose.onNodeWithTag("extra_workout_101").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(0, started) }
        compose.onNodeWithTag("extra_exercise_settings_dialog").assertExists()
        compose.onNodeWithTag("btn_cancel_extra_reps_editor").performScrollTo().performClick()

        // Нажатие на кнопку Play запускает упражнение сразу
        compose.onNodeWithTag("btn_start_extra_103").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, started) }
        compose.onNodeWithTag("extra_workout_101").performScrollTo().assertIsNotEnabled()
    }

    @Test fun extraWorkoutSettingsDialogSavesCustomCyclesAndStartsImmediatelyWithoutFreeze() {
        var startedSlotIndex = -1
        var startedCycles = -1
        val customCyclesState = mutableStateOf<Map<Int, Int>>(emptyMap())
        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ExtraWorkoutsSection(
                    locked = false,
                    customExtraPresetCycles = customCyclesState.value,
                    onUpdateExtraPresetCycles = { id, cycles ->
                        customCyclesState.value = customCyclesState.value + (id to cycles)
                    },
                    onStart = { template ->
                        startedSlotIndex = template.slotIndex
                        startedCycles = template.calculatedCycles
                    }
                )
            }
        }

        // 1. Открываем настройки по клику на название «Быстрые сокращения» (101)
        compose.onNodeWithTag("extra_workout_101").performScrollTo().performClick()
        compose.onNodeWithTag("extra_exercise_settings_dialog").assertExists()

        // 2. Увеличиваем повторы на +5 (с 90 до 95) и сохраняем
        compose.onNodeWithTag("btn_extra_adjust_reps_+5").performScrollTo().performClick()
        compose.onNodeWithTag("btn_save_extra_repetitions").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(95, customCyclesState.value[101])
            assertEquals(-1, startedSlotIndex)
        }

        // 3. Снова открываем настройки и нажимаем «Запустить упражнение сейчас»
        compose.onNodeWithTag("extra_workout_101").performScrollTo().performClick()
        compose.onNodeWithTag("btn_extra_dialog_start_workout_now").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(101, startedSlotIndex)
            assertEquals(95, startedCycles)
        }
    }

    @Test fun workoutSettingsScreenTogglesAutoAdvanceAndChoosesDelay() {
        val autoAdvance = mutableStateOf(true)
        val delaySec = mutableStateOf(12)

        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                com.example.ui.settings.WorkoutSettingsScreen(
                    autoAdvanceEnabled = autoAdvance.value,
                    delaySeconds = delaySec.value,
                    onAutoAdvanceChange = { autoAdvance.value = it },
                    onDelaySecondsChange = { delaySec.value = it },
                    onBack = {},
                )
            }
        }

        compose.onNodeWithTag("workout_settings_screen").assertExists()

        // Переключаем автоматический переход в ручной режим
        compose.onNodeWithTag("switch_auto_advance_period_workouts").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(false, autoAdvance.value) }

        // Выбираем задержку 15 секунд
        compose.onNodeWithTag("settings_row_auto_advance_delay").performScrollTo().performClick()
        compose.onNodeWithTag("auto_advance_delay_dialog").assertExists()
        compose.onNodeWithTag("btn_auto_advance_delay_15").performClick()
        compose.runOnIdle { assertEquals(15, delaySec.value) }
        compose.onNodeWithTag("auto_advance_delay_dialog").assertDoesNotExist()
    }

    @Test fun extraWorkoutSettingsDialogAllowsEditingSetsRestContractionRelaxationAndRepetitions() {
        val customConfigs = mutableStateOf<Map<Int, com.example.data.ExtraPresetConfig>>(emptyMap())
        val customCycles = mutableStateOf<Map<Int, Int>>(emptyMap())
        var startedTemplate: com.example.data.FreeIntervalTemplateEntity? = null
        var startedSetsCount = 0
        var startedRestMs = 0L

        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ExtraWorkoutsSection(
                    locked = false,
                    customExtraPresetCycles = customCycles.value,
                    customExtraPresetConfigs = customConfigs.value,
                    onUpdateExtraPresetCycles = { id, cycles ->
                        customCycles.value = customCycles.value + (id to cycles)
                    },
                    onUpdateExtraPresetConfig = { config ->
                        customConfigs.value = customConfigs.value + (config.slotIndex to config)
                        customCycles.value = customCycles.value + (config.slotIndex to config.repetitions)
                    },
                    onStart = {},
                    onStartWithSets = { template, setsCount, restBetweenSetsMs ->
                        startedTemplate = template
                        startedSetsCount = setsCount
                        startedRestMs = restBetweenSetsMs
                    }
                )
            }
        }

        // Открываем карточку настроек доп. упражнения 101
        compose.onNodeWithTag("extra_workout_101").performScrollTo().performClick()
        compose.onNodeWithTag("extra_exercise_settings_dialog").assertExists()

        // Изменяем все 5 параметров: подходы (+1 -> 2), отдых между подходами (+5 -> 20с),
        // повторы (+5 -> 95), сжатие (+1 -> 2с), расслабление (+1 -> 2с)
        compose.onNodeWithTag("btn_extra_adjust_sets_+1").performScrollTo().performClick()
        compose.onNodeWithTag("btn_extra_adjust_rest_sets_+5").performScrollTo().performClick()
        compose.onNodeWithTag("btn_extra_adjust_reps_+5").performScrollTo().performClick()
        compose.onNodeWithTag("btn_extra_adjust_contraction_+1").performScrollTo().performClick()
        compose.onNodeWithTag("btn_extra_adjust_relaxation_+1").performScrollTo().performClick()

        // Сохраняем настройки
        compose.onNodeWithTag("btn_save_extra_repetitions").performScrollTo().performClick()
        compose.runOnIdle {
            val saved = customConfigs.value[101]!!
            assertEquals(2, saved.setsCount)
            assertEquals(20, saved.restBetweenSetsSec)
            assertEquals(95, saved.repetitions)
            assertEquals(2, saved.contractionSec)
            assertEquals(2, saved.relaxationSec)
        }

        // Проверяем запуск с новыми параметрами из диалога
        compose.onNodeWithTag("extra_workout_101").performScrollTo().performClick()
        compose.onNodeWithTag("btn_extra_dialog_start_workout_now").performScrollTo().performClick()
        compose.runOnIdle {
            val launched = startedTemplate!!
            assertEquals(2, startedSetsCount)
            assertEquals(20_000L, startedRestMs)
            assertEquals(95, launched.calculatedCycles)
            assertEquals(2, launched.contractionSec)
            assertEquals(2, launched.relaxationSec)
        }
    }

    @Test fun mandatoryExerciseSettingsDialogAllowsEditingAllParametersAndStarting() {
        val sampleSlot = com.example.data.DailySlotEntity(
            id = "slot_2026-11-07_MORNING_1",
            dailyPlanId = "plan_2026-11-07",
            localDate = "2026-11-07",
            assignmentId = "real_v2_morning_fast",
            groupCode = "MORNING",
            sortOrder = 1,
            titleRu = "Быстрые сокращения",
            contractionMs = 1_000L,
            relaxationMs = 1_000L,
            repetitions = 15,
            isLastInGroup = false,
            isDemo = false,
            setsCount = 1,
            restBetweenSetsMs = 15_000L
        )
        val sampleItem = com.example.data.DailySlotWithCompletion(
            slot = sampleSlot,
            completion = null
        )
        var savedC = 0L
        var savedR = 0L
        var savedReps = 0
        var savedSets = 0
        var savedRest = 0L
        var startedNow = false

        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                com.example.ui.MandatoryExerciseSettingsDialog(
                    item = sampleItem,
                    isSessionLocked = false,
                    onDismiss = {},
                    onSave = { cMs, rMs, reps, sets, restMs, _ ->
                        savedC = cMs
                        savedR = rMs
                        savedReps = reps
                        savedSets = sets
                        savedRest = restMs
                    },
                    onStartNow = { cMs, rMs, reps, sets, restMs ->
                        savedC = cMs
                        savedR = rMs
                        savedReps = reps
                        savedSets = sets
                        savedRest = restMs
                        startedNow = true
                    }
                )
            }
        }

        compose.onNodeWithTag("mandatory_exercise_settings_dialog").assertExists()

        // Увеличиваем подходы (+1 -> 2), отдых между подходами (+5 -> 20с),
        // повторы (+5 -> 20), сжатие (+1 -> 2с), расслабление (+1 -> 2с)
        compose.onNodeWithTag("btn_adjust_sets_+1").performScrollTo().performClick()
        compose.onNodeWithTag("btn_adjust_rest_sets_+5").performScrollTo().performClick()
        compose.onNodeWithTag("btn_adjust_reps_+5").performScrollTo().performClick()
        compose.onNodeWithTag("btn_adjust_contraction_+1").performScrollTo().performClick()
        compose.onNodeWithTag("btn_adjust_relaxation_+1").performScrollTo().performClick()

        compose.onNodeWithTag("btn_dialog_start_workout_now").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(true, startedNow)
            assertEquals(2_000L, savedC)
            assertEquals(2_000L, savedR)
            assertEquals(20, savedReps)
            assertEquals(2, savedSets)
            assertEquals(20_000L, savedRest)
        }
    }

    @Test fun mandatoryExerciseSettingsRulerScrubUpdatesContractionValue() {
        val sampleSlot = com.example.data.DailySlotEntity(
            id = "slot_2026-12-22_MORNING_2",
            dailyPlanId = "plan_2026-12-22",
            localDate = "2026-12-22",
            assignmentId = "morning_strength",
            groupCode = "MORNING",
            sortOrder = 2,
            titleRu = "Силовой контроль",
            contractionMs = 5_000L,
            relaxationMs = 5_000L,
            repetitions = 10,
            isLastInGroup = false,
            isDemo = false,
            setsCount = 1,
            restBetweenSetsMs = 15_000L
        )
        var savedC = 0L
        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                com.example.ui.MandatoryExerciseSettingsDialog(
                    item = com.example.data.DailySlotWithCompletion(slot = sampleSlot, completion = null),
                    isSessionLocked = false,
                    onDismiss = {},
                    onSave = { cMs, _, _, _, _, _ -> savedC = cMs },
                    onStartNow = { cMs, _, _, _, _ -> savedC = cMs }
                )
            }
        }
        compose.onNodeWithTag("input_mandatory_contraction_ruler")
            .performScrollTo()
            .performTouchInput {
                swipeLeft(startX = width * 0.75f, endX = width * 0.25f)
            }
        compose.onNodeWithTag("btn_dialog_start_workout_now").performScrollTo().performClick()
        compose.runOnIdle {
            org.junit.Assert.assertTrue("Expected contraction > 5000ms after dragging ruler left, got $savedC", savedC > 5_000L)
        }
    }
}


