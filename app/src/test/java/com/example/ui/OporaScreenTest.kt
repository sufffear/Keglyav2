package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import org.robolectric.RuntimeEnvironment
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.example.data.BenchSignalSettings
import com.example.domain.PsychologyTilesCatalog
import com.example.ui.theme.VelarisTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class OporaScreenTest {
    @get:Rule val compose = createComposeRule()

    private val course by lazy {
        RuntimeEnvironment.getApplication().assets.open("opora-course.tsv")
            .bufferedReader().useLines(::readOporaCourse)
    }

    @Test fun draftSurvivesRecreationAndStaysWithItsLesson() {
        val restore = StateRestorationTester(compose)
        restore.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OporaSection(BenchSignalSettings(), {}, {}, {}) {}
                }
            }
        }
        fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
        tap("Продолжить")
        tap("Добавить заметку")
        compose.onNode(hasSetTextAction()).performTextInput("Черновик")
        restore.emulateSavedInstanceStateRestore()
        compose.onNode(hasSetTextAction()).assertTextContains("Черновик")
        tap("Сохранить")
        tap("Следующий день")
        compose.onNodeWithText("Черновик").assertDoesNotExist()
    }

    @Test fun largeTextAndLegacyFavorite() {
        var legacyFavorite = 0
        val settings = BenchSignalSettings(favoritePsychologyTiles = setOf(42))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                VelarisTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        OporaSection(settings, {}, { legacyFavorite = it }, {}) {}
                    }
                }
            }
        }
        fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed().performClick()
        tap("По ситуации")
        tap("Боюсь спросить")
        tap("Как это устроено")
        compose.onNodeWithText(course.first().insight).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(course.first().example).performScrollTo().assertIsDisplayed()
        tap("Хочу вернуться")
        compose.onNodeWithText("Закрыть").performClick()
        tap("Сохранённое")
        compose.onNodeWithText("День 1 · ${course.first().title}").assertExists()
        tap(PsychologyTilesCatalog.getTileByNumber(42).titleRu)
        compose.onNodeWithTag("psychology_book_reader_dialog").assertExists()
        compose.onNodeWithTag("btn_psych_reader_favorite").performClick()
        assertEquals(42, legacyFavorite)
        assertEquals(100, PsychologyTilesCatalog.allTiles.map { it.number }.distinct().size)
        repeat(PsychologyTilesCatalog.getTileByNumber(42).pages.size - 1) {
            compose.onNodeWithTag("btn_psych_reader_next_page").performClick()
        }
        compose.onNodeWithTag("btn_psych_reader_finish").performClick()
        compose.onNodeWithText("Закрыть").performClick()
        tap("Все недели")
        tap("8. Мои ориентиры")
        tap("День 56 · Продолжить в своём темпе")
        compose.onNodeWithTag("opora_next").performScrollTo().assertIsDisplayed()
    }
}
