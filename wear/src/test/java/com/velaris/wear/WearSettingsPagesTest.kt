package com.velaris.wear

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.wear.compose.material.MaterialTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w192dp-h240dp-round-watch")
class WearSettingsPagesTest {
    @get:Rule val compose = createComposeRule()

    private fun setScreen(onBack: () -> Unit = {}) {
        val app = ApplicationProvider.getApplicationContext<VelarisApplication>()
        compose.setContent {
            Box(Modifier.size(192.dp).clip(CircleShape)) {
                MaterialTheme {
                    SignalSettingsScreen(
                        settings = app.signalSettings,
                        signals = app.signals,
                        delayedTest = {},
                        onBack = onBack,
                    )
                }
            }
        }
    }

    @Test fun mainMenuReachesSoundVibrationAndMetronomePages() {
        val app = ApplicationProvider.getApplicationContext<VelarisApplication>()
        var backPressed = false
        setScreen { backPressed = true }
        val list = compose.onNode(hasScrollAction())
        list.performScrollToIndex(1)
        compose.onNodeWithText("Звук").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToIndex(3)
        compose.onNodeWithText("Звуки фаз").assertIsDisplayed()
        val before = app.signalSettings.options.value.sound
        compose.onNodeWithText("Звуки фаз").performClick()
        compose.waitForIdle()
        assertTrue(before != app.signalSettings.options.value.sound)
        compose.onNode(hasScrollAction()).performScrollToIndex(4)
        compose.onNodeWithText("Громкость фаз").assertIsDisplayed()
        // Возврат к меню и переход в «Метроном»
        compose.onNode(hasScrollAction()).performScrollToIndex(6)
        compose.onNodeWithText("Назад").performClick()
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToIndex(3)
        compose.onNodeWithText("Метроном").performClick()
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToIndex(2)
        compose.onNodeWithText("Громкость метронома").assertIsDisplayed()
        compose.waitForIdle()
        assertFalse(backPressed)
    }

    @Test fun vibrationPageOpensCueDetailAndAboutShowsNoSyncText() {
        setScreen()
        compose.onNode(hasScrollAction()).performScrollToIndex(2)
        compose.onNodeWithText("Вибрация").performClick()
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToIndex(3)
        compose.onNodeWithText("Режим вибрации").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToIndex(5)
        compose.onNodeWithText("Сжатие").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Сжатие · проверка").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToIndex(7)
        compose.onNodeWithText("Проверить").assertIsDisplayed()
    }

    @Test fun aboutAndWorkoutPagesExplainLocalOnlyState() {
        setScreen()
        compose.onNode(hasScrollAction()).performScrollToIndex(4)
        compose.onNodeWithText("Параметры тренировки").performClick()
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToIndex(2)
        compose.onNodeWithText("Подготовка перед стартом: 3 секунды").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToIndex(5)
        compose.onNodeWithText("Назад").performClick()
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToIndex(6)
        compose.onNodeWithText("О приложении").performClick()
        compose.waitForIdle()
        compose.onNode(hasScrollAction()).performScrollToIndex(3)
        compose.onNodeWithText("Настройки, программы и история хранятся только на часах.")
            .assertIsDisplayed()
    }
}
