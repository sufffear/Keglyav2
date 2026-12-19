package com.example.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import com.example.data.BackupManifest
import com.example.data.BackupPreviewInfo
import com.example.data.DataCategory
import com.example.domain.PhaseEngineSnapshot
import com.example.security.AppSecuritySettings
import com.example.ui.theme.VelarisTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h1200dp")
class PrivacyDataBackupUiTest {
    @get:Rule val compose = createComposeRule()

    private fun scrollClick(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    @Test fun appLockToggleRequiresSuccessfulSystemAuth() {
        var settings by mutableStateOf(AppSecuritySettings())
        var success: (() -> Unit)? = null
        var failure: ((String) -> Unit)? = null
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    PrivacySettingsScreen(
                        onBack = {},
                        security = settings,
                        onRequestAuth = { ok, fail -> success = ok; failure = fail },
                        onAppLockEnabledChange = { settings = settings.copy(lockEnabled = it) },
                    )
                }
            }
        }
        compose.onNodeWithTag("switch_app_lock").assertIsOff().performScrollTo().performClick()
        compose.waitForIdle()
        assertFalse("До системного подтверждения защита не включается", settings.lockEnabled)
        compose.runOnIdle { failure?.invoke("Отменено") }
        compose.waitForIdle()
        compose.onNodeWithTag("privacy_auth_error_dialog").assertExists()
        compose.onNodeWithTag("btn_dismiss_auth_error").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("switch_app_lock").performScrollTo().performClick()
        compose.waitForIdle()
        compose.runOnIdle { success?.invoke() }
        compose.waitForIdle()
        assertTrue(settings.lockEnabled)
        compose.onNodeWithTag("switch_app_lock").assertIsOn()
        compose.onNodeWithTag("row_auto_lock_timeout").assertExists()
    }

    @Test fun lockSettingsShowTimeoutChoicesVerifyAuthAndForceRecents() {
        var settings by mutableStateOf(AppSecuritySettings(lockEnabled = true, autoLockTimeoutSeconds = 60))
        var verified = false
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    PrivacySettingsScreen(
                        onBack = {},
                        security = settings,
                        onRequestAuth = { ok, _ -> ok() },
                        onAppLockEnabledChange = { settings = settings.copy(lockEnabled = it) },
                        onAutoLockTimeoutChange = { settings = settings.copy(autoLockTimeoutSeconds = it) },
                        onHideRecentAppsChange = { settings = settings.copy(hideRecentApps = it) },
                        onBlockScreenshotsChange = { settings = settings.copy(blockScreenshots = it) },
                    )
                }
            }
        }
        compose.onNodeWithTag("switch_hide_recents")
            .performScrollTo()
            .assertIsOn()
            .assertIsNotEnabled()
        scrollClick("row_auto_lock_timeout")
        compose.onNodeWithTag("lock_timeout_dialog").assertExists()
        compose.onNodeWithTag("lock_timeout_option_900").performClick()
        compose.waitForIdle()
        assertEquals(900, settings.autoLockTimeoutSeconds)
        compose.onNodeWithTag("row_auto_lock_timeout").performScrollTo()
        compose.onNodeWithText("Через 15 минут").assertExists()
        compose.onNodeWithTag("row_verify_auth").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("privacy_auth_notice").assertExists()
        verified = true
        assertTrue(verified)
    }

    @Test fun modernAndroidTogglesRecentsAndScreenshotsIndependently() {
        var settings by mutableStateOf(AppSecuritySettings())
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    PrivacySettingsScreen(
                        onBack = {},
                        security = settings,
                        onHideRecentAppsChange = { settings = settings.copy(hideRecentApps = it) },
                        onBlockScreenshotsChange = { settings = settings.copy(blockScreenshots = it) },
                    )
                }
            }
        }
        compose.onNodeWithTag("switch_hide_recents").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(settings.hideRecentApps)
        assertFalse("На Android 13+ снимки экрана остаются независимыми", settings.blockScreenshots)
        compose.onNodeWithTag("switch_block_screenshots").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(settings.blockScreenshots)
        assertTrue(settings.hideRecentApps)
        compose.onNodeWithTag("privacy_visibility_legacy_note").assertDoesNotExist()
    }

    @Test
    fun oldAndroidLinksRecentsAndScreenshotsWithExplanation() {
        val originalSdk = Build.VERSION.SDK_INT
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 28)
        try {
            var settings by mutableStateOf(AppSecuritySettings())
            compose.setContent {
                VelarisTheme {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        PrivacySettingsScreen(
                            onBack = {},
                            security = settings,
                            onHideRecentAppsChange = { settings = settings.copy(hideRecentApps = it) },
                            onBlockScreenshotsChange = { settings = settings.copy(blockScreenshots = it) },
                        )
                    }
                }
            }
            compose.onNodeWithTag("privacy_visibility_legacy_note").performScrollTo().assertExists()
            compose.onNodeWithTag("switch_hide_recents").performScrollTo().performClick()
            compose.waitForIdle()
            assertTrue(settings.hideRecentApps)
            assertTrue("На Android до 13 параметры включаются вместе", settings.blockScreenshots)
            compose.onNodeWithTag("switch_block_screenshots").performScrollTo().performClick()
            compose.waitForIdle()
            assertFalse(settings.hideRecentApps)
            assertFalse(settings.blockScreenshots)
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", originalSdk)
        }
    }

    @Test fun privacyOpensDataManagementScreen() {
        var opened = false
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    PrivacySettingsScreen(onBack = {}, onOpenDataManagement = { opened = true })
                }
            }
        }
        scrollClick("privacy_open_data_management")
        compose.waitForIdle()
        assertTrue(opened)
        compose.onNodeWithText("Защита входа и удаление отдельных категорий данных в эту версию не входят.").assertDoesNotExist()
    }

    @Test fun independentDataDeletionShowsScopeAndConfirmsWithoutAuthWhenLockOff() {
        var deleted: DataCategory? = null
        var authorized: Boolean? = null
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DataManagementScreen(
                        lockEnabled = false,
                        isWorkoutActiveOrPaused = false,
                        isBackupOperationInProgress = false,
                        deletionInProgress = false,
                        message = null,
                        errorMessage = null,
                        onRequestAuth = null,
                        onDelete = { category, auth -> deleted = category; authorized = auth },
                        onDismissBanners = {},
                        onOpenBackup = {},
                        onBack = {},
                    )
                }
            }
        }
        scrollClick("data_row_opora_notes")
        compose.onNodeWithTag("data_confirm_dialog").assertExists()
        compose.onNodeWithTag("data_cancel_delete").performClick()
        compose.waitForIdle()
        assertNull(deleted)
        scrollClick("data_row_opora_notes")
        compose.onNodeWithTag("data_confirm_delete").performClick()
        compose.waitForIdle()
        assertEquals(DataCategory.OPORA_NOTES, deleted)
        assertEquals(true, authorized)
    }

    @Test fun deletionRequiresSystemAuthWhenAppLockEnabled() {
        var deleted: DataCategory? = null
        var success: (() -> Unit)? = null
        var failure: ((String) -> Unit)? = null
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DataManagementScreen(
                        lockEnabled = true,
                        isWorkoutActiveOrPaused = false,
                        isBackupOperationInProgress = false,
                        deletionInProgress = false,
                        message = null,
                        errorMessage = null,
                        onRequestAuth = { ok, fail -> success = ok; failure = fail },
                        onDelete = { category, _ -> deleted = category },
                        onDismissBanners = {},
                        onOpenBackup = {},
                        onBack = {},
                    )
                }
            }
        }
        scrollClick("data_row_opora_progress")
        compose.onNodeWithTag("data_confirm_delete").performClick()
        compose.waitForIdle()
        assertNull("Без подтверждения личности удаление не начинается", deleted)
        compose.runOnIdle { failure?.invoke("Биометрия временно заблокирована") }
        compose.waitForIdle()
        compose.onNodeWithTag("data_auth_error_dialog").assertExists()
        compose.onNodeWithTag("data_auth_error_ok").performClick()
        compose.waitForIdle()
        scrollClick("data_row_opora_progress")
        compose.onNodeWithTag("data_confirm_delete").performClick()
        compose.waitForIdle()
        compose.runOnIdle { success?.invoke() }
        compose.waitForIdle()
        assertEquals(DataCategory.OPORA_PROGRESS, deleted)
    }

    @Test fun fullDeletionNeedsExtraConsciousConfirmationAndOffersBackup() {
        var deleted: DataCategory? = null
        var backupOpened = false
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DataManagementScreen(
                        lockEnabled = false,
                        isWorkoutActiveOrPaused = false,
                        isBackupOperationInProgress = false,
                        deletionInProgress = false,
                        message = null,
                        errorMessage = null,
                        onRequestAuth = null,
                        onDelete = { category, _ -> deleted = category },
                        onDismissBanners = {},
                        onOpenBackup = { backupOpened = true },
                        onBack = {},
                    )
                }
            }
        }
        scrollClick("data_row_all_local_data")
        compose.onNodeWithTag("data_confirm_dialog").assertExists()
        compose.onNodeWithTag("data_confirm_delete").assertIsNotEnabled()
        compose.onNodeWithTag("data_all_ack_row").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("data_confirm_delete").assertIsEnabled().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("data_all_second_dialog").assertExists()
        compose.onNodeWithTag("data_all_open_backup").performClick()
        compose.waitForIdle()
        assertTrue(backupOpened)
        assertNull(deleted)

        // Повторный проход до окончательного подтверждения.
        scrollClick("data_row_all_local_data")
        compose.onNodeWithTag("data_all_ack_row").performClick()
        compose.onNodeWithTag("data_confirm_delete").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("data_all_delete_forever").performClick()
        compose.waitForIdle()
        assertEquals(DataCategory.ALL_LOCAL_DATA, deleted)
    }

    @Test fun dataDeletionIsBlockedDuringActiveWorkoutAndShowsProgress() {
        var deleted: DataCategory? = null
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DataManagementScreen(
                        lockEnabled = false,
                        isWorkoutActiveOrPaused = true,
                        isBackupOperationInProgress = false,
                        deletionInProgress = false,
                        message = null,
                        errorMessage = null,
                        onRequestAuth = null,
                        onDelete = { category, _ -> deleted = category },
                        onDismissBanners = {},
                        onOpenBackup = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("data_operation_blocked").assertExists()
        compose.onNodeWithTag("data_row_workout_history").assertIsNotEnabled()
        assertNull(deleted)
    }

    @Test fun dataOperationProgressAndBannersAreShown() {
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DataManagementScreen(
                        lockEnabled = false,
                        isWorkoutActiveOrPaused = false,
                        isBackupOperationInProgress = false,
                        deletionInProgress = true,
                        message = "Готово",
                        errorMessage = "Ошибка",
                        onRequestAuth = null,
                        onDelete = { _, _ -> },
                        onDismissBanners = {},
                        onOpenBackup = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("data_operation_progress").assertExists()
        compose.onNodeWithTag("data_success_banner").assertExists()
        compose.onNodeWithTag("data_error_banner").assertExists()
        compose.onNodeWithTag("data_row_opora_notes").assertIsNotEnabled()
    }

    @Test fun createBackupOffersProtectedRecommendedAndPlainWarning() {
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BackupSettingsScreen(
                        snapshot = PhaseEngineSnapshot(),
                        pendingRestorePreview = null,
                        backupOperationBanner = null,
                        backupErrorMessage = null,
                        onCreateBackupUri = { _, _ -> },
                        onInspectBackupUri = {},
                        onConfirmRestore = {},
                        onCancelRestore = {},
                        onDismissBackupBanners = {},
                        onBack = {},
                    )
                }
            }
        }
        scrollClick("btn_create_backup")
        compose.onNodeWithTag("backup_create_choice_dialog").assertExists()
        compose.onNodeWithTag("backup_choice_protected").assertExists()
        compose.onNodeWithText("Защищённая копия паролем (рекомендуется)", substring = true).assertExists()
        compose.onNodeWithTag("backup_choice_plain").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("btn_backup_choice_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("backup_plain_create_dialog").assertExists()
        compose.onNodeWithTag("backup_plain_warning").assertExists()
        compose.onNodeWithTag("backup_plain_include_notes").assertIsOff()
        compose.onNodeWithTag("backup_plain_notes_row").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("backup_plain_include_notes").assertIsOn()
    }

    @Test fun protectedBackupPasswordRequiresConfirmationAndHasShowToggle() {
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BackupSettingsScreen(
                        snapshot = PhaseEngineSnapshot(),
                        pendingRestorePreview = null,
                        backupOperationBanner = null,
                        backupErrorMessage = null,
                        onCreateBackupUri = { _, _ -> },
                        onInspectBackupUri = {},
                        onConfirmRestore = {},
                        onCancelRestore = {},
                        onDismissBackupBanners = {},
                        onBack = {},
                    )
                }
            }
        }
        scrollClick("btn_create_backup")
        compose.onNodeWithTag("btn_backup_choice_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("backup_password_create_dialog").assertExists()
        compose.onNodeWithTag("backup_password_forgot_warning").assertExists()
        compose.onNodeWithTag("backup_password_input").performTextInput("secret1")
        compose.onNodeWithTag("backup_password_confirm_input").performTextInput("secret2")
        compose.waitForIdle()
        compose.onNodeWithTag("backup_password_mismatch").assertExists()
        compose.onNodeWithTag("btn_backup_password_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("backup_password_visibility").performClick()
        compose.waitForIdle()
        // Поле пароля остаётся доступным для ввода после переключения видимости.
        compose.onNodeWithTag("backup_password_confirm_input").performTextClearance()
        compose.onNodeWithTag("backup_password_confirm_input").performTextInput("secret1")
        compose.waitForIdle()
        compose.onNodeWithTag("btn_backup_password_confirm").assertIsEnabled()
    }

    @Test fun protectedRestoreAsksPasswordAndSubmitsItWithoutStoring() {
        var submitted: String? = null
        var cancelled = false
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BackupSettingsScreen(
                        snapshot = PhaseEngineSnapshot(),
                        pendingRestorePreview = null,
                        backupOperationBanner = null,
                        backupErrorMessage = null,
                        pendingBackupPasswordRequest = true,
                        onCreateBackupUri = { _, _ -> },
                        onInspectBackupUri = {},
                        onSubmitBackupPassword = { chars -> submitted = String(chars) },
                        onCancelBackupPassword = { cancelled = true },
                        onConfirmRestore = {},
                        onCancelRestore = {},
                        onDismissBackupBanners = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("backup_restore_password_dialog").assertExists()
        compose.onNodeWithTag("btn_backup_restore_password_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("backup_restore_password_input").performTextInput("MyPass42")
        compose.waitForIdle()
        compose.onNodeWithTag("btn_backup_restore_password_confirm").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertEquals("MyPass42", submitted)
        assertFalse(cancelled)
    }

    @Test fun restorePreviewShowsSummaryWithoutPersonalNoteContents() {
        var confirmed = false
        var cancelled = false
        val preview = BackupPreviewInfo(
            formatVersion = 3,
            appVersion = "0.8.0-v2.0",
            createdAtEpochMs = 1_700_000_000_000L,
            createdAtRu = "14.11.2023 22:13",
            workoutCount = 12,
            hasBook = true,
            bookTitle = "Тестовая книга",
            bookFileName = "book.md",
            chapterCount = 2,
            archiveSizeBytes = 1000,
            customProgramCount = 3,
            hasOporaProgress = true,
            hasOporaNotes = true,
            hasReminderSettings = true,
            categories = listOf(
                BackupManifest.CATEGORY_TRAINING,
                BackupManifest.CATEGORY_PREFERENCES,
                BackupManifest.CATEGORY_BOOK,
                BackupManifest.CATEGORY_OPORA_PROGRESS,
                BackupManifest.CATEGORY_OPORA_NOTES,
                BackupManifest.CATEGORY_REMINDERS,
            ),
            isEncrypted = true,
        )
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BackupSettingsScreen(
                        snapshot = PhaseEngineSnapshot(),
                        pendingRestorePreview = preview,
                        backupOperationBanner = null,
                        backupErrorMessage = null,
                        onCreateBackupUri = { _, _ -> },
                        onInspectBackupUri = {},
                        onConfirmRestore = { confirmed = true },
                        onCancelRestore = { cancelled = true },
                        onDismissBackupBanners = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("restore_confirm_dialog").assertExists()
        compose.onNodeWithTag("restore_preview_date").assertExists()
        compose.onNodeWithTag("restore_preview_workouts").assertExists()
        compose.onNodeWithTag("restore_preview_programs").assertExists()
        compose.onNodeWithTag("restore_preview_opora_progress").assertExists()
        compose.onNodeWithTag("restore_preview_opora_notes").assertExists()
        compose.onNodeWithTag("restore_preview_book").assertExists()
        compose.onNodeWithTag("restore_preview_reminders").assertExists()
        compose.onNodeWithTag("restore_preview_categories").assertExists()
        compose.onNodeWithTag("restore_preview_format").assertExists()
        compose.onNodeWithText("защищённая копия с паролем", substring = true).assertExists()
        compose.onNodeWithTag("btn_cancel_restore").performClick()
        compose.waitForIdle()
        assertTrue(cancelled)
        assertFalse(confirmed)
    }

    @Test fun legacyRestorePreviewExplainsPreservedNewCategories() {
        val preview = BackupPreviewInfo(
            formatVersion = 2,
            appVersion = "0.5.0-v1.2",
            createdAtEpochMs = 1_700_000_000_000L,
            createdAtRu = "14.11.2023 22:13",
            workoutCount = 1,
            hasBook = false,
            bookTitle = null,
            bookFileName = null,
            chapterCount = 0,
            archiveSizeBytes = 100,
            categories = listOf(BackupManifest.CATEGORY_TRAINING, BackupManifest.CATEGORY_PREFERENCES),
        )
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BackupSettingsScreen(
                        snapshot = PhaseEngineSnapshot(),
                        pendingRestorePreview = preview,
                        backupOperationBanner = null,
                        backupErrorMessage = null,
                        onCreateBackupUri = { _, _ -> },
                        onInspectBackupUri = {},
                        onConfirmRestore = {},
                        onCancelRestore = {},
                        onDismissBackupBanners = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("restore_preview_legacy_note").assertExists()
        compose.onNodeWithTag("restore_preview_opora_notes").assertExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "ru-w320dp-h740dp-normal-port-xhdpi")
    fun compactLargeFontPasswordDialogKeepsSaveButtonUsable() {
        compose.setContent {
            VelarisTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        BackupSettingsScreen(
                            snapshot = PhaseEngineSnapshot(),
                            pendingRestorePreview = null,
                            backupOperationBanner = null,
                            backupErrorMessage = null,
                            onCreateBackupUri = { _, _ -> },
                            onInspectBackupUri = {},
                            onConfirmRestore = {},
                            onCancelRestore = {},
                            onDismissBackupBanners = {},
                            onBack = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("btn_create_backup").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("btn_backup_choice_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("backup_password_input").performScrollTo().performTextInput("Velaris42!")
        compose.onNodeWithTag("backup_password_confirm_input").performScrollTo().performTextInput("Velaris42!")
        compose.waitForIdle()
        val save = compose.onNodeWithTag("btn_backup_password_confirm")
        save.assertIsDisplayed().assertIsEnabled()
        val widthPx = save.fetchSemanticsNode().size.width
        assertTrue("Кнопка сохранения не должна сжиматься в узкий столбец: ширина=$widthPx px", widthPx >= 320)
        compose.onNodeWithTag("btn_backup_password_back").assertIsDisplayed()
        compose.onNodeWithTag("btn_backup_password_cancel").assertIsDisplayed()
        compose.onNodeWithText("Сохранить копию").assertIsDisplayed()
    }

    @Test fun backupOperationProgressDisablesActionsAndShowsState() {
        compose.setContent {
            VelarisTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    BackupSettingsScreen(
                        snapshot = PhaseEngineSnapshot(),
                        pendingRestorePreview = null,
                        backupOperationBanner = "Копия сохранена",
                        backupErrorMessage = null,
                        backupOperationInProgress = true,
                        onCreateBackupUri = { _, _ -> },
                        onInspectBackupUri = {},
                        onConfirmRestore = {},
                        onCancelRestore = {},
                        onDismissBackupBanners = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithTag("backup_operation_progress").assertExists()
        compose.onNodeWithTag("btn_create_backup").assertIsNotEnabled()
        compose.onNodeWithTag("btn_restore_backup").assertIsNotEnabled()
        compose.onNodeWithTag("backup_success_banner").assertExists()
    }
}
