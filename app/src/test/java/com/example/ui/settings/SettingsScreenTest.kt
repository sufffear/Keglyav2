package com.example.ui.settings

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.BenchSignalSettings
import com.example.data.PreferencesRepository
import com.example.domain.BenchEventLogEntry
import com.example.domain.MetronomeTickStyle
import com.example.domain.SignalType
import com.example.domain.SoundCueEvent
import com.example.domain.SoundPack
import com.example.domain.VibrationEvent
import com.example.domain.VibrationProfile
import com.example.domain.PhaseEngineSnapshot
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderStore
import com.example.service.BenchSessionCoordinator
import com.example.ui.OporaReminder
import com.example.ui.theme.VelarisTheme
import com.example.ui.theme.VelarisThemeId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Composable
    private fun TestSettingsScreen(
        page: SettingsPage,
        onNavigate: (SettingsPage) -> Unit,
        onBack: () -> Unit = {},
        onPlaySample: (SignalType, SoundPack) -> Unit = { _, _ -> },
    ) {
        SettingsScreen(
            page = page,
            onNavigate = onNavigate,
            onBack = onBack,
            settings = BenchSignalSettings(),
            buildInfo = com.example.domain.AppBuildInfo(
                appName = "Velaris",
                stageCode = "test",
                stageTitle = "test",
                applicationId = "com.velaris.app.plus",
                versionName = "0.8.0-v2.0",
                versionCode = 8,
                minSdk = 24,
                targetSdk = 36,
                compileSdk = 36,
                deviceManufacturer = "Test",
                deviceModel = "Test",
                androidRelease = "16",
                androidSdkInt = 36,
                hasInternetPermission = false,
                isOfflineVerified = true,
                isDemoOnlyStage = false,
            ),
            snapshot = PhaseEngineSnapshot(),
            onThemeChange = {},
            onSoundPackChange = {},
            onSoundEnabledChange = {},
            onMetronomeEnabledChange = {},
            onMetronomeTickStyleChange = {},
            onSignalVolumeChange = {},
            onMetronomeVolumeChange = {},
            onDuckOtherAppsChange = {},
            onPlaySample = onPlaySample,
            onStopSamplePreview = {},
            onVibrationEnabledChange = {},
            onTransitionVibrationEnabledChange = {},
            onTestVibration = {},
            onAutoAdvanceChange = {},
            onAutoAdvanceDelayChange = {},
            onOpenDiagnostics = {},
            pendingRestorePreview = null,
            backupOperationBanner = null,
            backupErrorMessage = null,
            onCreateBackupUri = {},
            onInspectBackupUri = {},
            onConfirmRestore = {},
            onCancelRestore = {},
            onDismissBackupBanners = {},
        )
    }

    @Test fun appearanceOffersAllThemesAndAppliesSelectionImmediately() {
        var selected = VelarisThemeId.DAWN
        compose.setContent {
            VelarisTheme(themeId = selected) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AppearanceSettingsScreen(
                        selectedTheme = selected,
                        onThemeChange = { selected = it },
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("theme_option_theme_dawn").assertExists()
        compose.onNodeWithTag("theme_option_theme_ocean").assertExists()
        compose.onNodeWithTag("theme_option_theme_aurora").assertExists()
        compose.onNodeWithTag("theme_option_theme_sky").assertExists()
        compose.onNodeWithTag("theme_option_theme_sunset").assertExists()
        compose.onNodeWithTag("theme_option_theme_sakura").assertExists()

        compose.onNodeWithTag("theme_option_theme_sky").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(VelarisThemeId.SKY, selected) }
    }

    @Test fun soundProfileSelectsAndPreviewsWithoutChangingSavedProfile() {
        var selected by mutableStateOf(SoundPack.VELVET_BOWL)
        var previewedSignal: SignalType? = null
        var previewedPack: SoundPack? = null
        var stopped = false
        var visible by mutableStateOf(true)

        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (visible) {
                        SoundProfileScreen(
                            selectedPack = selected,
                            soundEnabled = true,
                            isPreviewBlocked = false,
                            onSelectPack = { selected = it },
                            onPlaySample = { signal, pack ->
                                previewedSignal = signal
                                previewedPack = pack
                            },
                            onStopSamplePreview = { stopped = true },
                            onBack = { visible = false },
                        )
                    }
                }
            }
        }

        // ▶ только прослушивает профиль и не меняет сохранённый выбор
        compose.onNodeWithTag("sound_pack_play_soft").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(SoundPack.VELVET_BOWL, selected)
            assertEquals(SoundPack.SOFT, previewedPack)
            assertEquals(SignalType.CONTRACTION, previewedSignal)
        }
        assertFalse(stopped)

        // Выбор профиля работает по RadioButton и по нажатию на название
        compose.onNodeWithTag("sound_pack_radio_soft").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(SoundPack.SOFT, selected) }
        compose.onNodeWithTag("sound_pack_warm_marimba").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(SoundPack.WARM_MARIMBA, selected) }

        compose.runOnIdle { visible = false }
        compose.waitForIdle()
        assertTrue("При уходе с экрана образец должен останавливаться", stopped)
    }

    @Test fun soundProfilePreviewIsDisabledWhenSoundIsOff() {
        var previewed = 0
        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SoundProfileScreen(
                        selectedPack = SoundPack.VELVET_BOWL,
                        soundEnabled = false,
                        isPreviewBlocked = false,
                        onSelectPack = {},
                        onPlaySample = { _, _ -> previewed++ },
                        onStopSamplePreview = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("sound_pack_play_velvet_bowl").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("sound_pack_play_velvet_bowl").performClick()
        compose.runOnIdle { assertEquals(0, previewed) }
    }

    @Test fun soundScreenControlsRequireEnabledSoundAndPreviewExplicitProfile() {
        var soundEnabled by mutableStateOf(true)
        var metronomeEnabled by mutableStateOf(true)
        var metronomeStyle by mutableStateOf(MetronomeTickStyle.SOFT)
        var previewedSignal: SignalType? = null
        var previewedPack: SoundPack? = null
        var openedProfile = false
        var openedCheck = false

        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SoundSettingsScreen(
                        soundEnabled = soundEnabled,
                        soundPack = SoundPack.VELVET_BOWL,
                        signalVolume = 0.8f,
                        metronomeEnabled = metronomeEnabled,
                        metronomeTickStyle = metronomeStyle,
                        metronomeVolume = 0.4f,
                        duckOtherApps = false,
                        isPreviewBlocked = false,
                        onSoundEnabledChange = { soundEnabled = it },
                        onSignalVolumeChange = {},
                        onMetronomeEnabledChange = { metronomeEnabled = it },
                        onMetronomeTickStyleChange = { metronomeStyle = it },
                        onMetronomeVolumeChange = {},
                        onDuckOtherAppsChange = {},
                        onPlaySample = { signal, pack ->
                            previewedSignal = signal
                            previewedPack = pack
                        },
                        onStopSamplePreview = {},
                        onOpenSoundProfile = { openedProfile = true },
                        onOpenSoundCheck = { openedCheck = true },
                        onBack = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("switch_sound_enabled").performScrollTo().performClick()
        compose.runOnIdle { assertFalse(soundEnabled) }
        compose.onNodeWithTag("btn_preview_sound").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("btn_preview_sound").performClick()
        compose.runOnIdle { assertEquals(null, previewedSignal) }

        compose.onNodeWithTag("switch_sound_enabled").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(soundEnabled) }
        compose.onNodeWithTag("btn_preview_sound").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(SignalType.CONTRACTION, previewedSignal)
            assertEquals(SoundPack.VELVET_BOWL, previewedPack)
        }

        compose.onNodeWithTag("settings_row_sound_profile").performScrollTo().performClick()
        compose.onNodeWithTag("settings_row_sound_check").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(openedProfile)
            assertTrue(openedCheck)
        }

        compose.onNodeWithTag("settings_row_metronome_style").performScrollTo().performClick()
        compose.onNodeWithTag("metronome_style_dialog").assertExists()
        compose.onNodeWithTag("metronome_style_wood_tick").performClick()
        compose.runOnIdle { assertEquals(MetronomeTickStyle.VELVET_WOOD, metronomeStyle) }
        compose.onNodeWithTag("metronome_style_dialog").assertDoesNotExist()
    }

    @Test fun vibrationScreenTogglesMasterEventsAndTestsSelectedSignalOnly() {
        var master by mutableStateOf(true)
        var events by mutableStateOf(VibrationEvent.entries.associateWith { true })
        var profile by mutableStateOf(VibrationProfile.STANDARD)
        var sessionActive by mutableStateOf(false)
        var testedSignal: SignalType? = null
        var sequenceTests = 0
        var customPulses = 2
        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    VibrationSettingsScreen(
                        masterEnabled = master,
                        profile = profile,
                        eventStates = events,
                        customPulses = customPulses,
                        isSessionActive = sessionActive,
                        onMasterChange = { master = it },
                        onProfileChange = { profile = it },
                        onEventChange = { event, enabled -> events = events + (event to enabled) },
                        onCustomChange = { pulses, _, _, _ -> customPulses = pulses },
                        onTestVibration = { testedSignal = it },
                        onTestSequence = { sequenceTests++ },
                        onBack = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("btn_test_vibration").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(SignalType.CONTRACTION, testedSignal) }
        compose.onNodeWithTag("btn_test_vibration_sequence").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, sequenceTests) }

        // Общий переключатель блокирует проверку
        compose.onNodeWithTag("switch_vibration_master_enabled").performScrollTo().performClick()
        compose.runOnIdle { assertFalse(master) }
        compose.onNodeWithTag("btn_test_vibration").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("switch_vibration_master_enabled").performScrollTo().performClick()

        // Оставляем включённой только вибрацию переходов: проверка не должна подменять её сжатием
        listOf(
            VibrationEvent.PREPARATION,
            VibrationEvent.CONTRACTION,
            VibrationEvent.RELAXATION,
            VibrationEvent.COMPLETION,
        ).forEach { event ->
            compose.onNodeWithTag("switch_vibration_event_${event.id}").performScrollTo().performClick()
        }
        compose.runOnIdle {
            assertEquals(true, events[VibrationEvent.TRANSITION])
            assertEquals(false, events[VibrationEvent.CONTRACTION])
        }
        compose.onNodeWithTag("btn_test_vibration").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("settings_row_vibration_test_event").performScrollTo().performClick()
        compose.onNodeWithTag("vibration_test_event_dialog").assertExists()
        compose.onNodeWithTag("vibration_test_event_transition").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("btn_test_vibration").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(SignalType.SET_COMPLETED, testedSignal) }

        // Во время активной или приостановленной тренировки проверка недоступна
        compose.runOnIdle { sessionActive = true }
        compose.waitForIdle()
        compose.onNodeWithTag("btn_test_vibration").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("btn_test_vibration_sequence").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle { sessionActive = false }
        compose.waitForIdle()

        // Индивидуальный профиль открывает параметры рисунка
        compose.onNodeWithTag("settings_row_vibration_profile").performScrollTo().performClick()
        compose.onNodeWithTag("vibration_profile_dialog").assertExists()
        compose.onNodeWithTag("vibration_profile_custom").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("settings_row_vibration_custom_pulses").performScrollTo().performClick()
        compose.onNodeWithTag("vibration_custom_pulses_4").performClick()
        compose.runOnIdle { assertEquals(4, customPulses) }
    }

    @Test fun largeFontSettingsNavigationKeepsAllScreensReachable() {
        var page by mutableStateOf(SettingsPage.MAIN)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                VelarisTheme {
                    TestSettingsScreen(page = page, onNavigate = { page = it })
                }
            }
        }
        compose.onNodeWithTag("settings_screen").assertExists()
        compose.onNodeWithTag("settings_row_sound").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sound_settings_screen").assertExists()
        compose.onNodeWithTag("settings_row_sound_profile").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("sound_profile_screen").assertExists()
        compose.onNodeWithTag("sound_pack_velvet_bowl").assertExists()
    }

    @Test fun settingsPagesKeepOwnScrollAndRestoreAfterConfigChange() {
        var page by mutableStateOf(SettingsPage.SOUND)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            VelarisTheme {
                TestSettingsScreen(page = page, onNavigate = { page = it })
            }
        }
        compose.onNodeWithTag("settings_scroll_sound").assertExists()
        compose.onNodeWithTag("switch_sound_enabled").assertIsDisplayed()
        compose.onNodeWithTag("settings_scroll_sound").performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
            scrollBy(0f, 2000f)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_row_sound_check").assertIsDisplayed()

        // Переход на другую страницу и возврат сохраняют позицию
        compose.runOnIdle { page = SettingsPage.MAIN }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_scroll_main").assertExists()
        compose.runOnIdle { page = SettingsPage.SOUND }
        compose.waitForIdle()
        compose.onNodeWithTag("settings_row_sound_check").assertIsDisplayed()

        // Поворот экрана (восстановление состояния) сохраняет страницу и позицию
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.onNodeWithTag("settings_row_sound_check").assertIsDisplayed()

        // Новый подраздел открывается с начала
        compose.runOnIdle { page = SettingsPage.VIBRATION }
        compose.waitForIdle()
        compose.onNodeWithTag("switch_vibration_master_enabled").assertIsDisplayed()
    }

    @Test fun reminderRowRefreshesWhenPreferenceChanges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        OporaReminder.setEnabled(context, false)
        try {
            compose.setContent {
                VelarisTheme {
                    TestSettingsScreen(page = SettingsPage.MAIN, onNavigate = {})
                }
            }
            compose.onNodeWithText("Выкл").assertExists()
            compose.runOnIdle { OporaReminder.setEnabled(context, true) }
            compose.waitForIdle()
            compose.onNodeWithText("20:00").assertExists()
            compose.runOnIdle { OporaReminder.setEnabled(context, false) }
            compose.waitForIdle()
            compose.onNodeWithText("Выкл").assertExists()
        } finally {
            OporaReminder.setEnabled(context, false)
        }
    }

    @Test fun soundScreenSoundCuesToggleIndependently() {
        var cues by mutableStateOf(SoundCueEvent.entries.associateWith { true })
        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SoundSettingsScreen(
                        soundEnabled = true,
                        soundPack = SoundPack.VELVET_BOWL,
                        signalVolume = 0.8f,
                        metronomeEnabled = true,
                        metronomeTickStyle = MetronomeTickStyle.SOFT,
                        metronomeVolume = 0.4f,
                        duckOtherApps = false,
                        isPreviewBlocked = false,
                        soundCueStates = cues,
                        onSoundEnabledChange = {},
                        onSignalVolumeChange = {},
                        onMetronomeEnabledChange = {},
                        onMetronomeTickStyleChange = {},
                        onMetronomeVolumeChange = {},
                        onDuckOtherAppsChange = {},
                        onSoundCueChange = { event, enabled -> cues = cues + (event to enabled) },
                        onPlaySample = { _, _ -> },
                        onStopSamplePreview = {},
                        onOpenSoundProfile = {},
                        onOpenSoundCheck = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("switch_sound_cue_midpoint").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(false, cues[SoundCueEvent.MIDPOINT])
            assertEquals(true, cues[SoundCueEvent.CONTRACTION_START])
            assertEquals(true, cues[SoundCueEvent.LAST_REPETITION])
        }
        compose.onNodeWithTag("switch_sound_cue_last_repetition").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(false, cues[SoundCueEvent.LAST_REPETITION]) }
    }

    @Test fun workoutSettingsChangePreparationAndDisplayFlags() {
        var prep by mutableStateOf(3)
        var countdown by mutableStateOf(true)
        var keepScreen by mutableStateOf(false)
        var breath by mutableStateOf(true)
        var next by mutableStateOf(true)
        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    WorkoutSettingsScreen(
                        autoAdvanceEnabled = true,
                        delaySeconds = 12,
                        preparationDurationSeconds = prep,
                        showCountdown = countdown,
                        keepScreenOn = keepScreen,
                        showBreathHints = breath,
                        showNextPhase = next,
                        onAutoAdvanceChange = {},
                        onDelaySecondsChange = {},
                        onPreparationDurationChange = { prep = it },
                        onShowCountdownChange = { countdown = it },
                        onKeepScreenOnChange = { keepScreen = it },
                        onShowBreathHintsChange = { breath = it },
                        onShowNextPhaseChange = { next = it },
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("settings_row_preparation_duration").performScrollTo().performClick()
        compose.onNodeWithTag("preparation_duration_dialog").assertExists()
        compose.onNodeWithTag("btn_preparation_duration_10").performClick()
        compose.runOnIdle { assertEquals(10, prep) }
        compose.onNodeWithTag("switch_show_countdown").performScrollTo().performClick()
        compose.onNodeWithTag("switch_keep_screen_on").performScrollTo().performClick()
        compose.onNodeWithTag("switch_show_breath_hints").performScrollTo().performClick()
        compose.onNodeWithTag("switch_show_next_phase").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(false, countdown)
            assertEquals(true, keepScreen)
            assertEquals(false, breath)
            assertEquals(false, next)
        }
    }

    @Test fun pocketScreenDescribesRealAutoAdvanceStateAndWarnsWithoutCues() {
        var pocket by mutableStateOf(false)
        var auto by mutableStateOf(true)
        var soundActive by mutableStateOf(true)
        var vibrationActive by mutableStateOf(true)
        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PocketModeSettingsScreen(
                        pocketModeEnabled = pocket,
                        autoAdvanceEnabled = auto,
                        delaySeconds = 12,
                        soundActive = soundActive,
                        vibrationActive = vibrationActive,
                        keepScreenOn = false,
                        isSessionActive = false,
                        onPocketModeChange = { pocket = it },
                        onAutoAdvanceChange = { auto = it },
                        onOpenSound = {},
                        onOpenVibration = {},
                        onOpenWorkoutSettings = {},
                        onOpenSoundCheck = {},
                        onTestVibration = {},
                        onTestSequence = {},
                        onStopPreview = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithText("автоматически через 12 с", substring = true).assertExists()
        compose.runOnIdle { auto = false }
        compose.waitForIdle()
        compose.onNodeWithTag("pocket_auto_advance_off_note").assertExists()
        assertTrue(
            compose.onAllNodesWithText("запустится автоматически", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        compose.onNodeWithTag("switch_pocket_mode_enabled").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(pocket) }
        compose.runOnIdle {
            soundActive = false
            vibrationActive = false
        }
        compose.waitForIdle()
        compose.onNodeWithTag("pocket_no_cues_warning").assertExists()
    }

    @Test fun reminderScreenPersistsDaysAndRepeatWithoutChangingOtherReminders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("velaris_reminders", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        try {
            compose.setContent {
                VelarisTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ReminderSettingsScreen(onBack = {})
                    }
                }
            }
            compose.onNodeWithTag("reminder_settings_screen").assertExists()
            compose.onNodeWithTag("reminder_switch_morning").assertExists()
            compose.onNodeWithTag("reminder_day_morning_0").performScrollTo().performClick()
            compose.onNodeWithTag("reminder_repeat_morning_15").performScrollTo().performClick()
            compose.waitForIdle()
            val state = ReminderStore.load(context)
            val morning = state.config(ReminderKind.TRAINING_MORNING)
            assertFalse(morning.isDayEnabled(0))
            assertTrue(morning.isDayEnabled(1))
            assertEquals(15, morning.repeatMinutes)
            assertFalse(state.config(ReminderKind.TRAINING_NOON).enabled)
            assertFalse(state.config(ReminderKind.OPORA_READING).enabled)
        } finally {
            context.getSharedPreferences("velaris_reminders", Context.MODE_PRIVATE).edit().clear().commit()
            context.getSharedPreferences("opora_week", Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test fun coordinatorPreviewWithExplicitPackDoesNotChangeSavedProfile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BenchSessionCoordinator.ensureInitialized(context)
        val previous = BenchSessionCoordinator.settings.value
        try {
            BenchSessionCoordinator.updateSettings {
                it.copy(soundEnabled = true, soundPack = SoundPack.VELVET_BOWL)
            }
            BenchSessionCoordinator.playSampleSignal(SignalType.CONTRACTION, SoundPack.CAT_PURR)
            assertEquals(SoundPack.VELVET_BOWL, BenchSessionCoordinator.settings.value.soundPack)
        } finally {
            BenchSessionCoordinator.stopSamplePreview()
            BenchSessionCoordinator.updateSettings { previous }
        }
    }

    @Test fun preferencesRepositoryRetainsAllSettingsKeysAcrossReload() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val file = File(context.cacheDir, "settings-test-${System.nanoTime()}.preferences_pb")
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
            val repository = PreferencesRepository(store)
            val expected = BenchSignalSettings(
                soundEnabled = false,
                vibrationEnabled = false,
                metronomeEnabled = false,
                signalVolume = 0.35f,
                metronomeVolume = 0.2f,
                soundPack = SoundPack.CAT_PURR,
                metronomeTickStyle = MetronomeTickStyle.CRISP,
                themeId = VelarisThemeId.SAKURA,
                duckOtherApps = true,
                autoAdvancePeriodWorkouts = false,
                autoAdvanceDelaySeconds = 20,
                transitionVibrationEnabled = false,
                preparationDurationSeconds = 10,
                showCountdown = false,
                keepScreenOn = true,
                showBreathHints = false,
                showNextPhase = false,
                pocketModeEnabled = true,
                soundPreparationEnabled = false,
                soundContractionEnabled = true,
                soundRelaxationEnabled = false,
                soundMidpointEnabled = true,
                soundLastRepetitionEnabled = false,
                soundCompletionEnabled = true,
                vibrationMasterEnabled = true,
                vibrationPreparationEnabled = false,
                vibrationContractionEnabled = true,
                vibrationRelaxationEnabled = false,
                vibrationTransitionEnabled = true,
                vibrationCompletionEnabled = false,
                vibrationProfile = VibrationProfile.CUSTOM,
                vibrationCustomPulses = 3,
                vibrationCustomPulseMs = 140,
                vibrationCustomGapMs = 80,
                vibrationCustomAmplitudePercent = 90,
            )
            repository.updateSettings(expected)
            val reloaded = PreferencesRepository(store).signalSettingsFlow.first()
            assertEquals(expected, reloaded)
        } finally {
            scope.cancel()
            file.delete()
        }
    }
}
