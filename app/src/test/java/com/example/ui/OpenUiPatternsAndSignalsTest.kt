package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import com.example.data.AudioHardwareStatus
import com.example.data.BenchSignalSettings
import com.example.data.isSoundCueEnabled
import com.example.data.isVibrationEventEnabled
import com.example.data.withSoundCue
import com.example.data.withVibrationEvent
import com.example.data.WeeklyOverviewState
import com.example.domain.DemoProtocolConfig
import com.example.domain.MuscleBalanceAndMasteryState
import com.example.domain.MuscleBalanceEvaluator
import com.example.domain.PhaseEngineSnapshot
import com.example.domain.PhaseType
import com.example.domain.RunStatus
import com.example.domain.SoundCueEvent
import com.example.domain.VibrationEvent
import com.example.domain.WorkoutDifficulty
import com.example.ui.theme.VelarisTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w360dp-h800dp")
class OpenUiPatternsAndSignalsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun sampleSnapshot(status: RunStatus = RunStatus.RUNNING): PhaseEngineSnapshot =
        PhaseEngineSnapshot(
            status = status,
            protocol = DemoProtocolConfig(
                id = "test_proto",
                titleRu = "Утренняя база",
                contractionMs = 5_000L,
                relaxationMs = 5_000L,
                repetitions = 6
            ),
            currentPhase = PhaseType.CONTRACTION,
            currentRepetition = 1,
            totalRepetitions = 6,
            phaseRemainingMs = 4_000L,
            remainingActiveMs = 54_000L,
            runId = "run_test_signals"
        )

    @Test
    fun activeWorkoutQuickTogglesAndSheetUpdateSoundAndVibrationDetails() {
        var latestSettings = BenchSignalSettings(
            soundEnabled = true,
            metronomeEnabled = true,
            vibrationMasterEnabled = true
        )

        compose.setContent {
            VelarisTheme {
                var settings by remember { mutableStateOf(latestSettings) }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    VelarisActiveWorkoutScreen(
                        snapshot = sampleSnapshot(RunStatus.RUNNING),
                        hardwareStatus = AudioHardwareStatus(
                            isHeadphonesConnected = true,
                            isSilentOrVibrateRinger = false,
                            outputRouteLabelRu = "Наушники",
                            ringerModeLabelRu = "Обычный"
                        ),
                        soundEnabled = settings.soundEnabled,
                        onSoundChange = {
                            settings = settings.copy(soundEnabled = it)
                            latestSettings = settings
                        },
                        settings = settings,
                        onMetronomeChange = {
                            settings = settings.copy(metronomeEnabled = it)
                            latestSettings = settings
                        },
                        onSoundCueChange = { cue, enabled ->
                            settings = settings.withSoundCue(cue, enabled)
                            latestSettings = settings
                        },
                        onVibrationMasterChange = {
                            settings = settings.copy(vibrationMasterEnabled = it)
                            latestSettings = settings
                        },
                        onVibrationEventChange = { event, enabled ->
                            settings = settings.withVibrationEvent(event, enabled)
                            latestSettings = settings
                        },
                        lastCompletedDifficulty = null,
                        onStart = {},
                        onPause = {},
                        onResume = {},
                        onRequestStop = {},
                        onReset = {},
                        onRateDifficulty = {},
                        onNavigateToPlan = {},
                        onNavigateToReader = {}
                    )
                }
            }
        }

        // Убраны лишние баннеры с активного экрана
        compose.onNodeWithTag("compact_audio_status_chip").assertDoesNotExist()
        compose.onNodeWithTag("active_session_signal_bar").assertExists()

        // Быстрое переключение звука и вибрации
        compose.onNodeWithTag("btn_active_toggle_sound").performClick()
        compose.runOnIdle { assertFalse(latestSettings.soundEnabled) }
        compose.onNodeWithTag("btn_active_toggle_sound").performClick()
        compose.runOnIdle { assertTrue(latestSettings.soundEnabled) }

        compose.onNodeWithTag("btn_active_toggle_vibration").performClick()
        compose.runOnIdle { assertFalse(latestSettings.vibrationMasterEnabled) }
        compose.onNodeWithTag("btn_active_toggle_vibration").performClick()
        compose.runOnIdle { assertTrue(latestSettings.vibrationMasterEnabled) }

        // Открываем детали: отключаем метроном и сигнал сжатия
        compose.onNodeWithTag("btn_active_signal_details").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("active_workout_signals_sheet").assertExists()

        compose.onNodeWithTag("active_switch_metronome").performScrollTo().performClick()
        compose.onNodeWithTag("active_switch_sound_cue_contraction_start").performScrollTo().performClick()
        compose.runOnIdle {
            assertFalse(latestSettings.metronomeEnabled)
            assertFalse(latestSettings.isSoundCueEnabled(SoundCueEvent.CONTRACTION_START))
        }

        // Переключаемся на вкладку «Вибрация» и отключаем расслабление
        compose.onNodeWithTag("signals_tab_vibration").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("active_switch_vibration_event_relaxation").performScrollTo().performClick()
        compose.runOnIdle {
            assertFalse(latestSettings.isVibrationEventEnabled(VibrationEvent.RELAXATION))
        }
    }

    @Test
    fun completionExertionScrubberSupportsTapToggleAndDrag() {
        var latestDifficulty: WorkoutDifficulty? = null

        compose.setContent {
            VelarisTheme {
                var selected by remember { mutableStateOf<WorkoutDifficulty?>(null) }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    VelarisActiveWorkoutScreen(
                        snapshot = sampleSnapshot(RunStatus.COMPLETED),
                        hardwareStatus = AudioHardwareStatus(
                            isHeadphonesConnected = true,
                            isSilentOrVibrateRinger = false,
                            outputRouteLabelRu = "Наушники",
                            ringerModeLabelRu = "Обычный"
                        ),
                        soundEnabled = true,
                        onSoundChange = {},
                        lastCompletedDifficulty = selected,
                        onStart = {},
                        onPause = {},
                        onResume = {},
                        onRequestStop = {},
                        onReset = {},
                        onRateDifficulty = {
                            selected = it
                            latestDifficulty = it
                        },
                        onNavigateToPlan = {},
                        onNavigateToReader = {}
                    )
                }
            }
        }

        compose.onNodeWithTag("exertion_scrubber").performScrollTo().assertExists()
        compose.onNodeWithTag("difficulty_btn_easy").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(WorkoutDifficulty.EASY, latestDifficulty) }
        compose.onNodeWithTag("difficulty_saved_feedback_badge").assertExists()

        // Повторное нажатие снимает оценку
        compose.onNodeWithTag("difficulty_btn_easy").performScrollTo().performClick()
        compose.runOnIdle { assertNull(latestDifficulty) }

        // Перетаскивание вправо фиксирует «Тяжело»
        compose.onNodeWithTag("exertion_scrubber_track")
            .performScrollTo()
            .performTouchInput {
                swipeRight(startX = width * 0.1f, endX = width * 0.92f)
            }
        compose.runOnIdle { assertEquals(WorkoutDifficulty.HARD, latestDifficulty) }
    }

    @Test
    fun achievementsCarouselSwitchesMarksWithButtonsAndResetsOnFilterChange() {
        val state: MuscleBalanceAndMasteryState = MuscleBalanceEvaluator.evaluate(
            dailySlots = emptyList(),
            weeklyOverview = WeeklyOverviewState(),
            completedRuns = emptyList(),
            completions = emptyList(),
            freeTemplates = emptyList(),
            customPrograms = emptyList()
        )

        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    VelarisProgressAndMasteryScreen(
                        state = state,
                        isSessionLocked = false,
                        currentStreakDays = 0,
                        onStartRecommendedPreset = {},
                        onOpenWorkoutPlan = {},
                        onPlaySampleTone = {}
                    )
                }
            }
        }

        compose.onNodeWithTag("achievements_carousel_pager").performScrollTo().assertExists()
        compose.onNodeWithTag("ach_carousel_prev").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ach_carousel_next").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("1 / 6").assertExists()

        compose.onNodeWithTag("ach_carousel_next").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2 / 6").assertExists()
        compose.onNodeWithTag("ach_carousel_prev").assertIsEnabled()

        // Переключение фильтра не падает и сбрасывает позицию безопасно
        compose.onNodeWithTag("ach_filter_progress").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("1 / 6").assertExists()
    }
}
