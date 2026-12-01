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

    @Test fun pocketModeSettingsDialogSwitchesBetweenNormalAndPocketModesAndTogglesVibrations() {
        val autoAdvance = mutableStateOf(true)
        val delaySec = mutableStateOf(12)
        val phaseVib = mutableStateOf(true)
        val transitionVib = mutableStateOf(true)
        val visible = mutableStateOf(true)

        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (visible.value) {
                    com.example.ui.PocketModeSettingsDialog(
                        autoAdvanceEnabled = autoAdvance.value,
                        delaySeconds = delaySec.value,
                        phaseVibrationEnabled = phaseVib.value,
                        transitionVibrationEnabled = transitionVib.value,
                        onToggleAutoAdvance = { autoAdvance.value = it },
                        onSelectDelaySeconds = { delaySec.value = it },
                        onTogglePhaseVibration = { phaseVib.value = it },
                        onToggleTransitionVibration = { transitionVib.value = it },
                        onDismiss = { visible.value = false }
                    )
                }
            }
        }

        compose.onNodeWithTag("pocket_mode_settings_dialog").assertExists()

        // Переключаем в обычный режим (Авто: ВЫКЛ)
        compose.onNodeWithTag("dialog_toggle_pocket_auto_advance").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(false, autoAdvance.value) }

        // Выбираем задержку 15 сек
        compose.onNodeWithTag("btn_auto_advance_delay_15").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(15, delaySec.value) }

        // Отключаем вибрацию при сжатии/разжатии, оставляя вибрацию перед следующим упражнением включённой
        compose.onNodeWithTag("dialog_toggle_phase_vibration").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(false, phaseVib.value)
            assertEquals(true, transitionVib.value)
        }

        // Закрываем карточку настроек
        compose.onNodeWithTag("btn_close_pocket_mode_settings").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(false, visible.value) }
    }
}
