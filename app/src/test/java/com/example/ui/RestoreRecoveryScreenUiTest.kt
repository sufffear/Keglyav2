package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.service.RestoreRecoveryState
import com.example.ui.theme.VelarisTheme
import org.junit.Assert.assertEquals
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
}
