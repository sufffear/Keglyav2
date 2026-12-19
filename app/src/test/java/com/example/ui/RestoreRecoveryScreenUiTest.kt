package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.service.RestoreRecoveryIssue
import com.example.service.RestoreRecoveryState
import com.example.ui.theme.VelarisTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class RestoreRecoveryScreenUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun requiresAttentionShowsSafeMessageAndRetryButton() {
        var retries = 0
        compose.setContent {
            VelarisTheme {
                Column(Modifier) {
                    RestoreRecoveryScreen(
                        state = RestoreRecoveryState.REQUIRES_ATTENTION,
                        message = "Журнал повреждён. Данные и книга сохранены.",
                        onRetry = { retries++ },
                    )
                }
            }
        }
        compose.onNodeWithTag("restore_recovery_title").assertIsDisplayed()
        compose.onNodeWithText("Восстановление требует внимания").assertIsDisplayed()
        compose.onNodeWithTag("restore_recovery_message").assertIsDisplayed()
        compose.onNodeWithTag("btn_retry_restore_recovery").performClick()
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test fun inProgressShowsProgressWithoutRetryAction() {
        compose.setContent {
            VelarisTheme {
                RestoreRecoveryScreen(
                    state = RestoreRecoveryState.IN_PROGRESS,
                    message = "Проверка и восстановление данных…",
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithTag("restore_recovery_progress").assertIsDisplayed()
        compose.onNodeWithText("Восстановление данных…").assertIsDisplayed()
        compose.onNodeWithTag("btn_retry_restore_recovery").assertDoesNotExist()
    }

    @Test fun fullDeletionIssueShowsDeletionRetryWithoutBackupChoice() {
        var retries = 0
        compose.setContent {
            VelarisTheme {
                RestoreRecoveryScreen(
                    state = RestoreRecoveryState.REQUIRES_ATTENTION,
                    message = "Полное удаление данных было прервано.",
                    onRetry = { retries++ },
                    issue = RestoreRecoveryIssue.FULL_DELETION,
                )
            }
        }
        compose.onNodeWithText("Удаление данных не завершено").assertIsDisplayed()
        compose.onNodeWithText("Повторить удаление данных").assertIsDisplayed()
        compose.onNodeWithTag("btn_choose_other_backup").assertDoesNotExist()
        compose.onNodeWithTag("btn_retry_restore_recovery").performClick()
        compose.waitForIdle()
        assertEquals(1, retries)
    }

    @Test fun emergencySaveDialogExplainsIncompletenessAndNoteConfidentiality() {
        compose.setContent {
            VelarisTheme {
                RestoreRecoveryScreen(
                    state = RestoreRecoveryState.REQUIRES_ATTENTION,
                    message = "Журнал повреждён.",
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithTag("btn_emergency_save").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_emergency_choice_dialog").assertIsDisplayed()
        compose.onNodeWithText("Обычная копия (без заметок)").assertIsDisplayed()
        compose.onNodeWithText("Защищённая копия (с заметками)").assertIsDisplayed()
        compose.onNodeWithTag("btn_emergency_protected").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("recovery_emergency_password_dialog").assertExists()
        compose.onNodeWithTag("recovery_emergency_password_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("recovery_emergency_password_cancel").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("recovery_emergency_password_dialog").assertDoesNotExist()
    }

    @Test fun confirmedResetRequiresAckSecondConfirmationAndCallsReset() {
        val resetCalls = mutableListOf<Boolean>()
        compose.setContent {
            VelarisTheme {
                RestoreRecoveryScreen(
                    state = RestoreRecoveryState.REQUIRES_ATTENTION,
                    message = "Журнал повреждён.",
                    onRetry = {},
                    lockEnabled = false,
                    onResetAll = { authorized ->
                        resetCalls += authorized
                        Result.success("Готово")
                    },
                )
            }
        }
        compose.onNodeWithTag("btn_full_reset").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_reset_first_dialog").assertIsDisplayed()
        compose.onNodeWithTag("recovery_reset_continue").assertIsNotEnabled()
        compose.onNodeWithTag("recovery_reset_ack_row").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_reset_continue").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_reset_second_dialog").assertIsDisplayed()
        compose.onNodeWithTag("recovery_reset_confirm_forever").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { resetCalls.isNotEmpty() }
        assertEquals(listOf(true), resetCalls)
    }

    @Test fun resetWithAppLockRequiresSystemAuthAndKeepsProtection() {
        val resetCalls = mutableListOf<Boolean>()
        var authRequests = 0
        var pendingSuccess: (() -> Unit)? = null
        compose.setContent {
            VelarisTheme {
                RestoreRecoveryScreen(
                    state = RestoreRecoveryState.REQUIRES_ATTENTION,
                    message = "Журнал повреждён.",
                    onRetry = {},
                    lockEnabled = true,
                    onRequestAuth = { onSuccess, _ ->
                        authRequests++
                        pendingSuccess = onSuccess
                    },
                    onResetAll = { authorized ->
                        resetCalls += authorized
                        Result.success("Готово")
                    },
                )
            }
        }
        compose.onNodeWithTag("btn_full_reset").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_reset_ack_row").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_reset_continue").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_reset_confirm_forever").performClick()
        compose.waitForIdle()
        assertEquals(1, authRequests)
        assertTrue("До системного подтверждения сброс не выполняется", resetCalls.isEmpty())
        compose.runOnUiThread { pendingSuccess?.invoke() }
        compose.waitUntil(timeoutMillis = 5_000) { resetCalls.isNotEmpty() }
        assertEquals(listOf(true), resetCalls)
    }

    @Test fun resetDialogOffersEmergencySaveBeforeDeletion() {
        compose.setContent {
            VelarisTheme {
                RestoreRecoveryScreen(
                    state = RestoreRecoveryState.REQUIRES_ATTENTION,
                    message = "Журнал повреждён.",
                    onRetry = {},
                )
            }
        }
        compose.onNodeWithTag("btn_full_reset").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_reset_open_save").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("recovery_emergency_choice_dialog").assertIsDisplayed()
    }
}
