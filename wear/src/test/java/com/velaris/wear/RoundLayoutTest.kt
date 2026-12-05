package com.velaris.wear

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.MaterialTheme
import com.example.domain.PhaseType
import com.example.domain.RunStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w192dp-h240dp-round-watch")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RoundLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun allProgramsAndHistoryAreReachableInTheRoundList() {
        var selected: String? = null
        var historyOpened = false
        var settingsOpened = false
        compose.setContent {
            Box(Modifier.size(192.dp).clip(CircleShape)) {
                MaterialTheme {
                    ProgramsScreen(
                        onProgram = { selected = it },
                        onHistory = { historyOpened = true },
                        onSettings = { settingsOpened = true }
                    )
                }
            }
        }
        val list = compose.onNode(hasScrollAction())
        val expected = listOf(
            "Быстрые сокращения" to "3:20",
            "Длительные удержания" to "5:50",
            "Длинные удержания" to "10:00"
        )
        expected.forEachIndexed { index, (title, duration) ->
            list.performScrollToIndex(index + 1)
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(duration).assertIsDisplayed()
        }
        compose.onNodeWithText(expected.last().first).performClick()
        compose.runOnIdle { assertEquals("long", selected) }
        list.performScrollToIndex(4)
        compose.onNodeWithText("История").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(historyOpened) }
        list.performScrollToIndex(5)
        compose.onNodeWithText("Настройки").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(settingsOpened) }
    }

    @Test
    fun repeatOpensTheLastProgramFromTheRoundList() {
        var selected: String? = null
        compose.setContent {
            Box(Modifier.size(192.dp).clip(CircleShape)) {
                MaterialTheme {
                    ProgramsScreen(
                        onProgram = { selected = it },
                        onHistory = {},
                        onSettings = {},
                        lastProgramId = "sustained"
                    )
                }
            }
        }
        compose.onNodeWithText("Повторить").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("sustained", selected) }
    }

    @Test
    fun phaseTimerAndControlsFitInsideA192DpCircle() {
        val session = WorkoutSession({ 0L }, { 0L }, { true }, {}, {})
        compose.setContent {
            Box(Modifier.size(192.dp).clip(CircleShape).testTag("round")) {
                MaterialTheme {
                    WorkoutScreen(
                        WorkoutScreenState(
                            status = RunStatus.RUNNING,
                            phase = PhaseType.CONTRACTION,
                            seconds = 45,
                            cycle = 100,
                            cycles = 100,
                            remainingSeconds = 120
                        ),
                        session
                    )
                }
            }
        }
        val screen = compose.onNodeWithTag("round").getUnclippedBoundsInRoot()
        val centerX = (screen.left.value + screen.right.value) / 2
        val centerY = (screen.top.value + screen.bottom.value) / 2
        val radius = (screen.right.value - screen.left.value) / 2
        assertEquals(96f, radius, 0.5f)
        val elements = listOf(
            compose.onNodeWithContentDescription("Сжатие"),
            compose.onNodeWithText("45"),
            compose.onNodeWithText("100/100"),
            compose.onNodeWithText("До конца 2:00"),
            compose.onNodeWithContentDescription("Пауза"),
            compose.onNodeWithContentDescription("Остановить")
        )
        elements.forEach { node ->
            node.assertIsDisplayed()
            val bounds = node.getUnclippedBoundsInRoot()
            for (x in listOf(bounds.left.value, bounds.right.value)) {
                for (y in listOf(bounds.top.value, bounds.bottom.value)) {
                    assertTrue("Элемент выходит за круг: $bounds", hypot(x - centerX, y - centerY) < radius)
                }
            }
        }
    }
}
