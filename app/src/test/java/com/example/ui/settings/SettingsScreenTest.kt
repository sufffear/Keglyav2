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
import com.example.domain.SoundPack
import com.example.domain.PhaseEngineSnapshot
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

    @Test fun vibrationScreenTogglesSignalsAndTestsOnlyWhenEnabled() {
        var phaseEnabled by mutableStateOf(true)
        var transitionEnabled by mutableStateOf(true)
        var tested = 0
        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    VibrationSettingsScreen(
                        phaseVibrationEnabled = phaseEnabled,
                        transitionVibrationEnabled = transitionEnabled,
                        onPhaseVibrationChange = { phaseEnabled = it },
                        onTransitionVibrationChange = { transitionEnabled = it },
                        onTestVibration = { tested++ },
                        onBack = {},
                    )
                }
            }
        }

        compose.onNodeWithTag("btn_test_vibration").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, tested) }

        compose.onNodeWithTag("switch_vibration_enabled").performScrollTo().performClick()
        compose.onNodeWithTag("switch_transition_vibration_enabled").performScrollTo().performClick()
        compose.runOnIdle {
            assertFalse(phaseEnabled)
            assertFalse(transitionEnabled)
        }
        compose.onNodeWithTag("btn_test_vibration").performScrollTo().assertIsNotEnabled()

        compose.onNodeWithTag("switch_vibration_enabled").performScrollTo().performClick()
        compose.onNodeWithTag("btn_test_vibration").performScrollTo().assertIsEnabled()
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
        compose.onNodeWithTag("switch_vibration_enabled").assertIsDisplayed()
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
